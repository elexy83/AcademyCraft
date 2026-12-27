package cn.academy.robot;

import cn.academy.ACItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.FuzzyTargeting;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/**
 * A cleaning robot of Academy City (not part of the original mod): a beige metal cylinder (80 cm high, 40 cm wide)
 * rolling on a round mop. It roams around its cleaning zone (where it was placed, or where its rider got off), sucks
 * up the items on its way into its tank (it doesn't look for them) and now and then finds something (useless or
 * interesting). Anyone can open its tank (sneak + right click) or ride it (right click: sitting cross-legged on its
 * lid, steered like a horse); hit twice by its owner, it becomes an item again and drops its tank.
 */
public class EntityCleaningRobot extends PathAwareEntity {

    public static final int HOME_RADIUS = 12, SLOTS = 27;
    /** The height of the seat (the rider's hips rest on the lid). */
    private static final double SEAT_Y = 0.76;
    /** The entity status telling the clients it swallows something (it tilts back). */
    private static final byte STATUS_TILT = 101;
    /** About every three minutes, it finds something. */
    private static final int FIND_CHANCE = 3600;

    @Nullable
    private UUID owner;

    /** Whether it is his (the blades of a cyborg spare it). */
    public boolean isOwner(PlayerEntity player) {
        return owner != null && owner.equals(player.getUuid());
    }
    @Nullable
    private BlockPos home;
    private final SimpleInventory tank = new SimpleInventory(SLOTS) {
        @Override
        public boolean canPlayerUse(PlayerEntity player) {
            return isAlive() && player.squaredDistanceTo(EntityCleaningRobot.this) < 8 * 8;
        }
    };
    private int ownerHits;
    private long lastOwnerHit;

    // Client animation (see the renderer)
    public float mopAngle, prevMopAngle;
    public int tiltTicks;

