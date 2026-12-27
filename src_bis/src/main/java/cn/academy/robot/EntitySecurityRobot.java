package cn.academy.robot;

import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.entity.ACEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.FuzzyTargeting;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.AttackWithOwnerGoal;
import net.minecraft.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.TrackOwnerAttackerGoal;
import net.minecraft.entity.ai.goal.TrackTargetGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Objects;

/**
 * A security robot of Academy City (not part of the original mod): a grey metal cylinder with a green eye, rolling on
 * three wheels folded under it; it unfolds its three legs (still rolling on their wheels) to go faster and to charge.
 * Placed from its item by its owner (no limit), it has three modes, changed by a right click:
 * <ul>
 *     <li>follow: like a tamed wolf, it follows its owner and attacks what attacks him, what he attacks (with a skill
 *     too, see RobotTargets)</li>
 *     <li>zone: it guards the zone around where the mode was set (16 blocks) and attacks the hostile mobs in it</li>
 *     <li>rest: it stays where it is and does nothing</li>
 * </ul>
 * When it attacks, its eye turns red and its siren sounds: it fires a net (from under its siren) that holds the target
 * 3 seconds, and charges it. Armored, fire proof; repaired with reinforced iron plates; sneak + right click picks it up.
 */
public class EntitySecurityRobot extends TameableEntity {

    public static final int FOLLOW = 0, ZONE = 1, REST = 2;
    public static final String[] MODE_NAMES = { "follow", "zone", "rest" };
    public static final int ZONE_RADIUS = 16;
    /** The entity status telling the clients that a net is fired (the hatch opens). */
    private static final byte STATUS_NET = 100;

    private static final TrackedData<Integer> MODE =
            DataTracker.registerData(EntitySecurityRobot.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> DEPLOYED =
            DataTracker.registerData(EntitySecurityRobot.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> ALERT =
            DataTracker.registerData(EntitySecurityRobot.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final EntityDimensions FOLDED_SIZE = EntityDimensions.changing(0.6f, 1.2f).withEyeHeight(0.8f);
    private static final EntityDimensions DEPLOYED_SIZE = EntityDimensions.changing(0.9f, 1.5f).withEyeHeight(1.1f);
    private static final Identifier SPEED_ID = AcademyCraft.id("robot_deployed");
    private static final EntityAttributeModifier SPEED_BOOST =
            new EntityAttributeModifier(SPEED_ID, 0.8, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);

    @Nullable
    private BlockPos zoneCenter;
    private int deployHold, alertTicks, netCooldown;

    // Client animation (see the renderer)
    public float deployAnim, prevDeployAnim, wheelAngle, prevWheelAngle;
    public int hatchTicks;

    public EntitySecurityRobot(EntityType<? extends EntitySecurityRobot> type, World world) {
        super(type, world);
        experiencePoints = 0;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 40)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7)
                .add(EntityAttributes.GENERIC_ARMOR, 10)
                .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 2)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.7)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(MODE, FOLLOW);
        builder.add(DEPLOYED, false);
        builder.add(ALERT, false);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(2, new RobotAttackGoal(this));
        goalSelector.add(3, new FollowOwnerGoal(this, 1.1, 6f, 2.5f) {
            @Override
            public boolean canStart() {
                return getMode() == FOLLOW && super.canStart();
            }

            @Override
            public boolean shouldContinue() {
                return getMode() == FOLLOW && super.shouldContinue();
            }
        });
        goalSelector.add(4, new PatrolZoneGoal(this));
        goalSelector.add(5, new LookAtEntityGoal(this, PlayerEntity.class, 8f) {
            @Override
            public boolean canStart() {
                return getMode() != REST && super.canStart();
            }
        });
        goalSelector.add(6, new LookAroundGoal(this) {
            @Override
            public boolean canStart() {
                return getMode() != REST && super.canStart();
            }
        });

