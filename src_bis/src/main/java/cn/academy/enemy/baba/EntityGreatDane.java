package cn.academy.enemy.baba;

import cn.academy.ACItems;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.assembly.PlanLoot;
import cn.academy.enemy.Gestures;
import cn.academy.robot.RobotTargets;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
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
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Type: Great Dane (T:GD), Baba Yoshio's robot dog (not part of the original mod): a silver Great Dane of titanium
 * alloy and synthetic resin, with a long trunk telescoping out of its muzzle. Wild ones roam the Overworld in packs of
 * 2 to 4 and hunt players; they may carry a tracker leading to one of Baba's hideouts. Built from the blueprint found
 * on Baba, one belongs to its builder and has the modes of the security robots (follow, zone, stay; right click).
 * <p>
 * It fights like a dog: it circles its target, leaps aside to dodge, rams it, and lashes it from 4.5 blocks with its
 * trunk like a whip (overhead, or diagonally from low on its left), the trunk staying folded in its muzzle otherwise.
 */
public class EntityGreatDane extends TameableEntity {

    public static final int FOLLOW = 0, ZONE = 1, REST = 2;
    public static final String[] MODE_NAMES = { "follow", "zone", "rest" };
    public static final int ZONE_RADIUS = 16;
    public static final byte ACT_NONE = 0, ACT_TRUNK = 1, ACT_RAM = 2, ACT_DODGE_LEFT = 3, ACT_DODGE_RIGHT = 4,
            ACT_TRUNK_DIAG = 5;
    /** The reach of its trunk (blocks, from its center). */
    public static final double TRUNK_REACH = 4.5;
    /** The ticks of a trunk strike (a whip lash): deployed and drawn back, the lash reaches the target at HIT, folded
     * again at END. */
    public static final int TRUNK_HIT = 7, TRUNK_END = 14;
    /** A new pack at most every 5 minutes in a world, none near another. */
    private static final long PACK_COOLDOWN = 6000;
    private static final int PACK_CHANCE = 40;
    private static final Map<World, Long> LAST_PACK = new WeakHashMap<>();

