package cn.academy.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * Electron-missile orbiting energy ball.
 * Server-side entity synced to clients via TrackedData.
 * The ball orbits at (spawner.pos + subOffset) every tick.
 * Original: EntityMdBall.java (Forge 1.12.2)
 */
public class EntityMdBall extends Entity {

    private static final TrackedData<Integer> SPAWNER_ID =
            DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> SUB_X =
            DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> SUB_Y =
            DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> SUB_Z =
            DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> LIFE =
            DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.INTEGER);

    private static final float RANGE_FROM = 0.8f, RANGE_TO = 1.3f;

    private PlayerEntity spawner;
    private float subX, subY, subZ;
    private int maxLife = 2333333;

    public EntityMdBall(EntityType<? extends EntityMdBall> type, World world) {
        super(type, world);
        ignoreCameraFrustum = true;
    }

    public EntityMdBall(EntityType<? extends EntityMdBall> type, PlayerEntity player) {
        this(type, player.getWorld());
        this.spawner = player;
        float yaw = (float)(-player.getYaw() / 180 * Math.PI);
        float angle = yaw + (float)(Math.random() * Math.PI * 0.9 - Math.PI * 0.45);
        float r = RANGE_FROM + (float)(Math.random() * (RANGE_TO - RANGE_FROM));
        subX = (float)(Math.sin(angle) * r);
        subZ = (float)(Math.cos(angle) * r);
        subY = -1.2f + (float)(Math.random() * 1.4f);
        updatePosition();
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(SPAWNER_ID, 0);
        builder.add(SUB_X, 0f);
        builder.add(SUB_Y, 0f);
        builder.add(SUB_Z, 0f);
        builder.add(LIFE, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient) {
            if (age == 1) {
                // Sync spawner + offsets on first server tick
                if (spawner != null) {
                    dataTracker.set(SPAWNER_ID, spawner.getId());
                    dataTracker.set(SUB_X, subX);
                    dataTracker.set(SUB_Y, subY);
                    dataTracker.set(SUB_Z, subZ);
                    dataTracker.set(LIFE, maxLife);
                }
            }
            updatePosition();
            if (age >= maxLife) discard();
        } else {
            // Client: resolve spawner entity from id once available
            if (spawner == null) {
                int eid = dataTracker.get(SPAWNER_ID);
                Entity e = getWorld().getEntityById(eid);
                if (e instanceof PlayerEntity p) spawner = p;
            } else {
                if (subX == 0 && subY == 0 && subZ == 0) {
                    subX = dataTracker.get(SUB_X);
                    subY = dataTracker.get(SUB_Y);
                    subZ = dataTracker.get(SUB_Z);
                    maxLife = dataTracker.get(LIFE);
                } else {
                    updatePosition();
                }
            }
        }
    }

    private void updatePosition() {
        if (spawner == null) return;
        setPosition(spawner.getX() + subX, spawner.getY() + subY, spawner.getZ() + subZ);
    }

    public PlayerEntity getSpawner() { return spawner; }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard(); // never persisted
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}
}
