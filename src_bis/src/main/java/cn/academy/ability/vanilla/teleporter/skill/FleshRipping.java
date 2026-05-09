package cn.academy.ability.vanilla.teleporter.skill;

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
 * Flesh Ripping — Teleporter level 3.
 * Hold key: tracks a target entity in look direction, showing targeting reticle (client TODO).
 * Release: teleport into the target, dealing damage; chance of nausea to the player.
 *
 * Port of FleshRipping.java (Forge 1.12.2).
 * Simplified: EntityMarker/EntityBloodSplash client effects not yet ported.
 *
 * Parameters:
 *   range      = lerp(6, 14, exp)
 *   damage     = lerp(5, 12, exp)
 *   overload   = lerp(60, 50, exp)
 *   cp         = lerp(130, 270, exp)
 *   nausea prob = 5 %
 *   cooldown   = lerp(90, 40, exp)
 *   expIncr    = 0.005
 */
public class FleshRipping extends Skill {

    public static final FleshRipping INSTANCE = new FleshRipping();

    private FleshRipping() { super("flesh_ripping", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new FRContext(p, this));
    }

    public static class FRContext extends Context<FleshRipping> {

        private static final String MSG_END   = "end";
        private static final String MSG_ABORT = "abort";

        // Target tracked server-side each tick; null if none in range
        private Entity target = null;

        public FRContext(PlayerEntity p, FleshRipping s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_TICK,     args -> { if (!isRemote()) s_tick(); });
            listen(MSG_KEYUP,    args -> { if (isRemote())  sendToServer(MSG_END); });
            listen(MSG_KEYABORT, args -> { if (isRemote()) { sendToSelf(MSG_ABORT); terminate(); } });
            listen(MSG_END,      args -> { if (!isRemote()) s_end(); });
            listen(MSG_ABORT,    args -> { if (!isRemote()) target = null; });
        }

        private void s_tick() {
            float exp = AbilityData.get(player).getSkillExp(skill);
            float cp  = lerp(130, 270, exp);
            if (!CPData.get(player).canPerform(cp)) { terminate(); return; }
            target = getTarget(exp);
        }

        private void s_end() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float damage   = lerp(5, 12, exp);
            float overload = lerp(60, 50, exp);
            float cp       = lerp(130, 270, exp);

            if (target == null) { terminate(); return; }

            CPData.get(player).performWithForce(player, overload, cp);

            // Teleport player to the target's position
            player.teleport(target.getX(), target.getY(), target.getZ(), false);
            player.fallDistance = 0;

            AbilityContext.of(player, skill).attackIgnoreArmor(target, damage);

            // Chance of nausea
            if (Math.random() < 0.05 && player instanceof LivingEntity le)
                le.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 100));

            AbilityData.get(player).addSkillExp(player, skill, 0.005f);
            CooldownData.of(player).set(skill, (int) lerp(90, 40, exp));
            terminate();
        }

        /** Raycast for the closest living entity within range. */
        private Entity getTarget(float exp) {
            double range = lerp(6, 14, exp);
            Vec3d  start = player.getEyePos();
            Vec3d  end   = start.add(player.getRotationVec(1.0f).normalize().multiply(range));

            Box box = new Box(
                    Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                    Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1);
            List<Entity> candidates = player.getWorld().getOtherEntities(player, box,
                    e -> e.isAlive() && e instanceof LivingEntity && !e.equals(player));

            // Block check to avoid shooting through walls
            HitResult blockHit = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            double maxDSq = blockHit.getType() != HitResult.Type.MISS
                    ? start.squaredDistanceTo(blockHit.getPos())
                    : range * range;

            double bestDSq = maxDSq;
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
