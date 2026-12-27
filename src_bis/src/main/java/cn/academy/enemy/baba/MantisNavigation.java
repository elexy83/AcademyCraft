package cn.academy.enemy.baba;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.pathing.LandPathNodeMaker;
import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.ai.pathing.PathContext;
import net.minecraft.entity.ai.pathing.PathNode;
import net.minecraft.entity.ai.pathing.PathNodeNavigator;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The ways of the Mantis among the containers. The game leads a creature by the corner of the room it takes (4 x 4 blocks for the Mantis, 3 wide), but
 * starts from the block under its middle, and thinks that a step of the way is done 1.5 blocks too early: beside a wall, it went nowhere. Here a way
 * starts where its body is, ends where its middle will be, and is cut short wherever its body can go straight.
 */
class MantisNavigation extends MobNavigation {

    private final EntityMantis mantis;

    MantisNavigation(EntityMantis mantis, World world) {
        super(mantis, world);
        this.mantis = mantis;
    }

    @Override
    protected PathNodeNavigator createPathNodeNavigator(int range) {
        nodeMaker = new LandPathNodeMaker() {
            @Override
            public PathNode getStart() {
                if (entity.isOnGround()) {
                    Box b = entity.getBoundingBox();
                    BlockPos corner = BlockPos.ofFloored(b.minX, entity.getY() + 0.5, b.minZ);
                    for (int i = 0; i < 4; ++i) {   // (it may touch what fills a side of that room: one block further then)
                        BlockPos p = corner.add(-(i & 1), 0, -(i >> 1));
                        if (canPathThrough(p)) {
                            return getStart(p);
                        }
                    }
                }
                return super.getStart();
            }

            /** It climbs on a step of the ground, not on a barrel, then on the next one, then on a container (but it comes down from there). */
            @Override
            public PathNodeType getNodeType(PathContext context, int x, int y, int z, MobEntity mob) {
                PathNodeType type = super.getNodeType(context, x, y, z, mob);
                if (type != PathNodeType.WALKABLE || y <= mob.getBlockY()) {
                    return type;
                }
                int holds = 0;
                for (int i = 0; i < 16; ++i) {
                    if (getDefaultNodeType(context, x + (i & 3), y, z + (i >> 2)) != PathNodeType.OPEN) {
                        ++holds;
                    }
                }
                return holds < 4 ? PathNodeType.BLOCKED : type;
            }
        };
        nodeMaker.setCanEnterOpenDoors(true);
        return new PathNodeNavigator(nodeMaker, range);
    }

    /** The corner of the room it takes when its middle is there. */
    static BlockPos corner(Vec3d middle) {
        return BlockPos.ofFloored(middle.x - 1.5, middle.y + 0.5, middle.z - 1.5);
    }

    @Override
    public Path findPathTo(Entity e, int distance) {
        return findPathTo(corner(e.getPos()), distance);
    }

    @Override
    protected void continueFollowingPath() {
        Path way = currentPath;
        if (tickCount % 4 == 0) {
            for (int i = Math.min(way.getLength() - 1, way.getCurrentNodeIndex() + 10); i > way.getCurrentNodeIndex(); --i) {
                if (mantis.canGoStraight(way.getNodePosition(mantis, i), 0)) {
                    way.setCurrentNodeIndex(i);
                    break;
                }
            }
        }
        Vec3d at = getPos(), to = way.getNodePosition(mantis);
        double near = way.getCurrentNodeIndex() == way.getLength() - 1 ? 0.4 : 0.7;
        if (Math.abs(at.x - to.x) < near && Math.abs(at.z - to.z) < near && Math.abs(at.y - to.y) < 1.6) {
            way.next();
        }
        checkTimeouts(at);
    }

}
