package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import cn.academy.entity.EntityMdBall;
import cn.academy.entity.ACEntities;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.List;

/**
 * Electron Missile — Meltdowner level 5.
 * Summons up to 5 orbiting meltdowner balls; every 8 ticks the nearest living entity
 * is automatically targeted: a ball is destroyed and fires a ray at the target.
 *
 * Port of ElectronMissile.scala (Forge 1.12.2).
 */
public class ElectronMissile extends Skill {

    public static final ElectronMissile INSTANCE = new ElectronMissile();

    private ElectronMissile() { super("electron_missile", 5); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new EMContext(p, this));
    }

    public static class EMContext extends Context<ElectronMissile> {

        private static final String MSG_EFFECT_SPAWN  = "effect_spawn";
        private static final String MSG_EFFECT_UPDATE = "effect_update";
        private static final int MAX_HOLD = 5;

        private final List<EntityMdBall> active = new ArrayList<>();
        private int   ticks        = 0;
        private float exp          = 0f;
        private float overloadKeep = 0f;

        public EMContext(PlayerEntity p, ElectronMissile s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE,  args -> { if (!isRemote()) s_madeAlive(); });
            listen(MSG_KEYUP,      args -> { if (isRemote())  terminate();   });
            listen(MSG_KEYABORT,   args -> { if (isRemote())  terminate();   });
            listen(MSG_TICK,       args -> { if (!isRemote()) s_tick();      });
            listen(MSG_TERMINATED, args -> { if (!isRemote()) s_onEnd();     });
        }

        private void s_madeAlive() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CPData.get(player).perform(200, 0);
            overloadKeep = CPData.get(player).getOverload();
        }

        private void s_tick() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CPData cpData = CPData.get(player);
            if (cpData.getOverload() < overloadKeep) cpData.setOverload(overloadKeep);

            float consumption = lerp(12, 5, exp);
            if (!cpData.perform(0, consumption)) { terminate(); return; }

            int timeLimit = (int) lerp(80, 200, exp);
            if (ticks > timeLimit) { terminate(); return; }

            // Spawn new ball every 10 ticks, up to MAX_HOLD
            if (ticks % 10 == 0 && active.size() < MAX_HOLD) {
                EntityMdBall ball = new EntityMdBall(ACEntities.MD_BALL, player);
                player.getWorld().spawnEntity(ball);
                active.add(ball);
            }

            // Auto-attack nearest entity every 8 ticks
            if (ticks != 0 && ticks % 8 == 0 && !active.isEmpty()) {
                float range = lerp(5, 13, exp);
                Box box = player.getBoundingBox().expand(range);
                List<Entity> nearby = player.getWorld().getOtherEntities(player, box,
                    e -> e.isAlive() && e instanceof LivingEntity);

                if (!nearby.isEmpty()) {
                    float overloadAttacked    = lerp(9, 4, exp);
                    float consumptionAttacked = lerp(60, 25, exp);
                    if (cpData.perform(overloadAttacked, consumptionAttacked)) {
                        // Find closest
                        Entity target = nearby.stream()
                            .min((a, b) -> Double.compare(player.squaredDistanceTo(a), player.squaredDistanceTo(b)))
                            .orElse(null);
                        if (target != null && !active.isEmpty()) {
                            // Remove a random ball
                            int idx = player.getRandom().nextInt(active.size());
                            EntityMdBall ball = active.remove(idx);
                            // Attack the target
                            AbilityContext ctx = AbilityContext.of(player, skill);
                            ctx.attack(target, lerp(10, 18, exp));
                            AbilityData.get(player).addSkillExp(player, skill, 0.001f);
                            sendToClient(MSG_EFFECT_SPAWN);
                            ball.discard();
                        }
                    }
                }
            }

            sendToClient(MSG_EFFECT_UPDATE);
            ticks++;
        }

        private void s_onEnd() {
            exp = AbilityData.get(player).getSkillExp(skill);
            // cooldown: original uses clampi(700, 400, exp.toInt) which seems like a bug
            // (exp is 0..1, not 400..700). Using lerp instead:
            int cooldown = (int) lerp(700, 400, exp);
            CooldownData.of(player).set(skill, cooldown);
            for (EntityMdBall ball : active) ball.discard();
            active.clear();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