        targetSelector.add(1, new TrackOwnerAttackerGoal(this) {
            @Override
            public boolean canStart() {
                return getMode() == FOLLOW && super.canStart();
            }
        });
        targetSelector.add(2, new AttackWithOwnerGoal(this) {
            @Override
            public boolean canStart() {
                return getMode() == FOLLOW && super.canStart();
            }
        });
        targetSelector.add(2, new OwnerSkillTargetGoal(this));
        targetSelector.add(3, new RevengeGoal(this) {
            @Override
            public boolean canStart() {
                return getMode() != REST && super.canStart();
            }
        });
        targetSelector.add(4, new ActiveTargetGoal<>(this, MobEntity.class, 5, true, false,
                e -> e instanceof Monster && inZone(e, 0)) {
            @Override
            public boolean canStart() {
                return getMode() == ZONE && super.canStart();
            }
        });
    }

    // ---- State

    public int getMode() {
        return dataTracker.get(MODE);
    }

    public void setMode(int mode) {
        dataTracker.set(MODE, mode);
        setTarget(null);
        getNavigation().stop();
        zoneCenter = mode == ZONE ? getBlockPos() : null;
    }

    public boolean isDeployed() {
        return dataTracker.get(DEPLOYED);
    }

    private void setDeployed(boolean value) {
        if (value == isDeployed()) {
            return;
        }
        dataTracker.set(DEPLOYED, value);
        EntityAttributeInstance speed = getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (speed != null) {
            if (value) {
                if (!speed.hasModifier(SPEED_ID)) {
                    speed.addTemporaryModifier(SPEED_BOOST);
                }
            } else {
                speed.removeModifier(SPEED_ID);
            }
        }
        playSound(value ? SoundEvents.BLOCK_PISTON_EXTEND : SoundEvents.BLOCK_PISTON_CONTRACT, 0.5f, 1.5f);
    }

    public boolean isAlert() {
        return dataTracker.get(ALERT);
    }

    private void setAlert(boolean value) {
        dataTracker.set(ALERT, value);
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        if (DEPLOYED.equals(data)) {
            calculateDimensions();
        }
        super.onTrackedDataSet(data);
    }

    @Override
    protected EntityDimensions getBaseDimensions(EntityPose pose) {
        return isDeployed() ? DEPLOYED_SIZE : FOLDED_SIZE;
    }

    /** Whether the entity is in the guarded zone (with a margin), or anywhere when not guarding one. */
    boolean inZone(Entity e, double margin) {
        if (getMode() != ZONE || zoneCenter == null) {
            return true;
        }
        double r = ZONE_RADIUS + margin;
        return e.squaredDistanceTo(zoneCenter.getX() + 0.5, e.getY(), zoneCenter.getZ() + 0.5) <= r * r;
    }

    /** Its owner, his pets and the other robots and clones of his. */
    public boolean isFriendly(Entity e) {
        if (e == this) {
            return true;
        }
        if (getOwnerUuid() == null) {
            return false;
        }
        return getOwnerUuid().equals(e.getUuid()) ||
                e instanceof TameableEntity t && t.isTamed() && Objects.equals(getOwnerUuid(), t.getOwnerUuid());
    }

    @Override
    public boolean canTarget(LivingEntity target) {
        return !isFriendly(target) && super.canTarget(target);
    }

    @Override
    public boolean canAttackWithOwner(LivingEntity target, LivingEntity owner) {
        return !isFriendly(target) && !(target instanceof ArmorStandEntity);
    }

    // ---- Life

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            clientTick();
            return;
        }
        // the legs unfold to chase, to charge, and to catch up with the owner
        LivingEntity owner = getOwner();
        boolean need = getMode() != REST && (getTarget() != null && getTarget().isAlive() ||
                getMode() == FOLLOW && owner != null && squaredDistanceTo(owner) > 7 * 7 && !getNavigation().isIdle());
        if (need) {
            deployHold = 30;
        } else if (deployHold > 0) {
            --deployHold;
        }
        setDeployed(deployHold > 0);
        if (netCooldown > 0) {
            --netCooldown;
        }
        // the siren: two tones when the alert starts
        if (isAlert()) {
            if (alertTicks < 24 && alertTicks % 6 == 0) {
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.2f, (alertTicks / 6) % 2 == 0 ? 1.6f : 1.19f);
            }
            ++alertTicks;
        } else {
            alertTicks = 0;
        }
    }

    private void clientTick() {
        prevDeployAnim = deployAnim;
        float goal = isDeployed() ? 1 : 0;
        deployAnim += MathHelper.clamp(goal - deployAnim, -0.12f, 0.12f);
        prevWheelAngle = wheelAngle;
        double dx = getX() - prevX, dz = getZ() - prevZ;
        wheelAngle += (float) (Math.sqrt(dx * dx + dz * dz) / 0.07);
        if (hatchTicks > 0) {
            --hatchTicks;
        }
    }

    @Override
    public void handleStatus(byte status) {
        if (status == STATUS_NET) {
            hatchTicks = 14;
        } else {
            super.handleStatus(status);
        }
    }

    /** The charge: a heavy blow that throws the target back. */
    void ram(LivingEntity target) {
        float damage = (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        if (target.damage(getDamageSources().mobAttack(this), damage)) {
            target.takeKnockback(1.1, getX() - target.getX(), getZ() - target.getZ());
            target.addVelocity(0, 0.25, 0);
            target.velocityModified = true;
        }
        playSound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 1.1f);
    }

    /** Fires a net from the hatch under the siren at the target. */
    void fireNet(LivingEntity target) {
        EntityRobotNet net = new EntityRobotNet(getWorld(), this);
        Vec3d from = getPos().add(0, getHeight() - 0.2, 0).add(Vec3d.fromPolar(0, getHeadYaw()).multiply(0.32));
        net.setPosition(from);
        Vec3d d = target.getPos().add(0, target.getHeight() * 0.5, 0).subtract(from);
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        net.setVelocity(d.x, d.y + horizontal * 0.12, d.z, 1.3f, 1.0f);
        getWorld().spawnEntity(net);
        getWorld().sendEntityStatus(this, STATUS_NET);
        playSound(SoundEvents.ITEM_CROSSBOW_SHOOT, 1.0f, 0.8f);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        // its owner and his pets don't hurt it
        if (source.getAttacker() != null && isFriendly(source.getAttacker())) {
            return false;
        }
        return super.damage(source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!getWorld().isClient) {
            dropStack(new ItemStack(ACItems.reinforced_iron_plate, 2));
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_IRON_GOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.BlockState state) {
        // it rolls
    }

    // ---- Owner commands

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (!isOwner(player)) {
            if (!getWorld().isClient && hand == Hand.MAIN_HAND) {
                LivingEntity owner = getOwner();
                player.sendMessage(Text.translatable("ac.robot.not_owner",
                        owner != null ? owner.getName() : Text.translatable("ac.robot.someone")), true);
            }
            return ActionResult.PASS;
        }
        ItemStack stack = player.getStackInHand(hand);
        if (stack.isOf(ACItems.reinforced_iron_plate) && getHealth() < getMaxHealth()) {
            if (!getWorld().isClient) {
                heal(10);
                stack.decrementUnlessCreative(1, player);
                playSound(SoundEvents.ENTITY_IRON_GOLEM_REPAIR, 1.0f, 1.0f);
                player.sendMessage(Text.translatable("ac.robot.repaired", (int) getHealth(), (int) getMaxHealth()), true);
            }
            return ActionResult.success(getWorld().isClient);
        }
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }
        if (!getWorld().isClient) {
            if (player.isSneaking()) {
                ItemStack item = ItemSecurityRobot.of(this);
                if (!player.getInventory().insertStack(item)) {
                    dropStack(item);
                }
                playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.8f, 0.8f);
                discard();
            } else {
                int mode = (getMode() + 1) % 3;
                setMode(mode);
                player.sendMessage(Text.translatable("ac.robot.mode",
                        Text.translatable("ac.robot.mode." + MODE_NAMES[mode], ZONE_RADIUS)), true);
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 0.8f, mode == REST ? 0.8f : 1.4f);
            }
        }
        return ActionResult.success(getWorld().isClient);
    }

    // ---- Not an animal

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return false;
    }

    @Override
    public PassiveEntity createChild(ServerWorld world, PassiveEntity entity) {
        return null;
    }

    // ---- Saving

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("RobotMode", getMode());
        if (zoneCenter != null) {
            nbt.putIntArray("ZoneCenter", new int[] { zoneCenter.getX(), zoneCenter.getY(), zoneCenter.getZ() });
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(MODE, MathHelper.clamp(nbt.getInt("RobotMode"), 0, 2));
        int[] c = nbt.getIntArray("ZoneCenter");
        zoneCenter = c.length == 3 ? new BlockPos(c[0], c[1], c[2]) : (getMode() == ZONE ? getBlockPos() : null);
    }

    // ---- Goals

    /**
     * The attack: the eye turns red and the siren sounds; from a distance it fires a net (every 6 seconds), and it
     * charges, legs unfolded: a dash rolling at the target, then the blow.
     */
    static class RobotAttackGoal extends Goal {

        private final EntitySecurityRobot robot;
        private int repath, dashCooldown, hitCooldown;

        RobotAttackGoal(EntitySecurityRobot robot) {
            this.robot = robot;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Nullable
        private LivingEntity target() {
            LivingEntity t = robot.getTarget();
            if (t == null || !t.isAlive() || robot.getMode() == REST ||
                    t instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) {
                return null;
            }
            // in zone mode, it doesn't chase far out of its zone
            return robot.inZone(t, 10) ? t : null;
        }

        @Override
        public boolean canStart() {
            return target() != null;
        }

        @Override
        public boolean shouldContinue() {
            LivingEntity t = target();
            return t != null && robot.squaredDistanceTo(t) < 32 * 32;
        }

        @Override
        public void start() {
            robot.setAlert(true);
            repath = 0;
        }

        @Override
        public void stop() {
            robot.setAlert(false);
            robot.getNavigation().stop();
            if (target() == null) {
                robot.setTarget(null);
            }
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = target();
            if (t == null) {
                return;
            }
            robot.getLookControl().lookAt(t, 30, 30);
            double d = robot.distanceTo(t);
            boolean sees = robot.getVisibilityCache().canSee(t);
            if (robot.netCooldown <= 0 && sees && d > 3.5 && d < 14) {
                robot.fireNet(t);
                robot.netCooldown = 120;
            }
            if (dashCooldown > 0) {
                --dashCooldown;
            }
            if (hitCooldown > 0) {
                --hitCooldown;
            }
            if (--repath <= 0) {
                repath = 5;
                robot.getNavigation().startMovingTo(t, 1.1);
            }
            double reach = robot.getWidth() / 2 + t.getWidth() / 2 + 0.6;
            if (d <= reach && hitCooldown <= 0) {
                robot.ram(t);
                hitCooldown = 20;
                dashCooldown = 30;
            } else if (sees && d > 2.5 && d < 7 && dashCooldown <= 0 && robot.isOnGround()) {
                Vec3d dir = new Vec3d(t.getX() - robot.getX(), 0, t.getZ() - robot.getZ()).normalize();
                robot.addVelocity(dir.x * 0.6, 0.05, dir.z * 0.6);
                robot.velocityDirty = true;
                dashCooldown = 40;
            }
        }

    }

    /** Zone mode: rolls around in its zone, and comes back to it. */
    static class PatrolZoneGoal extends Goal {

        private final EntitySecurityRobot robot;
        private Vec3d dest;

        PatrolZoneGoal(EntitySecurityRobot robot) {
            this.robot = robot;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public boolean canStart() {
            if (robot.getMode() != ZONE || robot.zoneCenter == null || robot.getTarget() != null) {
                return false;
            }
            BlockPos c = robot.zoneCenter;
            if (!robot.inZone(robot, 0)) {
                dest = Vec3d.ofBottomCenter(c);
                return true;
            }
            if (robot.getRandom().nextInt(60) != 0) {
                return false;
            }
            for (int i = 0; i < 8; ++i) {
                Vec3d p = FuzzyTargeting.find(robot, 10, 4);
                if (p != null && p.squaredDistanceTo(c.getX() + 0.5, p.y, c.getZ() + 0.5) <= ZONE_RADIUS * ZONE_RADIUS) {
                    dest = p;
                    return true;
                }
            }
            return false;
        }

        @Override
        public void start() {
            robot.getNavigation().startMovingTo(dest.x, dest.y, dest.z, 0.9);
        }

        @Override
        public boolean shouldContinue() {
            return robot.getMode() == ZONE && robot.getTarget() == null && !robot.getNavigation().isIdle();
        }

    }

    /** Follow mode: attacks what its owner just hit with a skill (AC skills don't count as his attacks). */
    static class OwnerSkillTargetGoal extends TrackTargetGoal {

        private final EntitySecurityRobot robot;
        private LivingEntity found;

        OwnerSkillTargetGoal(EntitySecurityRobot robot) {
            super(robot, false);
            this.robot = robot;
            setControls(EnumSet.of(Control.TARGET));
        }

        @Override
        public boolean canStart() {
            if (robot.getMode() != FOLLOW || !(robot.getOwner() instanceof PlayerEntity owner)) {
                return false;
            }
            found = RobotTargets.recentSkillTarget(owner, 60);
            return found != null && found != robot.getTarget() && robot.canAttackWithOwner(found, owner) &&
                    robot.canTarget(found);
        }

        @Override
        public void start() {
            robot.setTarget(found);
            super.start();
        }

    }

}
