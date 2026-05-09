package cn.academy.ability.vanilla.electromaster.skill;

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
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Thunder Bolt — Electromaster level 4.
 * Fires a concentrated lightning bolt at a target (range 20).
 * Direct hit target + AoE secondaries (range 8) both get slowness at high exp.
 *
 * Port of ThunderBolt.scala (Forge 1.12.2).
 */
public class ThunderBolt extends Skill {

    static final double RANGE     = 20.0;
    static final double AOE_RANGE = 8.0;

    public ThunderBolt() { super("thunder_bolt", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new ThunderBoltContext(p, this));
    }

    public static class ThunderBoltContext extends Context<ThunderBolt> {

        static final String MSG_PERFORM = "perform";

        public ThunderBoltContext(PlayerEntity p, ThunderBolt s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> { if (isRemote()) sendToServer(MSG_PERFORM); });
            listen(MSG_PERFORM, args -> { if (!isRemote()) s_perform(); });
        }

        private void s_perform() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float overload = lerp(50, 27, exp);
            int   cp       = (int) lerp(280, 420, exp);
            float damage   = lerp(10, 25, exp);
            float aoeDmg   = lerp(6, 15, exp);

            if (!CPData.get(player).perform(overload, cp)) {
                terminate();
                return;
            }

            // Raycast for primary target
            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f);
            Vec3d end   = start.add(dir.multiply(RANGE));

            // Entity hit check
            Box searchBox = new Box(start.x, start.y, start.z, end.x, end.y, end.z).expand(1.0);
            List<Entity> candidates = player.getWorld().getOtherEntities(player, searchBox,
                    e -> !e.equals(player) && e.isAlive());
            Entity primaryTarget = null;
            Vec3d hitPoint = end;
            double bestDSq = RANGE * RANGE;
            for (Entity e : candidates) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    double dSq = start.squaredDistanceTo(hit);
                    if (dSq < bestDSq) { bestDSq = dSq; primaryTarget = e; hitPoint = hit; }
                }
            }
            // Block hit fallback
            if (primaryTarget == null) {
                var bhr = player.getWorld().raycast(new RaycastContext(
                        start, end, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, player));
                if (bhr.getType() != HitResult.Type.MISS) hitPoint = bhr.getPos();
            }

            AbilityContext ctx = AbilityContext.of(player, skill);
            boolean effective = false;

            if (primaryTarget != null) {
                effective = true;
                ctx.attack(primaryTarget, damage);
                if (exp > 0.2f && Math.random() < 0.8 && primaryTarget instanceof LivingEntity le)
                    le.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 3));
            }

            // AoE secondaries around hit point
            final Entity excluded = primaryTarget;
            final Vec3d hp = hitPoint;
            Box aoeBox = new Box(hp.x - AOE_RANGE, hp.y - AOE_RANGE, hp.z - AOE_RANGE,
                    hp.x + AOE_RANGE, hp.y + AOE_RANGE, hp.z + AOE_RANGE);
            List<Entity> aoeTargets = player.getWorld().getOtherEntities(player, aoeBox,
                    e -> e.isAlive() && !e.equals(player) && !e.equals(excluded));
            for (Entity aoe : aoeTargets) {
                effective = true;
                ctx.attack(aoe, aoeDmg);
                if (exp > 0.2f && Math.random() < 0.8 && aoe instanceof LivingEntity le)
                    le.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 3));
            }

            sendToClient(MSG_PERFORM);
            AbilityData.get(player).addSkillExp(player, skill, effective ? 0.005f : 0.003f);
            CooldownData.of(player).set(skill, (int) lerp(120, 50, exp));
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
