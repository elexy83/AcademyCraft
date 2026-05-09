package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Blood Retrograde — VecManip level 4.
 * Hold key: walk speed slows progressively over 30 server ticks.
 * Release (or auto at 30 ticks): attack entity within 2 blocks.
 *
 * Port of BloodRetrograde.scala (Forge 1.12.2).
 * Simplified: EntityBloodSplash and BloodSprayEffect client visuals not ported.
 *   Walk speed managed server-side (synced via abilities update).
 *
 * Parameters:
 *   overload    = lerp(55, 40, exp)
 *   consumption = lerp(280, 350, exp)
 *   damage      = lerp(30, 60, exp)
 *   cooldown    = lerp(90, 40, exp)
 */
public class BloodRetrograde extends Skill {

    public static final BloodRetrograde INSTANCE = new BloodRetrograde();

    private BloodRetrograde() { super("blood_retro", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new BRContext(p, this));
    }

    public static class BRContext extends Context<BloodRetrograde> {

        private static final String MSG_PERFORM = "perform";

        private int     serverTicks    = 0;
        private float   prevWalkSpeed  = 0.1f;
        private boolean done           = false;

        public BRContext(PlayerEntity p, BloodRetrograde s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> { if (!isRemote()) s_madeAlive(); });
            listen(MSG_TICK,      args -> { if (!isRemote()) s_tick(); });
            listen(MSG_KEYUP,     args -> { if (isRemote())  sendToServer(MSG_PERFORM); });
            listen(MSG_KEYABORT,  args -> { if (isRemote())  terminate(); });
            listen(MSG_PERFORM,   args -> { if (!isRemote()) s_perform(); });
            listen(MSG_TERMINATED,args -> { if (!isRemote()) s_terminated(); });
        }

        private void s_madeAlive() {
            prevWalkSpeed = player.getAbilities().getWalkSpeed();
        }

        private void s_tick() {
            serverTicks++;
            float ratio = Math.min(1.0f, serverTicks / 20.0f);
            player.getAbilities().setWalkSpeed(lerp(0.1f, 0.007f, ratio));
            if (player instanceof ServerPlayerEntity sp)
                sp.sendAbilitiesUpdate();

            if (serverTicks >= 30) s_perform();
        }

        private void s_perform() {
            if (done) return;
            done = true;

            // Restore walk speed before acting
            player.getAbilities().setWalkSpeed(prevWalkSpeed);
            if (player instanceof ServerPlayerEntity sp)
                sp.sendAbilitiesUpdate();

            Entity target = raycastEntity(2.0);
            if (target != null) {
                float exp = AbilityData.get(player).getSkillExp(skill);
                if (CPData.get(player).perform(lerp(55, 40, exp), lerp(280, 350, exp))) {
                    AbilityContext.of(player, skill).attack(target, lerp(30, 60, exp));
                    AbilityData.get(player).addSkillExp(player, skill, 0.002f);
                    CooldownData.of(player).set(skill, (int) lerp(90, 40, exp));
                }
            }
            terminate();
        }

        private void s_terminated() {
            player.getAbilities().setWalkSpeed(prevWalkSpeed);
            if (player instanceof ServerPlayerEntity sp)
                sp.sendAbilitiesUpdate();
        }

        private Entity raycastEntity(double range) {
            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).normalize().multiply(range));
            Box box = new Box(
                    Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                    Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1);
            List<Entity> candidates = player.getWorld().getOtherEntities(player, box,
                    e -> e.isAlive() && e instanceof LivingEntity);
            double bestDSq = range * range;
            Entity best = null;
            for (Entity e : candidates) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    double dSq = start.squaredDistanceTo(hit);
                    if (dSq < bestDSq) { bestDSq = dSq; best = e; }
                }
            }
            return best;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
