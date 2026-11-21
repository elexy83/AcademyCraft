package cn.lambdalib2.util;

import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Compatibility copy of 1.12's net.minecraft.util.math.RayTraceResult.
 * <p>
 * The original AcademyCraft/LambdaLib2 code relies heavily on its unified shape
 * (typeOfHit / hitVec / entityHit / sideHit / getBlockPos), so the port keeps it instead of
 * splitting every call site into BlockHitResult / EntityHitResult.
 */
public class RayTraceResult {

    private BlockPos blockPos;
    /** What type of ray trace hit was this? 0 = block, 1 = entity */
    public Type typeOfHit;
    public Direction sideHit;
    /** The vector position of the hit */
    public Vec3d hitVec;
    /** The hit entity */
    public Entity entityHit;

    public RayTraceResult(Vec3d hitVecIn, Direction sideHitIn, BlockPos blockPosIn) {
        this(Type.BLOCK, hitVecIn, sideHitIn, blockPosIn);
    }

    public RayTraceResult(Vec3d hitVecIn, Direction sideHitIn) {
        this(Type.BLOCK, hitVecIn, sideHitIn, BlockPos.ORIGIN);
    }

    public RayTraceResult(Entity entityIn) {
        this(entityIn, new Vec3d(entityIn.getX(), entityIn.getY(), entityIn.getZ()));
    }

    public RayTraceResult(Type typeIn, Vec3d hitVecIn, Direction sideHitIn, BlockPos blockPosIn) {
        this.typeOfHit = typeIn;
        this.blockPos = blockPosIn;
        this.sideHit = sideHitIn;
        this.hitVec = new Vec3d(hitVecIn.x, hitVecIn.y, hitVecIn.z);
    }

    public RayTraceResult(Entity entityHitIn, Vec3d hitVecIn) {
        this.typeOfHit = Type.ENTITY;
        this.entityHit = entityHitIn;
        this.hitVec = hitVecIn;
    }

    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    /** Converts a vanilla hit result to the 1.12 shape. Returns null for null input. */
    public static RayTraceResult of(HitResult hit) {
        if (hit == null) return null;
        if (hit instanceof EntityHitResult ehr) {
            return new RayTraceResult(ehr.getEntity(), ehr.getPos());
        }
        if (hit instanceof BlockHitResult bhr) {
            Type t = bhr.getType() == HitResult.Type.MISS ? Type.MISS : Type.BLOCK;
            return new RayTraceResult(t, bhr.getPos(), bhr.getSide(), bhr.getBlockPos());
        }
        return new RayTraceResult(Type.MISS, hit.getPos(), Direction.UP, BlockPos.ofFloored(hit.getPos()));
    }

    @Override
    public String toString() {
        return "HitResult{type=" + this.typeOfHit + ", blockpos=" + this.blockPos + ", f=" + this.sideHit +
                ", pos=" + this.hitVec + ", entity=" + this.entityHit + '}';
    }

    public enum Type {
        MISS,
        BLOCK,
        ENTITY
    }
}
