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
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Plasma Cannon — VecManip level 5.
 * Charge key for chargeTime ticks while consuming CP; release fires a plasma ball
 * that starts 15 blocks above the player and travels 1 block/tick toward the look
 * target (up to 100 blocks). On arrival: massive AoE attack.
 *
 * Port of PlasmaCannon.scala (Forge 1.12.2).
 * Simplified: Tornado/PlasmaBodyEffect visuals not ported; world explosion replaced
 *   with entity-only AoE attack (no block destruction).
 *
 * Parameters:
 *   chargeTime    = lerp(60, 30, exp) ticks
 *   cpPerTick     = lerp(18, 25, exp)
 *   explodeDamage = lerp(80, 150, exp)
 *   explodeRange  = 10 blocks
 *   cooldown      = lerp(1000, 600, exp)
 *   expIncr       = 0.008
 */
public class PlasmaCannon extends Skill {

    public static final PlasmaCannon INSTANCE = new PlasmaCannon();

    private static final int STATE_CHARGING = 0;
    private static final int STATE_GO       = 1;
    private static final int MOVING_SPEED   = 1;  // blocks per tick

    private PlasmaCannon() { super("plasma_cannon", 5); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new PCContext(p, this));
    }

    public static class PCContext extends Context<PlasmaCannon> {

        private static final String MSG_PERFORM = "perform";

        private int    serverTicks    = 0;
        private int    clientTicks    = 0;
        private int    state          = STATE_CHARGING;
        private Vec3d  chargePosition = null;
        private Vec3d  destination    = null;
        private boolean charged       = false;

        public PCContext(PlayerEntity p, PlasmaCannon s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> {
                if (!isRemote()) chargePosition = player.getPos().add(0, 15, 0);
            });
            listen(MSG_TICK,     args -> {
                if (!isRemote()) { serverTicks++; s_tick(); }
            });
            listen(MSG_KEYTICK,  args -> {
                if (isRemote()) {
                    clientTicks++;
                    float exp = AbilityData.get(player).getSkillExp(skill);
                    if (clientTicks >= (int) lerp(60, 30, exp)) charged = true;
                }
            });
            listen(MSG_KEYUP,    args -> {
                if (isRemote()) {
                    if (charged) sendToServer(MSG_PERFORM);
                    else terminate();
                }
            });
            listen(MSG_KEYABORT, args -> { if (isRemote()) terminate(); });
            listen(MSG_PERFORM,  args -> { if (!isRemote()) s_fire(); });
        }

        private void s_tick() {
            if (state == STATE_CHARGING) {
                float exp  = AbilityData.get(player).getSkillExp(skill);
                float cp   = lerp(18, 25, exp);
                if (!CPData.get(player).canPerform(cp)) {
                    terminate();
                    return;
                }
                CPData.get(player).perform(0, cp);
            } else {
                // Move plasma ball toward destination
                Vec3d lastPos = chargePosition;
                tryMove();

                // Check if the path was blocked by a wall
                HitResult pathHit = player.getWorld().raycast(new RaycastContext(
                        lastPos, chargePosition,
                        RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, player));
                if (pathHit.getType() != HitResult.Type.MISS) {
                    explode();
                    return;
                }

                // Arrived at destination or exceeded time limit
                if (serverTicks >= 240 || chargePosition.distanceTo(destination) < 1.5) {
                    explode();
                }
            }
        }

        private void s_fire() {
            float exp = AbilityData.get(player).getSkillExp(skill);
            destination = getLookPos(100.0);
            state = STATE_GO;
            AbilityData.get(player).addSkillExp(player, skill, 0.008f);
            CooldownData.of(player).set(skill, (int) lerp(1000, 600, exp));
        }

        private void tryMove() {
            Vec3d delta = destination.subtract(chargePosition);
            if (delta.length() < 1) return;
            chargePosition = chargePosition.add(delta.normalize().multiply(MOVING_SPEED));
        }

        private void explode() {
            float exp    = AbilityData.get(player).getSkillExp(skill);
            float damage = lerp(80, 150, exp);
            Vec3d pos    = destination;

            Box aoe = new Box(pos.x - 10, pos.y - 10, pos.z - 10,
                              pos.x + 10, pos.y + 10, pos.z + 10);
            List<Entity> targets = player.getWorld().getOtherEntities(player, aoe,
                    e -> e.isAlive() && e instanceof LivingEntity);

            AbilityContext ctx = AbilityContext.of(player, skill);
            for (Entity e : targets) {
                ctx.attack(e, damage);
            }

            terminate();
        }

        private Vec3d getLookPos(double range) {
            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f).normalize();
            Vec3d end   = start.add(dir.multiply(range));
            // Entity check first
            Box box = new Box(
                    Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                    Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1);
            List<Entity> candidates = player.getWorld().getOtherEntities(player, box,
                    e -> e.isAlive() && e instanceof LivingEntity);
            double bestDSq = range * range;
            Vec3d bestHit = null;
            for (Entity e : candidates) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    double dSq = start.squaredDistanceTo(hit);
                    if (dSq < bestDSq) { bestDSq = dSq; bestHit = hit; }
                }
            }
            if (bestHit != null) return bestHit;
            // Block check
            HitResult bhr = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            return bhr.getType() != HitResult.Type.MISS ? bhr.getPos() : end;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
