/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.util;

import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;
import java.util.function.Predicate;

/**
 * Port of LambdaLib2 WorldUtils.
 */
public class WorldUtils {

    /**
     * Judge whether a world is valid (e.g. currently in use), and false if world is null.
     */
    public static boolean isWorldValid(World world) {
        if (world == null) {
            return false;
        }
        if (SideUtils.isClient()) {
            return WorldUtilsClient.worldValidC(world);
        } else {
            MinecraftServer server = SideUtils.getServer();
            if (server == null) return false;
            for (ServerWorld w : server.getWorlds()) {
                if (w == world) {
                    return true;
                }
            }
            return false;
        }
    }

    public static Box getBoundingBox(Vec3d vec1, Vec3d vec2) {
        double minX, minY, minZ, maxX, maxY, maxZ;
        if (vec1.x < vec2.x) {
            minX = vec1.x;
            maxX = vec2.x;
        } else {
            minX = vec2.x;
            maxX = vec1.x;
        }
        if (vec1.y < vec2.y) {
            minY = vec1.y;
            maxY = vec2.y;
        } else {
            minY = vec2.y;
            maxY = vec1.y;
        }
        if (vec1.z < vec2.z) {
            minZ = vec1.z;
            maxZ = vec2.z;
        } else {
            minZ = vec2.z;
            maxZ = vec1.z;
        }
        return new Box(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Return a minimum AABB that can hold the points given.
     */
    public static Box minimumBounds(Vec3d... points) {
        if (points.length == 0) {
            throw new RuntimeException("Invalid call: too few vectors");
        }
        double minX = points[0].x;
        double minY = points[0].y;
        double minZ = points[0].z;
        double maxX = points[0].x;
        double maxY = points[0].y;
        double maxZ = points[0].z;

        for (int i = 1; i < points.length; ++i) {
            if (minX > points[i].x)
                minX = points[i].x;
            if (maxX < points[i].x)
                maxX = points[i].x;

            if (minY > points[i].y)
                minY = points[i].y;
            if (maxY < points[i].y)
                maxY = points[i].y;

            if (minZ > points[i].z)
                minZ = points[i].z;
            if (maxZ < points[i].z)
                maxZ = points[i].z;
        }

        return new Box(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static void getBlocksWithin(List<BlockPos> outList, Entity entity, double range, int max, IBlockSelector... filters) {
        getBlocksWithin(outList, entity.getWorld(), entity.getX(), entity.getY(), entity.getZ(), range, max, filters);
    }

    public static void getBlocksWithin(List<BlockPos> outList, BlockEntity te, double range, int max, IBlockSelector... filters) {
        getBlocksWithin(outList, te.getWorld(), te.getPos().getX() + 0.5, te.getPos().getY() + 0.5, te.getPos().getZ() + 0.5, range, max, filters);
    }

    public static void getBlocksWithin(
            List<BlockPos> outList,
            World world,
            final double x, final double y, final double z,
            double range, int max,
            IBlockSelector... filter) {
        IBlockSelector[] fs = new IBlockSelector[filter.length + 1];
        for (int i = 0; i < filter.length; ++i)
            fs[i] = filter[i];

        final double rangeSq = range * range;

        fs[filter.length] = (world1, xx, yy, zz, block) -> {
            double dx = xx - x, dy = yy - y, dz = zz - z;
            return dx * dx + dy * dy + dz * dz <= rangeSq;
        };

        int minX = MathHelper.floor(x - range),
                minY = MathHelper.floor(y - range),
                minZ = MathHelper.floor(z - range),
                maxX = MathHelper.ceil(x + range),
                maxY = MathHelper.ceil(y + range),
                maxZ = MathHelper.ceil(z + range);

        getBlocksWithin(outList, world, minX, minY, minZ, maxX, maxY, maxZ, max, fs);
    }

    public static void getBlocksWithin(
            List<BlockPos> outList,
            World world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ,
            int max,
            IBlockSelector... filter) {

        outList.clear();
        for (int x = minX; x <= maxX; ++x) {
            for (int y = minY; y <= maxY; ++y) {
                for (int z = minZ; z <= maxZ; ++z) {
                    boolean match = true;
                    Block block = world.getBlockState(new BlockPos(x, y, z)).getBlock();
                    for (IBlockSelector f : filter) {
                        if (!f.accepts(world, x, y, z, block)) {
                            match = false;
                            break;
                        }
                    }
                    if (match) {
                        outList.add(new BlockPos(x, y, z));
                        if (outList.size() == max)
                            return;
                    }
                }
            }
        }
    }

    public static List<Entity> getEntities(BlockEntity te, double range, Predicate<Entity> predicate) {
        return getEntities(te.getWorld(), te.getPos().getX() + 0.5, te.getPos().getY() + 0.5, te.getPos().getZ() + 0.5, range, predicate);
    }

    public static List<Entity> getEntities(Entity ent, double range, Predicate<Entity> predicate) {
        return getEntities(ent.getWorld(), ent.getX(), ent.getY(), ent.getZ(), range, predicate);
    }

    public static List<Entity> getEntities(World world, double x, double y, double z, double range,
                                           Predicate<Entity> filter) {
        Box box = new Box(
                x - range, y - range, z - range,
                x + range, y + range, z + range);
        Predicate<Entity> within = EntitySelectors.within(x, y, z, range);
        return getEntities(world, box, filter == null ? within : within.and(filter));
    }

    public static List<Entity> getEntities(World world, Box box, Predicate<Entity> predicate) {
        return world.getOtherEntities(null, box, predicate == null ? e -> true : predicate);
    }

}