    private static final TrackedData<Integer> MODE =
            DataTracker.registerData(EntityGreatDane.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Byte> ACTION =
            DataTracker.registerData(EntityGreatDane.class, TrackedDataHandlerRegistry.BYTE);

    @Nullable
    private BlockPos zoneCenter;
    private int actionTicks, trunkCooldown, ramCooldown, dodgeCooldown;
    private boolean actionHit;

    // Client animation (see GreatDaneRender)
    public byte clientAction;
    public int clientActionTicks;
    public float trunkAnim, prevTrunkAnim, airAnim, prevAirAnim, runAnim, prevRunAnim;

    public EntityGreatDane(EntityType<? extends EntityGreatDane> type, World world) {
        super(type, world);
        experiencePoints = 10;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 30)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.33)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4)
                .add(EntityAttributes.GENERIC_ARMOR, 6)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.3)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(MODE, FOLLOW);
        builder.add(ACTION, ACT_NONE);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(2, new DaneCombatGoal(this));
        goalSelector.add(3, new FollowOwnerGoal(this, 1.2, 6f, 2.5f) {
            @Override
            public boolean canStart() {
                return isTamed() && getMode() == FOLLOW && super.canStart();
            }

            @Override
            public boolean shouldContinue() {
                return isTamed() && getMode() == FOLLOW && super.shouldContinue();
            }
        });
        goalSelector.add(4, new PatrolZoneGoal(this));
        goalSelector.add(5, new PackGoal(this));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.8) {
            @Override
            public boolean canStart() {
                return !isTamed() && super.canStart();
            }
        });
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 10f) {
            @Override
            public boolean canStart() {
                return getMode() != REST && super.canStart();
            }
        });
        goalSelector.add(8, new LookAroundGoal(this) {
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
                return isTamed() && getMode() != REST && super.canStart();
            }
        });
        targetSelector.add(3, new RevengeGoal(this) {
            @Override
            public boolean canStart() {
                return !isTamed() && super.canStart();
            }
        }.setGroupRevenge());
        targetSelector.add(4, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                e -> getWorld().getDifficulty() != Difficulty.PEACEFUL) {
            @Override
            public boolean canStart() {
                return !isTamed() && super.canStart();
            }
        });
        targetSelector.add(5, new ActiveTargetGoal<>(this, MobEntity.class, 10, true, false,
                e -> (e instanceof TameableEntity t && t.isTamed() || MentalOutHelper.controller(e) != null) &&
                        getWorld().getDifficulty() != Difficulty.PEACEFUL) {
            @Override
            public boolean canStart() {
                return !isTamed() && super.canStart();
            }
        });
        targetSelector.add(4, new ActiveTargetGoal<>(this, MobEntity.class, 5, true, false,
                e -> (e instanceof Monster || e instanceof EntityGreatDane d && !d.isTamed()) && inZone(e, 0)) {
            @Override
            public boolean canStart() {
                return isTamed() && getMode() == ZONE && super.canStart();
            }
        });
    }

    // ---- State

    public int getMode() {
        return isTamed() ? dataTracker.get(MODE) : FOLLOW;
    }

    public void setMode(int mode) {
        dataTracker.set(MODE, mode);
        setTarget(null);
        getNavigation().stop();
        zoneCenter = mode == ZONE ? getBlockPos() : null;
    }

    public byte getAction() {
        return dataTracker.get(ACTION);
    }

    private void setAction(byte action) {
        dataTracker.set(ACTION, action);
        actionTicks = 0;
        actionHit = false;
    }

    boolean inZone(Entity e, double margin) {
        if (getMode() != ZONE || zoneCenter == null) {
            return true;
        }
        double r = ZONE_RADIUS + margin;
        return e.squaredDistanceTo(zoneCenter.getX() + 0.5, e.getY(), zoneCenter.getZ() + 0.5) <= r * r;
    }

    /**
     * Wild: the other wild ones, the Mantis, Baba (none controlled by a player). Owned: its owner, his pets, robots and
     * the mobs he controls. Controlled by Mental Out: its controller's side.
     */
    public boolean isFriendly(Entity e) {
        if (e == this) {
            return true;
        }
        if (MentalOutHelper.turnedAgainst(this, e)) {   // Mind Scramble, Common Enemy
            return false;
        }
        java.util.UUID ctrl = MentalOutHelper.controller(this);
        if (ctrl != null) {
            return sideOf(ctrl, e);
        }
        if (!isTamed()) {
            return MentalOutHelper.controller(e) == null &&
                    (e instanceof EntityGreatDane d && !d.isTamed() || e instanceof EntityMantis || e instanceof EntityBaba);
        }
        return getOwnerUuid() != null && sideOf(getOwnerUuid(), e);
    }

    /** A player, his pets and robots, the mobs he controls. */
    static boolean sideOf(java.util.UUID player, Entity e) {
        return player.equals(e.getUuid()) || MentalOutHelper.isControlledBy(e, player) ||
                e instanceof TameableEntity t && t.isTamed() && player.equals(t.getOwnerUuid());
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
        if (trunkCooldown > 0) {
            --trunkCooldown;
        }
        if (ramCooldown > 0) {
            --ramCooldown;
        }
        if (dodgeCooldown > 0) {
            --dodgeCooldown;
        }
        byte a = getAction();
        if (a != ACT_NONE) {
            ++actionTicks;
            if ((a == ACT_DODGE_LEFT || a == ACT_DODGE_RIGHT) && actionTicks > 10 ||
                    isLash(a) && actionTicks > TRUNK_END + 2 || a == ACT_RAM && actionTicks > 14) {
                setAction(ACT_NONE);
            }
        }
    }

    private void clientTick() {
        byte a = getAction();
        if (a != clientAction) {
            clientAction = a;
            clientActionTicks = 0;
        } else {
            ++clientActionTicks;
        }
        prevTrunkAnim = trunkAnim;
        if (isLash(a)) {
            trunkAnim = whipExtension(clientActionTicks);
        } else {
            trunkAnim += MathHelper.clamp(-trunkAnim, -0.2f, 0.2f);
        }
        prevAirAnim = airAnim;
        airAnim += MathHelper.clamp((isOnGround() ? 0 : 1) - airAnim, -0.25f, 0.25f);
        prevRunAnim = runAnim;
        double dx = getX() - prevX, dz = getZ() - prevZ;
        float run = Math.sqrt(dx * dx + dz * dz) > 0.2 ? 1 : 0;
        runAnim += MathHelper.clamp(run - runAnim, -0.1f, 0.1f);
    }

    /** Whether the action is a lash of the trunk: overhead (ACT_TRUNK) or diagonal (ACT_TRUNK_DIAG). */
    public static boolean isLash(byte action) {
        return action == ACT_TRUNK || action == ACT_TRUNK_DIAG;
    }

    /** How far the trunk is out (0..1) u ticks into a lash: out in 3 ticks, folded back from 10 to 14. */
    public static float whipExtension(float u) {
        return smooth01(u / 3f) * (1 - smooth01((u - 10) / 4f));
    }

    private static float smooth01(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Starts a strike of its trunk at its target (it hits at TRUNK_HIT, see DaneCombatGoal). */
    void startTrunk() {
        setAction(random.nextBoolean() ? ACT_TRUNK : ACT_TRUNK_DIAG);
        Gestures.tell(this, ACTION);   // (its dodges and its ram wait, like its body)
        trunkCooldown = 34;
        getNavigation().stop();
        playSound(SoundEvents.BLOCK_PISTON_EXTEND, 0.5f, 1.8f);
    }

    void tickTrunk(LivingEntity t) {
        getLookControl().lookAt(t, 40, 40);
        if (!actionHit && actionTicks >= TRUNK_HIT) {
            actionHit = true;
            Vec3d to = t.getPos().subtract(getPos());
            Vec3d fwd = Vec3d.fromPolar(0, getYaw());
            double d = Math.sqrt(to.x * to.x + to.z * to.z);
            if (d <= TRUNK_REACH + t.getWidth() / 2 + 0.3 && (d < 1 || (to.x * fwd.x + to.z * fwd.z) / d > 0.5)) {
                float damage = (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
                if (t.damage(getDamageSources().mobAttack(this), damage)) {
                    t.takeKnockback(0.45, getX() - t.getX(), getZ() - t.getZ());
                }
                playSound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 0.8f, 1.7f);
            }
        }
        if (actionTicks == TRUNK_END - 4) {
            playSound(SoundEvents.BLOCK_PISTON_CONTRACT, 0.4f, 1.9f);
        }
    }

    /** A lunge at its target: it hits on contact. */
    void startRam(LivingEntity t) {
        setAction(ACT_RAM);
        ramCooldown = 50;
        Vec3d dir = new Vec3d(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
        setVelocity(dir.x * 0.7, 0.22, dir.z * 0.7);
        velocityDirty = true;
        playSound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 1.0f, 1.6f);
    }

    void tickRam(LivingEntity t) {
        double reach = getWidth() / 2 + t.getWidth() / 2 + 0.5;
        if (!actionHit && distanceTo(t) <= reach) {
            actionHit = true;
            if (t.damage(getDamageSources().mobAttack(this), 5)) {
                t.takeKnockback(0.9, getX() - t.getX(), getZ() - t.getZ());
                t.addVelocity(0, 0.2, 0);
                t.velocityModified = true;
            }
            playSound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 1.3f);
        }
    }

    /** A leap aside, out of the way of its target's attacks. */
    void dodge(LivingEntity t) {
        Vec3d to = new Vec3d(t.getX() - getX(), 0, t.getZ() - getZ());
        to = to.lengthSquared() < 1e-6 ? Vec3d.fromPolar(0, getYaw()) : to.normalize();
        int side = random.nextBoolean() ? 1 : -1;
        Vec3d s = new Vec3d(-to.z, 0, to.x).multiply(side); // side 1: its right
        setVelocity(s.x * 0.72 - to.x * 0.15, 0.36, s.z * 0.72 - to.z * 0.15);
        velocityDirty = true;
        setAction(side > 0 ? ACT_DODGE_RIGHT : ACT_DODGE_LEFT);
        dodgeCooldown = 45 + random.nextInt(30);
        playSound(SoundEvents.BLOCK_PISTON_CONTRACT, 0.35f, 2.0f);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.getAttacker() != null && isFriendly(source.getAttacker())) {
            return false;
        }
        return super.damage(source, amount);
    }

    @Override
    protected void dropLoot(DamageSource source, boolean causedByPlayer) {
        super.dropLoot(source, causedByPlayer);
        if (!(getWorld() instanceof ServerWorld world)) {
            return;
        }
        if (isTamed()) {
            dropStack(new ItemStack(ACItems.reinforced_iron_plate, 1));
            return;
        }
        if (random.nextInt(3) == 0) {
            dropStack(new ItemStack(ACItems.reinforced_iron_plate, 1));
        }
        // the tracker of a hideout of Baba Yoshio: a quarter of the wild ones carry one
        if (causedByPlayer && random.nextFloat() < 0.25f) {
            ItemStack tracker = ItemBabaTracker.create(world, getBlockPos());
            if (!tracker.isEmpty()) {
                dropStack(tracker);
            }
        }
        PlanLoot.drop(this, causedByPlayer ? attackingPlayer : null, 0.1f, null);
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
    public float getSoundPitch() {
        return 1.6f + (random.nextFloat() - 0.5f) * 0.2f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.BLOCK_METAL_STEP, 0.25f, 1.5f);
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return !isTamed();
    }

    @Override
    public boolean isDisallowedInPeaceful() {
        return !isTamed();
    }

    // ---- Natural spawning

    /** Packs of wild ones, rarely: in the open, at most one new pack every 5 minutes per world, none near another. */
    public static boolean canSpawn(EntityType<EntityGreatDane> type, ServerWorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        if (world.getDifficulty() == Difficulty.PEACEFUL || !world.isSkyVisible(pos) ||
                pos.getY() < world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1) {
            return false;
        }
        List<EntityGreatDane> near = world.getEntitiesByClass(EntityGreatDane.class,
                new net.minecraft.util.math.Box(pos).expand(64), d -> !d.isTamed());
        if (!near.isEmpty()) {
            // the rest of the pack being spawned right now
            return near.stream().anyMatch(d -> d.age < 5 && d.squaredDistanceTo(Vec3d.ofCenter(pos)) < 12 * 12);
        }
        World w = world.toServerWorld();
        Long last = LAST_PACK.get(w);
        if (last != null && w.getTime() - last < PACK_COOLDOWN || random.nextInt(PACK_CHANCE) != 0) {
            return false;
        }
        LAST_PACK.put(w, w.getTime());
        return true;
    }

    // ---- Owner commands

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (!isTamed()) {
            return ActionResult.PASS;
        }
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
                playSound(SoundEvents.ENTITY_IRON_GOLEM_REPAIR, 1.0f, 1.3f);
                player.sendMessage(Text.translatable("ac.robot.repaired", (int) getHealth(), (int) getMaxHealth()), true);
            }
            return ActionResult.success(getWorld().isClient);
        }
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }
        if (!getWorld().isClient) {
            if (player.isSneaking()) {
                ItemStack item = ItemGreatDane.of(this);
                if (!player.getInventory().insertStack(item)) {
                    dropStack(item);
                }
                playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.8f, 0.8f);
                discard();
            } else {
                int mode = (getMode() + 1) % 3;
                setMode(mode);
                player.sendMessage(Text.translatable("ac.dane.mode",
                        Text.translatable("ac.dane.mode." + MODE_NAMES[mode], ZONE_RADIUS)), true);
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
        nbt.putInt("DaneMode", dataTracker.get(MODE));
        if (zoneCenter != null) {
            nbt.putIntArray("ZoneCenter", new int[] { zoneCenter.getX(), zoneCenter.getY(), zoneCenter.getZ() });
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(MODE, MathHelper.clamp(nbt.getInt("DaneMode"), 0, 2));
        int[] c = nbt.getIntArray("ZoneCenter");
        zoneCenter = c.length == 3 ? new BlockPos(c[0], c[1], c[2]) : (getMode() == ZONE ? getBlockPos() : null);
    }

    // ---- Goals

    /**
     * The fight: it circles its target 2.5 to 4 blocks away, leaps aside now and then (and when hit or threatened),
     * strikes with its trunk within 4.5 blocks and rams it when close.
     */
    static class DaneCombatGoal extends Goal {

        private final EntityGreatDane dog;
        private int repath, strafeTicks;
        private float strafe = 1;

        DaneCombatGoal(EntityGreatDane dog) {
            this.dog = dog;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK, Control.JUMP));
        }

        @Nullable
        private LivingEntity target() {
            LivingEntity t = dog.getTarget();
            if (t == null || !t.isAlive() || dog.getMode() == REST ||
                    t instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) {
                return null;
            }
            return dog.inZone(t, 10) ? t : null;
        }

        @Override
        public boolean canStart() {
            return target() != null;
        }

        @Override
        public boolean shouldContinue() {
            LivingEntity t = target();
            return t != null && dog.squaredDistanceTo(t) < 40 * 40;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            dog.getNavigation().stop();
            dog.getMoveControl().strafeTo(0, 0);
            if (isLash(dog.getAction()) || dog.getAction() == ACT_RAM) {
                dog.setAction(ACT_NONE);
            }
            if (target() == null) {
                dog.setTarget(null);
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
            dog.getLookControl().lookAt(t, 30, 30);
            byte a = dog.getAction();
            if (isLash(a)) {
                dog.tickTrunk(t);
                return;
            }
            if (a == ACT_RAM) {
                dog.tickRam(t);
                return;
            }
            if (a == ACT_DODGE_LEFT || a == ACT_DODGE_RIGHT) {
                return;
            }
            double d = dog.distanceTo(t);
            boolean sees = dog.getVisibilityCache().canSee(t);
            boolean threatened = t instanceof PlayerEntity p && (p.handSwinging || p.isUsingItem()) && d < 8;
            if (dog.dodgeCooldown <= 0 && dog.isOnGround() &&
                    (dog.hurtTime == 9 || threatened && dog.random.nextInt(4) == 0 || dog.random.nextInt(40) == 0) && d < 10) {
                dog.dodge(t);
                return;
            }
            if (sees && d <= TRUNK_REACH && d >= 1.6 && dog.trunkCooldown <= 0) {
                dog.startTrunk();
                return;
            }
            if (d <= 2.4 && dog.ramCooldown <= 0 && dog.isOnGround()) {
                dog.startRam(t);
                return;
            }
            if (d > 4.0 || !sees) {
                if (--repath <= 0) {
                    repath = 5;
                    dog.getNavigation().startMovingTo(t, 1.25);
                }
            } else {
                dog.getNavigation().stop();
                if (--strafeTicks <= 0) {
                    strafeTicks = 30 + dog.random.nextInt(30);
                    strafe = dog.random.nextBoolean() ? 1 : -1;
                }
                dog.getMoveControl().strafeTo(d < 2.6 ? -0.45f : 0.1f, strafe * 0.6f);
            }
        }

    }

    /** Zone mode (owned): it trots around its zone, and comes back to it. */
    static class PatrolZoneGoal extends Goal {

        private final EntityGreatDane dog;
        private Vec3d dest;

        PatrolZoneGoal(EntityGreatDane dog) {
            this.dog = dog;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public boolean canStart() {
            if (!dog.isTamed() || dog.getMode() != ZONE || dog.zoneCenter == null || dog.getTarget() != null) {
                return false;
            }
            BlockPos c = dog.zoneCenter;
            if (!dog.inZone(dog, 0)) {
                dest = Vec3d.ofBottomCenter(c);
                return true;
            }
            if (dog.getRandom().nextInt(60) != 0) {
                return false;
            }
            for (int i = 0; i < 8; ++i) {
                Vec3d p = FuzzyTargeting.find(dog, 10, 4);
                if (p != null && p.squaredDistanceTo(c.getX() + 0.5, p.y, c.getZ() + 0.5) <= ZONE_RADIUS * ZONE_RADIUS) {
                    dest = p;
                    return true;
                }
            }
            return false;
        }

        @Override
        public void start() {
            dog.getNavigation().startMovingTo(dest.x, dest.y, dest.z, 0.9);
        }

        @Override
        public boolean shouldContinue() {
            return dog.getMode() == ZONE && dog.getTarget() == null && !dog.getNavigation().isIdle();
        }

    }

    /** Wild: it keeps up with its pack. */
    static class PackGoal extends Goal {

        private final EntityGreatDane dog;
        private int cooldown;

        PackGoal(EntityGreatDane dog) {
            this.dog = dog;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public boolean canStart() {
            if (dog.isTamed() || dog.getTarget() != null || --cooldown > 0) {
                return false;
            }
            cooldown = 40;
            List<EntityGreatDane> pack = dog.getWorld().getEntitiesByClass(EntityGreatDane.class, dog.getBoundingBox().expand(24),
                    d -> d != dog && !d.isTamed());
            if (pack.isEmpty()) {
                return false;
            }
            Vec3d c = Vec3d.ZERO;
            for (EntityGreatDane d : pack) {
                c = c.add(d.getPos());
            }
            c = c.multiply(1.0 / pack.size());
            if (dog.squaredDistanceTo(c) < 7 * 7) {
                return false;
            }
            dog.getNavigation().startMovingTo(c.x, c.y, c.z, 1.0);
            return true;
        }

        @Override
        public boolean shouldContinue() {
            return dog.getTarget() == null && !dog.getNavigation().isIdle();
        }

    }

    /** Follow mode: attacks what its owner just hit with a skill (AC skills don't count as his attacks). */
    static class OwnerSkillTargetGoal extends TrackTargetGoal {

        private final EntityGreatDane dog;
        private LivingEntity found;

        OwnerSkillTargetGoal(EntityGreatDane dog) {
            super(dog, false);
            this.dog = dog;
            setControls(EnumSet.of(Control.TARGET));
        }

        @Override
        public boolean canStart() {
            if (!dog.isTamed() || dog.getMode() != FOLLOW || !(dog.getOwner() instanceof PlayerEntity owner)) {
                return false;
            }
            found = RobotTargets.recentSkillTarget(owner, 60);
            return found != null && found != dog.getTarget() && dog.canAttackWithOwner(found, owner) && dog.canTarget(found);
        }

        @Override
        public void start() {
            dog.setTarget(found);
            super.start();
        }

    }

}
