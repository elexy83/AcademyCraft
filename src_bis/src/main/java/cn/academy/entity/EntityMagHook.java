package cn.academy.entity;

import cn.academy.ACItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Magnetic grappling hook thrown by the MagMovement skill.
 * Flies in player look direction; on hitting a block it embeds and becomes static.
 *
 * Server+client synced: IS_HIT, HOOK_X/Y/Z, HIT_SIDE are tracked.
 * Original: EntityMagHook.java (Forge 1.12.2)
 */
public class EntityMagHook extends Entity {

    private static final TrackedData<Boolean>   IS_HIT   =
            DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Integer>   HOOK_X   =
            DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer>   HOOK_Y   =
            DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer>   HOOK_Z   =
            DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Direction> HIT_SIDE =
            DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.FACING);

    private static final double GRAVITY    = 0.05;
    private static final double INIT_SPEED = 2.0;

    public boolean isHit = false;
    public int hookX, hookY, hookZ;
    public Direction hitSide = Direction.DOWN;

    public EntityMagHook(EntityType<?> type, World world) {
        super(type, world);
        ignoreCameraFrustum = true;
    }

    public EntityMagHook(EntityType<?> type, PlayerEntity player) {
        this(type, player.getWorld());
        setPosition(player.getEyePos());
        Vec3d look = player.getRotationVec(1.0f);
        setVelocity(look.multiply(INIT_SPEED));
        setYaw(player.getYaw());
        setPitch(player.getPitch());
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(IS_HIT,   false);
        builder.add(HOOK_X,   0);
        builder.add(HOOK_Y,   0);
        builder.add(HOOK_Z,   0);
        builder.add(HIT_SIDE, Direction.DOWN);
    }

    @Override
    public void tick() {
        super.tick();

        if (!getWorld().isClient) {
            dataTracker.set(IS_HIT,   isHit);
            dataTracker.set(HOOK_X,   hookX);
            dataTracker.set(HOOK_Y,   hookY);
            dataTracker.set(HOOK_Z,   hookZ);
            dataTracker.set(HIT_SIDE, hitSide);
        } else {
            boolean wasHit = isHit;
            isHit   = dataTracker.get(IS_HIT);
            hookX   = dataTracker.get(HOOK_X);
            hookY   = dataTracker.get(HOOK_Y);
            hookZ   = dataTracker.get(HOOK_Z);
            hitSide = dataTracker.get(HIT_SIDE);
            if (!wasHit && isHit) onHitClient();
        }

        if (isHit) {
            // Stay embedded in block; discard if block breaks
            if (!getWorld().isClient) {
                BlockPos hp = new BlockPos(hookX, hookY, hookZ);
                if (getWorld().isAir(hp)) dropAsItem();
            }
            updateEmbeddedPosition();
            return;
        }

        // Flight physics
        Vec3d vel = getVelocity();
        setVelocity(vel.x, vel.y - GRAVITY, vel.z);
        move(MovementType.SELF, getVelocity());

        if (!getWorld().isClient && (horizontalCollision || isOnGround())) {
            embedInBlock();
        }
    }

    private void embedInBlock() {
        isHit = true;
        setVelocity(Vec3d.ZERO);
        BlockPos bp = getBlockPos();
        hookX = bp.getX();
        hookY = bp.getY();
        hookZ = bp.getZ();
        hitSide = Direction.DOWN; // TODO: detect actual collision face
        updateEmbeddedPosition();
    }

    private void updateEmbeddedPosition() {
        Vec3d off = new Vec3d(
                hitSide.getOffsetX() * 0.51,
                hitSide.getOffsetY() * 0.51,
                hitSide.getOffsetZ() * 0.51);
        setPosition(hookX + 0.5 + off.x, hookY + 0.5 + off.y, hookZ + 0.5 + off.z);
    }

    private void onHitClient() {
        // TODO: play embed sound
    }

    public void dropAsItem() {
        getWorld().spawnEntity(new ItemEntity(
                getWorld(), getX(), getY(), getZ(), new ItemStack(ACItems.MAG_HOOK)));
        discard();
    }

    /** @return The embedded hook position as a Vec3d center point. */
    public Vec3d getHookPos() {
        return new Vec3d(hookX + 0.5, hookY + 0.5, hookZ + 0.5);
    }

    @Override
    public boolean canBeHitByProjectile() { return isHit; }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        isHit  = tag.getBoolean("isHit");
        hookX  = tag.getInt("hookX");
        hookY  = tag.getInt("hookY");
        hookZ  = tag.getInt("hookZ");
        hitSide = Direction.byId(tag.getInt("hitSide"));
        if (isHit) updateEmbeddedPosition();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {
        tag.putBoolean("isHit",   isHit);
        tag.putInt("hookX",       hookX);
        tag.putInt("hookY",       hookY);
        tag.putInt("hookZ",       hookZ);
        tag.putInt("hitSide",     hitSide.getId());
    }
}
