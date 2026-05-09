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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Coin thrown upward by the Railgun QTE sequence.
 * Stays at player's X/Z position, arcs upward then falls back; returns coin to inventory.
 *
 * Server+client synced via TrackedData for the player entity ID.
 * Original: EntityCoinThrowing.java (Forge 1.12.2)
 */
public class EntityCoinThrowing extends Entity {

    public static boolean PLAY_HEADS_OR_TAILS = false;

    private static final TrackedData<Integer> PLAYER_ID =
            DataTracker.registerData(EntityCoinThrowing.class, TrackedDataHandlerRegistry.INTEGER);

    private static final int  MAX_LIFE  = 120;
    private static final double INIT_VEL = 0.92;

    private PlayerEntity thrower;
    private double maxY;

    public EntityCoinThrowing(EntityType<?> type, World world) {
        super(type, world);
        ignoreCameraFrustum = true;
    }

    public EntityCoinThrowing(EntityType<?> type, PlayerEntity player) {
        this(type, player.getWorld());
        this.thrower = player;
        this.maxY    = player.getY();
        setPosition(player.getPos());
        setVelocity(0, player.getVelocity().y + INIT_VEL, 0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(PLAYER_ID, -1);
    }

    @Override
    public void tick() {
        super.tick();

        if (!getWorld().isClient) {
            if (thrower != null && dataTracker.get(PLAYER_ID) == -1)
                dataTracker.set(PLAYER_ID, thrower.getId());
        } else {
            if (thrower == null) {
                int pid = dataTracker.get(PLAYER_ID);
                if (pid != -1) {
                    Entity e = getWorld().getEntityById(pid);
                    if (e instanceof PlayerEntity p) thrower = p;
                }
            }
        }

        if (thrower == null || age > MAX_LIFE) { finishThrowing(); return; }

        // Keep X/Z above player; apply gravity
        Vec3d vel = getVelocity();
        double newVY = vel.y - 0.06;
        setVelocity(0, newVY, 0);
        setPosition(thrower.getX(), getY() + newVY, thrower.getZ());

        if (getY() > maxY) maxY = getY();

        // When falling back below spawn height, finish
        if (newVY < 0 && getY() <= thrower.getY()) {
            finishThrowing();
        }
    }

    private void finishThrowing() {
        if (!getWorld().isClient && thrower != null && !thrower.getAbilities().creativeMode) {
            returnCoin();
        }
        discard();
    }

    private void returnCoin() {
        ItemStack held = thrower.getMainHandStack();
        if (held.isEmpty()) {
            thrower.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(ACItems.COIN));
        } else if (held.isOf(ACItems.COIN) && held.getCount() < held.getMaxCount()) {
            held.increment(1);
        } else if (!thrower.getInventory().insertStack(new ItemStack(ACItems.COIN))) {
            getWorld().spawnEntity(new ItemEntity(
                    getWorld(), thrower.getX(), thrower.getY() + 0.6, thrower.getZ(),
                    new ItemStack(ACItems.COIN)));
        }
    }

    /** Progress 0..1 for coin rotation animation. */
    public double getProgress() {
        if (thrower == null) return 0;
        double vy = getVelocity().y;
        if (vy > 0) {
            return (INIT_VEL - vy) / INIT_VEL * 0.5;
        } else {
            double range = maxY - thrower.getY();
            return range == 0 ? 1.0 : Math.min(1.0, 0.5 + ((maxY - getY()) / range) * 0.5);
        }
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard();
        // Drop a coin item so the player doesn't lose it on log-in
        getWorld().spawnEntity(new ItemEntity(
                getWorld(), getX(), getY(), getZ(), new ItemStack(ACItems.COIN)));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}
}
