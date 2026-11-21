package cn.lambdalib2.util;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Exact re-implementations of 1.12 vanilla math helpers whose behaviour changed (or disappeared) in 1.21,
 * so that ported code keeps the original behaviour.
 */
public final class Compat112 {

    private Compat112() {}

    /**
     * 1.12 AxisAlignedBB#expand(x, y, z): directional expansion (negative values expand towards negative).
     * This is Box#stretch in 1.21 (1.21's Box#expand is the symmetric 1.12 "grow").
     */
    public static Box expand(Box box, double x, double y, double z) {
        return box.stretch(x, y, z);
    }

    /**
     * 1.12 AxisAlignedBB#grow(x, y, z): symmetric expansion.
     */
    public static Box grow(Box box, double x, double y, double z) {
        return box.expand(x, y, z);
    }

    /** 1.12 Vec3d#getIntermediateWithXValue */
    public static Vec3d getIntermediateWithXValue(Vec3d self, Vec3d vec, double x) {
        double d0 = vec.x - self.x;
        double d1 = vec.y - self.y;
        double d2 = vec.z - self.z;

        if (d0 * d0 < 1.0000000116860974E-7D) {
            return null;
        } else {
            double d3 = (x - self.x) / d0;
            return d3 >= 0.0D && d3 <= 1.0D ? new Vec3d(self.x + d0 * d3, self.y + d1 * d3, self.z + d2 * d3) : null;
        }
    }

    /** 1.12 Vec3d#getIntermediateWithYValue */
    public static Vec3d getIntermediateWithYValue(Vec3d self, Vec3d vec, double y) {
        double d0 = vec.x - self.x;
        double d1 = vec.y - self.y;
        double d2 = vec.z - self.z;

        if (d1 * d1 < 1.0000000116860974E-7D) {
            return null;
        } else {
            double d3 = (y - self.y) / d1;
            return d3 >= 0.0D && d3 <= 1.0D ? new Vec3d(self.x + d0 * d3, self.y + d1 * d3, self.z + d2 * d3) : null;
        }
    }

    /** 1.12 Vec3d#getIntermediateWithZValue */
    public static Vec3d getIntermediateWithZValue(Vec3d self, Vec3d vec, double z) {
        double d0 = vec.x - self.x;
        double d1 = vec.y - self.y;
        double d2 = vec.z - self.z;

        if (d2 * d2 < 1.0000000116860974E-7D) {
            return null;
        } else {
            double d3 = (z - self.z) / d2;
            return d3 >= 0.0D && d3 <= 1.0D ? new Vec3d(self.x + d0 * d3, self.y + d1 * d3, self.z + d2 * d3) : null;
        }
    }

    /**
     * 1.12 AxisAlignedBB#calculateIntercept. Returns a BLOCK typed result with hit vector and side, or null.
     */
    public static RayTraceResult calculateIntercept(Box box, Vec3d vecA, Vec3d vecB) {
        Vec3d vec3d = collideWithXPlane(box, box.minX, vecA, vecB);
        Direction enumfacing = Direction.WEST;
        Vec3d vec3d1 = collideWithXPlane(box, box.maxX, vecA, vecB);

        if (vec3d1 != null && isClosest(vecA, vec3d, vec3d1)) {
            vec3d = vec3d1;
            enumfacing = Direction.EAST;
        }

        vec3d1 = collideWithYPlane(box, box.minY, vecA, vecB);

        if (vec3d1 != null && isClosest(vecA, vec3d, vec3d1)) {
            vec3d = vec3d1;
            enumfacing = Direction.DOWN;
        }

        vec3d1 = collideWithYPlane(box, box.maxY, vecA, vecB);

        if (vec3d1 != null && isClosest(vecA, vec3d, vec3d1)) {
            vec3d = vec3d1;
            enumfacing = Direction.UP;
        }

        vec3d1 = collideWithZPlane(box, box.minZ, vecA, vecB);

        if (vec3d1 != null && isClosest(vecA, vec3d, vec3d1)) {
            vec3d = vec3d1;
            enumfacing = Direction.NORTH;
        }

        vec3d1 = collideWithZPlane(box, box.maxZ, vecA, vecB);

        if (vec3d1 != null && isClosest(vecA, vec3d, vec3d1)) {
            vec3d = vec3d1;
            enumfacing = Direction.SOUTH;
        }

        return vec3d == null ? null : new RayTraceResult(vec3d, enumfacing);
    }

    /**
     * 1.12 Block#rayTrace(pos, start, end, boundingBox): intercept with a block-local box, returned in world space.
     */
    public static RayTraceResult blockRayTrace(BlockPos pos, Vec3d start, Vec3d end, Box localBox) {
        Vec3d vec3d = start.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3d vec3d1 = end.subtract(pos.getX(), pos.getY(), pos.getZ());
        RayTraceResult raytraceresult = calculateIntercept(localBox, vec3d, vec3d1);
        return raytraceresult == null ? null :
                new RayTraceResult(raytraceresult.hitVec.add(pos.getX(), pos.getY(), pos.getZ()), raytraceresult.sideHit, pos);
    }

    private static boolean isClosest(Vec3d p1, Vec3d p2, Vec3d p3) {
        return p2 == null || p1.squaredDistanceTo(p3) < p1.squaredDistanceTo(p2);
    }

    private static Vec3d collideWithXPlane(Box box, double x, Vec3d a, Vec3d b) {
        Vec3d vec3d = getIntermediateWithXValue(a, b, x);
        return vec3d != null && intersectsWithYZ(box, vec3d) ? vec3d : null;
    }

    private static Vec3d collideWithYPlane(Box box, double y, Vec3d a, Vec3d b) {
        Vec3d vec3d = getIntermediateWithYValue(a, b, y);
        return vec3d != null && intersectsWithXZ(box, vec3d) ? vec3d : null;
    }

    private static Vec3d collideWithZPlane(Box box, double z, Vec3d a, Vec3d b) {
        Vec3d vec3d = getIntermediateWithZValue(a, b, z);
        return vec3d != null && intersectsWithXY(box, vec3d) ? vec3d : null;
    }

    public static boolean intersectsWithYZ(Box box, Vec3d vec) {
        return vec.y >= box.minY && vec.y <= box.maxY && vec.z >= box.minZ && vec.z <= box.maxZ;
    }

    public static boolean intersectsWithXZ(Box box, Vec3d vec) {
        return vec.x >= box.minX && vec.x <= box.maxX && vec.z >= box.minZ && vec.z <= box.maxZ;
    }

    public static boolean intersectsWithXY(Box box, Vec3d vec) {
        return vec.x >= box.minX && vec.x <= box.maxX && vec.y >= box.minY && vec.y <= box.maxY;
    }
}
