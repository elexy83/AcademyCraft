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
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Shift Teleport — Teleporter level 4.
 * Requires a block item in main hand. On release:
 *   - Remotely places (or drops) that block at the look target face (up to ~30 blocks away).
 *   - Damages all living entities whose hitbox intersects the line of travel.
 *
 * Port of ShiftTeleport.java (Forge 1.12.2).
 * Simplified: EntityMarker visual markers and TPParticleFactory not yet ported.
 *
 * Parameters:
 *   range       = lerp(25, 35, exp)
 *   consumption = lerp(260, 320, exp)
 *   overload    = lerp(40, 30, exp)
 *   damage      = lerp(15, 35, exp)
 *   cooldown    = lerp(100, 60, exp)
 *   expIncr     = (1 + nHitEntities) * 0.002
 */
public class ShiftTeleport extends Skill {

    public static final ShiftTeleport INSTANCE = new ShiftTeleport();

    private ShiftTeleport() { super("shift_tp", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new STContext(p, this));
    }

    public static class STContext extends Context<ShiftTeleport> {

        private static final String MSG_EXECUTE = "execute";

        public STContext(PlayerEntity p, ShiftTeleport s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> { if (!isRemote() && !isHandValid()) terminate(); });
            listen(MSG_KEYUP,    args -> { if (isRemote())  sendToServer(MSG_EXECUTE); });
            listen(MSG_KEYABORT, args -> { if (isRemote())  terminate(); });
            listen(MSG_EXECUTE,  args -> { if (!isRemote()) s_execute(); });
        }

        private void s_execute() {
            ItemStack stack = player.getMainHandStack();
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem bi)) {
                terminate(); return;
            }

            float exp         = AbilityData.get(player).getSkillExp(skill);
            float consumption = lerp(260, 320, exp);
            float overload    = lerp(40, 30, exp);
            float damage      = lerp(15, 35, exp);

            if (CPData.get(player).perform(overload, consumption)) {
                // Find placement position: face of the hit block
                BlockPos placementPos = getPlacementPos(exp);
                Vec3d    traceEnd     = getTraceDest(exp);

                if (placementPos != null) {
                    if (player.getWorld().getBlockState(placementPos).isAir()) {
                        player.getWorld().setBlockState(placementPos, bi.getBlock().getDefaultState());
                    } else {
                        // Cannot place — drop as item entity at target
                        player.getWorld().spawnEntity(new ItemEntity(
                                player.getWorld(), traceEnd.x, traceEnd.y, traceEnd.z,
                                stack.copyWithCount(1)));
                    }
                    if (!player.getAbilities().creativeMode) stack.decrement(1);
                }

                // Damage all living entities along the travel line
                List<Entity> inLine = getTargetsInLine(traceEnd);
                AbilityContext ctx   = AbilityContext.of(player, skill);
                for (Entity e : inLine) ctx.attack(e, damage);

                AbilityData.get(player).addSkillExp(player, skill, (1 + inLine.size()) * 0.002f);
                CooldownData.of(player).set(skill, (int) lerp(100, 60, exp));
                sendToClient(MSG_EXECUTE);
            }
            terminate();
        }

        /** Block face position (adjacent air block on the hit side). */
        private BlockPos getPlacementPos(float exp) {
            BlockHitResult bhr = doBlockRaycast(exp);
            if (bhr.getType() != HitResult.Type.MISS)
                return bhr.getBlockPos().offset(bhr.getSide());
            Vec3d end = getLookEnd(exp);
            return new BlockPos((int) end.x, (int) end.y, (int) end.z);
        }

        /** Center of the placement position as a Vec3d (for entity line test). */
        private Vec3d getTraceDest(float exp) {
            BlockPos bp = getPlacementPos(exp);
            return Vec3d.ofCenter(bp);
        }

        /** All living entities whose AABB is hit by the segment player→dest. */
        private List<Entity> getTargetsInLine(Vec3d dest) {
            Vec3d v0  = player.getPos();
            Box   area = new Box(
                    Math.min(v0.x, dest.x) - 1, Math.min(v0.y, dest.y) - 1, Math.min(v0.z, dest.z) - 1,
                    Math.max(v0.x, dest.x) + 1, Math.max(v0.y, dest.y) + 1, Math.max(v0.z, dest.z) + 1);
            List<Entity> hits = new ArrayList<>();
            for (Entity e : player.getWorld().getOtherEntities(player, area,
                    en -> en.isAlive() && en instanceof LivingEntity && !en.equals(player))) {
                if (e.getBoundingBox().expand(0.3).raycast(v0, dest).isPresent())
                    hits.add(e);
            }
            return hits;
        }

        private BlockHitResult doBlockRaycast(float exp) {
            Vec3d start = player.getEyePos();
            Vec3d end   = getLookEnd(exp);
            return player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
        }

        private Vec3d getLookEnd(float exp) {
            double range = lerp(25, 35, exp);
            return player.getEyePos().add(player.getRotationVec(1.0f).normalize().multiply(range));
        }

        private boolean isHandValid() {
            ItemStack stack = player.getMainHandStack();
            return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