    public EntityCleaningRobot(EntityType<? extends EntityCleaningRobot> type, World world) {
        super(type, world);
        experiencePoints = 0;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.2)
                .add(EntityAttributes.GENERIC_ARMOR, 4)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.0);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(2, new RoamGoal(this));
        goalSelector.add(3, new LookAroundGoal(this) {
            @Override
            public boolean canStart() {
                return !hasPassengers() && super.canStart();
            }
        });
    }

    /** Placed by a player (who owns it) at its cleaning zone. */
    public void place(@Nullable PlayerEntity player) {
        owner = player != null ? player.getUuid() : null;
        home = getBlockPos();
        setPersistent();
    }

    public SimpleInventory getTank() {
        return tank;
    }

    // ---- Cleaning

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            prevMopAngle = mopAngle;
            double dx = getX() - prevX, dz = getZ() - prevZ;
            mopAngle += (float) (Math.sqrt(dx * dx + dz * dz) * 8);
            if (tiltTicks > 0) {
                --tiltTicks;
            }
            return;
        }
        if (home == null) {
            home = getBlockPos();
        }
        clean();
        if (!hasPassengers() && getRandom().nextInt(FIND_CHANCE) == 0) {
            find();
        }
    }

    /** Sucks in the items close to it (on its way: it doesn't go for them), into its tank. */
    private void clean() {
        Box reach = getBoundingBox().expand(1.3, 0.4, 1.3);
        boolean swallowed = false;
        for (ItemEntity item : getWorld().getEntitiesByClass(ItemEntity.class, reach, e -> e.isAlive() && !e.cannotPickup())) {
            Vec3d to = new Vec3d(getX() - item.getX(), 0, getZ() - item.getZ());
            if (to.lengthSquared() < 0.45 * 0.45 && Math.abs(item.getY() - getY()) < 1) {
                ItemStack rest = tank.addStack(item.getStack().copy());
                if (rest.getCount() != item.getStack().getCount()) {
                    swallowed = true;
                }
                if (rest.isEmpty()) {
                    item.discard();
                } else {
                    item.setStack(rest);
                }
            } else if (to.lengthSquared() > 1e-6) {
                // the small vacuum draws it in
                Vec3d pull = to.normalize().multiply(0.05);
                item.addVelocity(pull.x, 0, pull.z);
                item.velocityModified = true;
            }
        }
        if (swallowed) {
            playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.3f, 1.4f);
            getWorld().sendEntityStatus(this, STATUS_TILT);
        }
    }

    /** {item, min, max, weight}: things lying around Academy City, mostly useless, sometimes interesting. */
    private static Object[][] finds() {
        return new Object[][] {
                { Items.STICK, 1, 3, 10 }, { Items.STRING, 1, 2, 8 }, { Items.PAPER, 1, 3, 8 }, { Items.BONE, 1, 2, 6 },
                { Items.ROTTEN_FLESH, 1, 2, 6 }, { Items.FEATHER, 1, 2, 6 }, { Items.FLINT, 1, 2, 5 },
                { Items.GLASS_BOTTLE, 1, 1, 6 }, { Items.BOWL, 1, 1, 4 }, { Items.LEATHER, 1, 1, 3 },
                { Items.WHEAT_SEEDS, 1, 3, 4 }, { Items.DEAD_BUSH, 1, 1, 3 }, { Items.CLAY_BALL, 1, 2, 3 },
                { Items.IRON_NUGGET, 2, 5, 6 }, { Items.GOLD_NUGGET, 1, 4, 5 }, { ACItems.coin, 1, 3, 5 },
                { Items.REDSTONE, 2, 4, 4 }, { Items.LAPIS_LAZULI, 1, 3, 3 }, { Items.COPPER_INGOT, 1, 2, 3 },
                { Items.AMETHYST_SHARD, 1, 2, 2 }, { ACItems.needle, 1, 3, 3 }, { ACItems.wafer, 1, 1, 2 },
                { ACItems.crystal_low, 1, 1, 2 }, { Items.EXPERIENCE_BOTTLE, 1, 1, 2 }, { Items.NAME_TAG, 1, 1, 1 },
                { Items.EMERALD, 1, 1, 1 }, { Items.DIAMOND, 1, 1, 1 }, { ACItems.data_chip, 1, 1, 1 },
                { Items.MUSIC_DISC_CAT, 1, 1, 1 }, { Items.GOLDEN_APPLE, 1, 1, 1 },
        };
    }

    /** Finds something while cleaning: into its tank, if there is room. */
    private void find() {
        Object[][] table = finds();
        int total = 0;
        for (Object[] f : table) {
            total += (int) f[3];
        }
        int pick = getRandom().nextInt(total);
        for (Object[] f : table) {
            pick -= (int) f[3];
            if (pick < 0) {
                int min = (int) f[1], max = (int) f[2];
                ItemStack found = new ItemStack((Item) f[0], min + getRandom().nextInt(max - min + 1));
                if (tank.addStack(found).isEmpty()) {
                    playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 0.6f, 1.6f);
                    getWorld().sendEntityStatus(this, STATUS_TILT);
                }
                return;
            }
        }
    }

    @Override
    public void handleStatus(byte status) {
        if (status == STATUS_TILT) {
            tiltTicks = 10;
        } else {
            super.handleStatus(status);
        }
    }

    // ---- Interactions

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }
        if (player.isSneaking()) {
            if (!getWorld().isClient) {
                player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
                        (syncId, inventory, p) -> GenericContainerScreenHandler.createGeneric9x3(syncId, inventory, tank),
                        getDisplayName()));
            }
            return ActionResult.success(getWorld().isClient);
        }
        if (!hasPassengers()) {
            if (!getWorld().isClient) {
                player.startRiding(this);
            }
            return ActionResult.success(getWorld().isClient);
        }
        return ActionResult.PASS;
    }

    /**
     * Only its owner can hurt it (anything for /kill): two hits in a row and it becomes an item again, dropping its
     * tank (at once in creative).
     */
    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.damage(source, amount);
        }
        if (getWorld().isClient || !(source.getAttacker() instanceof PlayerEntity player) ||
                owner != null && !owner.equals(player.getUuid()) && !player.isCreative()) {
            return false;
        }
        long now = getWorld().getTime();
        if (now - lastOwnerHit > 30) {
            ownerHits = 0;
        }
        lastOwnerHit = now;
        if (++ownerHits >= 2 || player.isCreative()) {
            if (!player.isCreative()) {
                dropStack(ItemCleaningRobot.of(this));
            }
            ItemScatterer.spawn(getWorld(), this, tank);
            playSound(SoundEvents.BLOCK_METAL_BREAK, 1.0f, 1.2f);
            discard();
        } else {
            ((ServerWorld) getWorld()).sendEntityDamage(this, source);
            playSound(SoundEvents.BLOCK_METAL_HIT, 1.0f, 1.0f);
            player.sendMessage(Text.translatable("ac.robot.cleaning.hit"), true);
        }
        return true;
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!getWorld().isClient) {
            ItemScatterer.spawn(getWorld(), this, tank);
        }
    }

    // ---- Riding

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof PlayerEntity player ? player : super.getControllingPassenger();
    }

    @Override
    protected void tickControlled(PlayerEntity rider, Vec3d movementInput) {
        super.tickControlled(rider, movementInput);
        setRotation(rider.getYaw(), 0);
        prevYaw = bodyYaw = headYaw = getYaw();
    }

    @Override
    protected Vec3d getControlledMovementInput(PlayerEntity rider, Vec3d movementInput) {
        float forward = rider.forwardSpeed, side = rider.sidewaysSpeed * 0.6f;
        if (forward < 0) {
            forward *= 0.4f;
        }
        return new Vec3d(side, 0, forward);
    }

    @Override
    protected float getSaddledSpeed(PlayerEntity rider) {
        return (float) getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED);
    }

    @Override
    protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
        return new Vec3d(0, SEAT_Y, 0);
    }

    /** Its rider gets off: its cleaning zone is now here. */
    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!getWorld().isClient && isAlive()) {
            home = getBlockPos();
            getNavigation().stop();
            if (passenger instanceof PlayerEntity player) {
                player.sendMessage(Text.translatable("ac.robot.cleaning.home"), true);
            }
        }
    }

    /** The rider gets off beside it (left, right, behind, in front), not on its lid. */
    @Override
    public Vec3d updatePassengerForDismount(LivingEntity passenger) {
        double yaw = Math.toRadians(passenger.getYaw());
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw)), left = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        for (Vec3d dir : new Vec3d[] { left, left.negate(), forward.negate(), forward }) {
            Vec3d p = getPos().add(dir.multiply(0.8));
            Box box = passenger.getDimensions(EntityPose.STANDING).getBoxAt(p);
            if (getWorld().isSpaceEmpty(passenger, box)) {
                return p;
            }
        }
        return super.updatePassengerForDismount(passenger);
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.BlockState state) {
        // it rolls on its mop
    }

    // ---- Saving

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (owner != null) {
            nbt.putUuid("Owner", owner);
        }
        if (home != null) {
            nbt.putIntArray("Home", new int[] { home.getX(), home.getY(), home.getZ() });
        }
        nbt.put("Tank", tank.toNbtList(getRegistryManager()));
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        owner = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
        int[] h = nbt.getIntArray("Home");
        home = h.length == 3 ? new BlockPos(h[0], h[1], h[2]) : getBlockPos();
        tank.readNbtList(nbt.getList("Tank", NbtElement.COMPOUND_TYPE), getRegistryManager());
    }

    // ---- Goals

    /** Rolls around in its cleaning zone, and comes back to it. */
    static class RoamGoal extends Goal {

        private final EntityCleaningRobot robot;
        private Vec3d dest;

        RoamGoal(EntityCleaningRobot robot) {
            this.robot = robot;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public boolean canStart() {
            BlockPos home = robot.home;
            if (robot.hasPassengers() || home == null) {
                return false;
            }
            double r = HOME_RADIUS;
            if (robot.squaredDistanceTo(home.getX() + 0.5, robot.getY(), home.getZ() + 0.5) > r * r) {
                dest = Vec3d.ofBottomCenter(home);
                return true;
            }
            if (robot.getRandom().nextInt(40) != 0) {
                return false;
            }
            for (int i = 0; i < 8; ++i) {
                Vec3d p = FuzzyTargeting.find(robot, 8, 3);
                if (p != null && p.squaredDistanceTo(home.getX() + 0.5, p.y, home.getZ() + 0.5) <= r * r) {
                    dest = p;
                    return true;
                }
            }
            return false;
        }

        @Override
        public void start() {
            robot.getNavigation().startMovingTo(dest.x, dest.y, dest.z, 0.8);
        }

        @Override
        public boolean shouldContinue() {
            return !robot.hasPassengers() && !robot.getNavigation().isIdle();
        }

    }

}
