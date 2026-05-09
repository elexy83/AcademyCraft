package cn.academy.entity;

import cn.academy.ACItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Small metallic sphere thrown as part of the RayBarrage skill interaction.
 * Fired toward player look direction; on collision plays a sound and discards.
 * Server+client synced — HIT state tracked so client can spawn particle effects.
 *
 * Physics: linear drag 0.8/tick, gravity kicks in after 50 ticks at 0.12 blocks/tick².
 * Original: EntitySilbarn.java (Forge 1.12.2)
 */
public class EntitySilbarn extends Entity {

    private static final TrackedData<Boolean> HIT =
            DataTracker.registerData(EntitySilbarn.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final double DRAG    = 0.8;
    private static final double GRAVITY = 0.12;

    private boolean hit      = false;
    private int     hitTimer = -1; // ticks since hit; discard at 10

    public EntitySilbarn(EntityType<?> type, World world) {
        super(type, world);
    }

    public EntitySilbarn(EntityType<?> type, PlayerEntity player) {
        this(type, player.getWorld());
        setPosition(player.getEyePos());
        Vec3d look = player.getRotationVec(1.0f);
        setVelocity(look.x, look.y, look.z);
        setYaw(player.headYaw);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(HIT, false);
    }

    @Override
    public void tick() {
        super.tick();

        if (!getWorld().isClient) {
            if (dataTracker.get(HIT) != hit) {
                dataTracker.set(HIT, hit);
            }
        } else {
            boolean syncedHit = dataTracker.get(HIT);
            if (!hit && syncedHit) {
                onHitClient();
            }
            hit = syncedHit;
        }

        // After hit: linger briefly so client receives HIT=true sync, then discard
        if (hit) {
            if (!getWorld().isClient && ++hitTimer >= 10) discard();
            return;
        }

        // Physics: drag + gravity after 50 ticks
        Vec3d vel = getVelocity();
        double gy = age >= 50 ? GRAVITY : 0;
        setVelocity(vel.x * DRAG, (vel.y - gy) * DRAG, vel.z * DRAG);
        move(MovementType.SELF, getVelocity());

        if (!getWorld().isClient && (horizontalCollision || verticalCollision || isOnGround())) {
            onHitServer();
        }
    }

    private void onHitServer() {
        hit = true;
        hitTimer = 0;
        dataTracker.set(HIT, true);
    }

    private void onHitClient() {
        // TODO: spawn particle fragments (needs LambdaLib2 ParticleFactory port)
    }

    public boolean isHit() { return hit; }

    /** Drop this entity as a Silbarn item. Used by RayBarrage if the sphere is "broken". */
    public void dropAsItem() {
        if (!getWorld().isClient) {
            getWorld().spawnEntity(new net.minecraft.entity.ItemEntity(
                    getWorld(), getX(), getY(), getZ(), new ItemStack(ACItems.SILBARN)));
            discard();
        }
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}

}
