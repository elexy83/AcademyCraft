package cn.academy.ability.vanilla.meltdowner.skill;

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
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

import java.util.List;

/**
 * Light Shield — Meltdowner level 2.
 * Hold key: projects a protective energy shield forward (±60° yaw arc).
 * Entities within 3 blocks in the arc take touch damage.
 * Incoming damage reduction: TODO — needs Fabric LivingEntityDamageEvent (not yet available
 * without mixin). The shield still functions as an offensive tool.
 *
 * Port of LightShield.java (Forge 1.12.2).
 */
public class LightShield extends Skill {

    public static final LightShield INSTANCE = new LightShield();

    private static final int ACTION_INTERVAL = 18;

    private LightShield() { super("light_shield", 2); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new LSContext(p, this));
    }

    public static class LSContext extends Context<LightShield> {

        private int   ticks       = 0;
        private float exp         = 0f;
        private float maxTime     = 120f;
        private float overloadKeep = 0f;

        public LSContext(PlayerEntity p, LightShield s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE,  args -> { if (!isRemote()) s_madeAlive();   });
            listen(MSG_KEYUP,      args -> { if (isRemote())  terminate();     });
            listen(MSG_KEYABORT,   args -> { if (isRemote())  terminate();     });
            listen(MSG_TICK,       args -> { if (!isRemote()) s_tick();        });
            listen(MSG_TERMINATED, args -> { if (!isRemote()) s_onEnd();       });
        }

        private void s_madeAlive() {
            exp = AbilityData.get(player).getSkillExp(skill);
            maxTime = lerp(120, 180, exp);
            CPData cpData = CPData.get(player);
            cpData.perform(lerp(110, 60, exp), 0);
            overloadKeep = cpData.getOverload();
        }

        private void s_tick() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CPData cpData = CPData.get(player);
            if (cpData.getOverload() < overloadKeep) cpData.setOverload(overloadKeep);
            ticks++;

            if (ticks > maxTime) { terminate(); return; }
            if (!cpData.perform(0, lerp(9, 4, exp))) { terminate(); return; }

            AbilityData.get(player).addSkillExp(player, skill, 1e-6f);

            // Damage entities in the forward arc (±60° yaw, within 3 blocks)
            Box aabb = player.getBoundingBox().expand(3);
            List<Entity> nearby = player.getWorld().getOtherEntities(player, aabb,
                e -> e.isAlive() && e instanceof LivingEntity);
            AbilityContext ctx = AbilityContext.of(player, skill);
            for (Entity e : nearby) {
                if (isInShieldArc(e) && e instanceof LivingEntity le && le.hurtTime <= 0) {
                    if (cpData.perform(getAbsorbOverload(), getAbsorbConsumption())) {
                        ctx.attack(e, getTouchDamage());
                        AbilityData.get(player).addSkillExp(player, skill, 0.001f);
                    }
                }
            }
        }

        private void s_onEnd() {
            // Apply slowness after shield drop
            if (player instanceof LivingEntity le)
                le.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 1));
            int cooldown = (int) lerp(2 * ticks, ticks, exp);
            CooldownData.of(player).set(skill, cooldown);
        }

        /** Entity is within ±60° yaw arc in front of player. */
        private boolean isInShieldArc(Entity e) {
            double dx  = e.getX() - player.getX();
            double dz  = e.getZ() - player.getZ();
            double yaw = -Math.toDegrees(Math.atan2(dx, dz));
            double delta = Math.abs(yaw - player.getYaw()) % 360;
            if (delta > 180) delta = 360 - delta;
            return delta < 60;
        }

        private float getTouchDamage()         { return lerp(2, 6, exp); }
        private float getAbsorbOverload()      { return lerp(5, 3, exp); }
        private float getAbsorbConsumption()   { return lerp(50, 30, exp); }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
