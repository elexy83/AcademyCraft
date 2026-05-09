package cn.academy.entity;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Flying block entity. Carries a BlockState and places it on block collision.
 * Used by MagManip (and Teleporter FleshRipping in future).
 *
 * Server+client synced: BLOCK_STATE_ID (int) is synced via TrackedData.
 * Original: EntityBlock.java (Forge 1.12.2)
 */
public class EntityBlock extends Entity {

    private static final TrackedData<Integer> BLOCK_STATE_ID =
            DataTracker.registerData(EntityBlock.class, TrackedDataHandlerRegistry.INTEGER);

    private static final double GRAVITY = 0.05;

    protected PlayerEntity thrower;
    public BlockState blockState;
    public boolean placeWhenCollide = true;
    public float yaw = 0, pitch = 0;

    public EntityBlock(EntityType<?> type, World world) {
        super(type, world);
        ignoreCameraFrustum = true;
    }

    public EntityBlock(EntityType<?> type, PlayerEntity player) {
        this(type, player.getWorld());
        this.thrower = player;
    }

    public static EntityBlock convert(EntityType<EntityBlock> type, World world, BlockPos pos) {
        EntityBlock ent = new EntityBlock(type, world);
        BlockState bs = world.getBlockState(pos);
        if (!bs.isAir()) {
            ent.blockState = bs;
            return ent;
        }
        return null;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(BLOCK_STATE_ID, 0);
    }

    @Override
    public void tick() {
        super.tick();

        if (!getWorld().isClient) {
            if (blockState != null)
                dataTracker.set(BLOCK_STATE_ID, Block.STATE_IDS.getRawId(blockState));
        } else {
            int id = dataTracker.get(BLOCK_STATE_ID);
            if (id != 0) blockState = Block.STATE_IDS.get(id);
        }

        // Physics
        Vec3d vel = getVelocity();
        setVelocity(vel.x, vel.y - GRAVITY, vel.z);
        move(MovementType.SELF, getVelocity());

        if (!getWorld().isClient && blockState != null && placeWhenCollide
                && (horizontalCollision || isOnGround())) {
            tryPlaceBlock();
        }
    }

    private void tryPlaceBlock() {
        BlockPos pos = getBlockPos();
        if (getWorld().getBlockState(pos).isReplaceable()) {
            getWorld().setBlockState(pos, blockState, Block.NOTIFY_ALL);
        } else {
            BlockPos above = pos.up();
            if (getWorld().getBlockState(above).isReplaceable()) {
                getWorld().setBlockState(above, blockState, Block.NOTIFY_ALL);
            }
        }
        discard();
    }

    public void setBlockState(BlockState state) {
        this.blockState = state;
    }

    public boolean isAvailable() { return blockState != null; }

    public void setPlaceWhenCollide(boolean value) {
        this.placeWhenCollide = value;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}
}
