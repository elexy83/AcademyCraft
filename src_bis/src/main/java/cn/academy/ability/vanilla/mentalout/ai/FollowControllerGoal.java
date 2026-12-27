package cn.academy.ability.vanilla.mentalout.ai;

import cn.academy.ability.vanilla.mentalout.MOEffects;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.LandPathNodeMaker;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

/**
 * A controlled mob follows its owner, like a tamed pet does (vanilla FollowOwnerGoal: path to the owner, teleport near
 * him beyond 12 blocks). A guard that is fighting near its owner doesn't follow.
 */
public class FollowControllerGoal extends Goal {

    private static final double TELEPORT_DIST = 12.0, FIGHT_DIST = 20.0, STOP_DIST = 2.0;
    private static final double SPEED = 1.15;

    private final MobEntity mob;
    private final MindState state;
    private PlayerEntity owner;
    private int updateCountdown;
    private float oldWaterPenalty;
    private int listCheck;
    private int markTimer;

    public FollowControllerGoal(MobEntity mob, MindState state) {
        this.mob = mob;
        this.state = state;
        setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    private double startDist() {
        return Math.max(3.5, mob.getWidth() * 2 + 2.5);
    }

    private boolean isFighting(PlayerEntity owner) {
        if (state.mode != MindState.MODE_GUARD) {
            return false;
        }
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive() && mob.squaredDistanceTo(owner) < FIGHT_DIST * FIGHT_DIST;
    }

    private boolean cannotFollow() {
        return mob.hasVehicle() || mob.isLeashed() || MindControl.isFrozen(mob);
    }

    /** Called every other tick whether the goal runs or not (canStart or tick). */
    private void updateMark() {
        if (++markTimer >= 40) {
            markTimer = 0;
            MOEffects.back(mob); // its star comes back a second (6B)
        }
    }

    @Override
    public boolean canStart() {
        updateMark();
        if (++listCheck >= 100) {
            listCheck = 0;
            if (!MindControl.isStillListedGuard(mob, state)) {
                // Not now: the goal selector is iterating over the goals that the release removes
                MindControl.scheduleRelease(mob);
                return false;
            }
        }
        PlayerEntity p = MindControl.findOwner(mob, state);
        if (p == null || cannotFollow() || isFighting(p)) {
            return false;
        }
        double d = startDist();
        if (mob.squaredDistanceTo(p) < d * d) {
            return false;
        }
        owner = p;
        return true;
    }

    @Override
    public boolean shouldContinue() {
        if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.getWorld() != mob.getWorld() ||
                cannotFollow() || isFighting(owner)) {
            return false;
        }
        double distSq = mob.squaredDistanceTo(owner);
        if (mob.getNavigation().isIdle() && distSq < TELEPORT_DIST * TELEPORT_DIST) {
            return false;
        }
        return distSq > STOP_DIST * STOP_DIST;
    }

    @Override
    public void start() {
        updateCountdown = 0;
        oldWaterPenalty = mob.getPathfindingPenalty(PathNodeType.WATER);
        mob.setPathfindingPenalty(PathNodeType.WATER, 0.0F);
    }

    @Override
    public void stop() {
        owner = null;
        mob.getNavigation().stop();
        mob.setPathfindingPenalty(PathNodeType.WATER, oldWaterPenalty);
    }

    @Override
    public void tick() {
        updateMark();
        boolean far = mob.squaredDistanceTo(owner) >= TELEPORT_DIST * TELEPORT_DIST;
        if (!far) {
            mob.getLookControl().lookAt(owner, 10.0F, (float) mob.getMaxLookPitchChange());
        }
        if (--updateCountdown <= 0) {
            updateCountdown = getTickCount(10);
            if (far) {
                tryTeleportNear(owner.getBlockPos());
            } else {
                mob.getNavigation().startMovingTo(owner, SPEED);
            }
        }
    }

    // TameableEntity#tryTeleportNear / tryTeleportTo / canTeleportTo

    private void tryTeleportNear(BlockPos pos) {
        for (int i = 0; i < 10; i++) {
            int dx = mob.getRandom().nextBetween(-3, 3);
            int dz = mob.getRandom().nextBetween(-3, 3);
            if (Math.abs(dx) >= 2 || Math.abs(dz) >= 2) {
                int dy = mob.getRandom().nextBetween(-1, 1);
                if (tryTeleportTo(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz)) {
                    return;
                }
            }
        }
    }

    private boolean tryTeleportTo(int x, int y, int z) {
        if (!canTeleportTo(new BlockPos(x, y, z))) {
            return false;
        }
        mob.refreshPositionAndAngles(x + 0.5, y, z + 0.5, mob.getYaw(), mob.getPitch());
        mob.getNavigation().stop();
        return true;
    }

    private boolean canTeleportTo(BlockPos pos) {
        PathNodeType type = LandPathNodeMaker.getLandNodeType(mob, pos);
        if (type != PathNodeType.WALKABLE) {
            return false;
        }
        BlockState below = mob.getWorld().getBlockState(pos.down());
        if (!(mob.getNavigation() instanceof BirdNavigation) && below.getBlock() instanceof LeavesBlock) {
            return false;
        }
        BlockPos delta = pos.subtract(mob.getBlockPos());
        return mob.getWorld().isSpaceEmpty(mob, mob.getBoundingBox().offset(delta));
    }

}
