package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Mark Teleport — Teleporter level 2.
 * Hold key: charges up (ticks accumulate); look direction determines destination.
 * Release: teleport to destination — distance grows with charge time and is capped by CP.
 *
 * Port of MarkTeleport.scala (Forge 1.12.2).
 * Simplified: EntityTPMarking visual marker not yet ported (client TODO).
 *
 * Original parameters:
 *   maxDist = lerp(25, 60, exp), capped by min(ticks*2, cp/cpPerBlock)
 *   cpPerBlock = lerp(12, 4, exp)
 *   overload = lerp(40, 20, exp)
 *   expIncr = 0.00018 * distance
 *   cooldown = lerp(30, 0, exp)
 */
public class MarkTeleport extends Skill {

    public static final MarkTeleport INSTANCE = new MarkTeleport();

    private static final double MIN_VALID_DISTANCE = 3.0;

    private MarkTeleport() { super("mark_tp", 2); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new MTContext(p, this));
    }

    public static class MTContext extends Context<MarkTeleport> {

        private static final String MSG_EXECUTE = "execute";

        private int ticks = 0;

        public MTContext(PlayerEntity p, MarkTeleport s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_TICK,     args -> { if (!isRemote()) ticks++; });
            listen(MSG_KEYUP,    args -> { if (isRemote())  sendToServer(MSG_EXECUTE); });
            listen(MSG_KEYABORT, args -> { if (isRemote())  terminate(); });
            listen(MSG_EXECUTE,  args -> { if (!isRemote()) s_execute(); });
        }

        private void s_execute() {
            float exp     = AbilityData.get(player).getSkillExp(skill);
            Vec3d dest    = getDest(exp, ticks);
            double distVec = dest.distanceTo(player.getPos());

            if (distVec < MIN_VALID_DISTANCE) {
                terminate();
                return;
            }

            float overload   = lerp(40, 20, exp);
            float cpPerBlock = lerp(12, 4, exp);
            CPData.get(player).performWithForce(player, overload, (float)(distVec * cpPerBlock));

            if (player.hasVehicle()) player.stopRiding();
            player.teleport(dest.x, dest.y, dest.z, false);
            player.fallDistance = 0;

            AbilityData.get(player).addSkillExp(player, skill, (float)(0.00018f * distVec));
            CooldownData.of(player).set(skill, (int) lerp(30, 0, exp));
            terminate();
        }

        /**
         * Compute destination: cast forward up to dist, then adjust based on hit face.
         * dist = min(ticks*2, maxDist, cpAllows)
         */
        private Vec3d getDest(float exp, int ticks) {
            CPData cpData    = CPData.get(player);
            float  cpPerBlock = lerp(12, 4, exp);
            double maxDist   = lerp(25, 60, exp);
            double cpLim     = cpData.getCP() / cpPerBlock;
            double dist      = Math.min((ticks + 1) * 2.0, Math.min(maxDist, cpLim));

            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f).normalize();
            Vec3d end   = start.add(dir.multiply(dist));

            // Entity check first
            Box box = new Box(
                    Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                    Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1);
            List<Entity> entities = player.getWorld().getOtherEntities(player, box,
                    e -> !e.equals(player) && e.isAlive());
            double bestSq = dist * dist;
            Entity hitEntity = null;
            for (Entity e : entities) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    double dSq = start.squaredDistanceTo(hit);
                    if (dSq < bestSq) { bestSq = dSq; hitEntity = e; }
                }
            }
            if (hitEntity != null) {
                return new Vec3d(hitEntity.getX(), hitEntity.getY() + hitEntity.getEyeHeight(hitEntity.getPose()), hitEntity.getZ());
            }

            // Block raycast
            BlockHitResult bhr = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            if (bhr.getType() != HitResult.Type.MISS) {
                Vec3d hp   = bhr.getPos();
                BlockPos bp = bhr.getBlockPos();
                Direction side = bhr.getSide();
                double x = hp.x, y = hp.y, z = hp.z;

                switch (side) {
                    case DOWN  -> y -= 1.0;
                    case UP    -> y += 1.8;
                    case NORTH -> { z -= 0.6; y = bp.getY() + 1.7; }
                    case SOUTH -> { z += 0.6; y = bp.getY() + 1.7; }
                    case WEST  -> { x -= 0.6; y = bp.getY() + 1.7; }
                    case EAST  -> { x += 0.6; y = bp.getY() + 1.7; }
                }
                // Check head clearance for horizontal faces
                if (side.getAxis().isHorizontal()) {
                    int hx = (int) x, hy = (int)(y + 1), hz = (int) z;
                    if (!player.getWorld().isAir(new BlockPos(hx, hy, hz))) y -= 1.25;
                }
                return new Vec3d(x, y, z);
            }

            return end;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
