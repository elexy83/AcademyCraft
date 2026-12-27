package cn.academy.enemy;

import cn.academy.ACItems;
import cn.academy.assembly.AssemblyContent;
import cn.academy.assembly.PlanLoot;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The HsPS-15 "Large Weapon" powered suit of Academy City (not part of the original mod), unmanned (driven by an AI)
 * as an enemy: 2.5 m of plate armor under a cylindrical helmet, a backpack reloading its anti-barrier revolver
 * shotgun. It roams in squads of 2 or 3 sharing a camouflage (green, blue-purple, blue-grey, brown, rarely pink),
 * day and night, and attacks the players it meets: shots of its shotgun (6 in the drum, then it reloads from its
 * backpack), a blank shot whose shock wave throws back what is close, great leaps toward its target. A mini boss:
 * 80 health, heavy armor. It may drop its shotgun (and shells).
 */
public class EntityPoweredSuit extends HostileEntity {

    public static final String[] CAMOS = { "green", "blue", "grey", "brown", "pink" };
    public static final int DRUM = 6;
    private static final byte STATUS_FIRE = 102, STATUS_BLANK = 103;
    /** At most one new squad every 10 minutes in a world; rare. */
    private static final long SQUAD_COOLDOWN = 12000;
    private static final int SQUAD_CHANCE = 80;
    private static final Map<World, Long> LAST_SQUAD = new WeakHashMap<>();

    private static final TrackedData<Integer> VARIANT =
            DataTracker.registerData(EntityPoweredSuit.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> AIMING =
            DataTracker.registerData(EntityPoweredSuit.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> RELOADING =
            DataTracker.registerData(EntityPoweredSuit.class, TrackedDataHandlerRegistry.BOOLEAN);

    // Squad
    private boolean squadLeader;
    @Nullable
    private UUID leader;
    @Nullable
    private BlockPos patrolTarget;

    private int drum = DRUM, fireCooldown, blankCooldown, leapCooldown, reloadTicks;

    // Client: the animation state (PoweredSuitRender)
    public int recoilTicks, blankTicks, landTicks;
    /** The pitch of its aim (degrees), its aim (0: gun lowered, 1: aimed), its leap (0..1) and tucked legs (0..1). */
    public float gunPitch, prevGunPitch, aimAnim, prevAimAnim, airAnim, prevAirAnim, tuckAnim = 1, prevTuckAnim = 1;
    /** The angle of its drum (degrees). */
    public float drumAngle, prevDrumAngle;
    /** Ticks into the reload animation (50 long), -1: none. */
    public int reloadAnim = -1, prevReloadAnim = -1;
    private float drumTarget;
    private boolean wasOnGround = true;
    private double lastVy;

    public EntityPoweredSuit(EntityType<? extends EntityPoweredSuit> type, World world) {
        super(type, world);
        experiencePoints = 30;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 80)
                .add(EntityAttributes.GENERIC_ARMOR, 14)
                .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 6)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.9)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.24)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.2);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(VARIANT, 0);
        builder.add(AIMING, false);
        builder.add(RELOADING, false);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(2, new CombatGoal(this));
        goalSelector.add(4, new SquadPatrolGoal(this));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 12f));
        goalSelector.add(7, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this).setGroupRevenge());
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
        // the hostile mobs too (zombies, skeletons... and Baba Yoshio's robots), not the other suits
        targetSelector.add(3, new ActiveTargetGoal<>(this, net.minecraft.entity.mob.MobEntity.class, 10, true, false,
                e -> e instanceof net.minecraft.entity.mob.Monster && !(e instanceof EntityPoweredSuit s && sameSide(this, s)) ||
                        e instanceof cn.academy.enemy.baba.EntityGreatDane d && !d.isTamed() ||
                        // Sogiita Gunha, who fights them wherever he finds them
                        e instanceof cn.academy.enemy.sogiita.EntitySogiita &&
                                cn.academy.ability.vanilla.mentalout.MentalOutHelper.controller(this) == null ||
                        cn.academy.ability.vanilla.mentalout.MentalOutHelper.controller(e) != null &&
                                cn.academy.ability.vanilla.mentalout.MentalOutHelper.controller(this) == null));
    }

    // ---- State

    public int getVariant() {
        return dataTracker.get(VARIANT);
    }

    public String getCamo() {
        return CAMOS[MathHelper.clamp(getVariant(), 0, CAMOS.length - 1)];
    }

    public boolean isAiming() {
        return dataTracker.get(AIMING);
    }

    public boolean isReloading() {
        return dataTracker.get(RELOADING);
    }

    private static int randomVariant(Random random) {
        int r = random.nextInt(100);
        return r < 30 ? 0 : r < 60 ? 1 : r < 85 ? 2 : r < 97 ? 3 : 4;
    }

    /** The data shared by the members of a squad spawned together: their leader and their camouflage. */
    record SquadData(UUID leader, int variant) implements EntityData {}

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                                 @Nullable EntityData entityData) {
        EntityData data = super.initialize(world, difficulty, spawnReason, entityData);
        if (entityData instanceof SquadData squad) {
            leader = squad.leader();
            dataTracker.set(VARIANT, squad.variant());
            return squad;
        }
        squadLeader = true;
        dataTracker.set(VARIANT, randomVariant(getRandom()));
        return new SquadData(getUuid(), getVariant());
    }

    /** Natural spawning: day and night under the sky, rarely, in squads (at most one new squad every 10 minutes). */
    public static boolean canSpawn(EntityType<EntityPoweredSuit> type, ServerWorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (reason != SpawnReason.NATURAL) {
            return HostileEntity.canSpawnIgnoreLightLevel(type, world, reason, pos, random);
        }
        if (!world.isSkyVisible(pos) || !HostileEntity.canMobSpawn(type, world, reason, pos, random)) {
            return false;
        }
        List<EntityPoweredSuit> near = world.getEntitiesByClass(EntityPoweredSuit.class, new Box(pos).expand(96), e -> true);
        Vec3d at = Vec3d.ofCenter(pos);
        if (!near.isEmpty()) { // the other members of a squad being spawned
            return near.size() < 3 && near.stream().allMatch(e -> e.age < 5 && e.squaredDistanceTo(at) < 16 * 16);
        }
        World w = world.toServerWorld();
        Long last = LAST_SQUAD.get(w);
        if (last != null && w.getTime() - last < SQUAD_COOLDOWN || random.nextInt(SQUAD_CHANCE) != 0) {
            return false;
        }
        LAST_SQUAD.put(w, w.getTime());
        return true;
    }

    // ---- Life

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            clientTick();
            return;
        }
        if (fireCooldown > 0) {
            --fireCooldown;
        }
        if (blankCooldown > 0) {
            --blankCooldown;
        }
        if (leapCooldown > 0) {
            --leapCooldown;
        }
        if (reloadTicks > 0 && --reloadTicks == 0) {
            drum = DRUM;
            dataTracker.set(RELOADING, false);
            playSound(SoundEvents.ITEM_CROSSBOW_LOADING_END.value(), 1.0f, 0.7f);
        }
    }

    /** The animation state of the client (see the fields above). */
    private void clientTick() {
        if (recoilTicks > 0) {
            --recoilTicks;
        }
        if (blankTicks > 0) {
            --blankTicks;
        }
        if (landTicks > 0) {
            --landTicks;
        }
        // the gun: aimed at its target or lowered on patrol
        prevGunPitch = gunPitch;
        gunPitch += MathHelper.clamp((isAiming() ? getPitch() : 0) - gunPitch, -12, 12);
        prevAimAnim = aimAnim;
        aimAnim += MathHelper.clamp((isAiming() && isAlive() ? 1 : 0) - aimAnim, -0.15f, 0.15f);
        // reloading: the gun over its right shoulder, the drawer of the backpack slides out under the drum and feeds
        // its six chambers, then the gun comes back
        prevReloadAnim = reloadAnim;
        if (isReloading() && isAlive()) {
            if (reloadAnim < 0) {
                reloadAnim = prevReloadAnim = 0;
            } else if (reloadAnim < 50) {
                ++reloadAnim;
            }
            if (reloadAnim == 10) {
                localSound(SoundEvents.BLOCK_PISTON_EXTEND, 0.35f, 1.7f);
            } else if (reloadAnim >= 15 && reloadAnim <= 30 && (reloadAnim - 15) % 3 == 0) {
                drumTarget += 60;
                localSound(SoundEvents.ITEM_CROSSBOW_LOADING_MIDDLE.value(), 0.6f, 1.3f);
            } else if (reloadAnim == 32) {
                localSound(SoundEvents.BLOCK_PISTON_CONTRACT, 0.35f, 1.7f);
            }
        } else if (reloadAnim >= 0) {
            if (reloadAnim < 40) {
                reloadAnim = prevReloadAnim = 40;
            }
            if (++reloadAnim > 50) {
                reloadAnim = prevReloadAnim = -1;
            }
        }
        prevDrumAngle = drumAngle;
        drumAngle += MathHelper.clamp(drumTarget - drumAngle, -20, 20);
        // its great leaps: legs tucked while it rises, a crouch and a cloud of dust when it lands
        double vy = getY() - prevY;
        boolean ground = isOnGround();
        prevAirAnim = airAnim;
        prevTuckAnim = tuckAnim;
        airAnim += MathHelper.clamp((ground ? 0 : 1) - airAnim, -0.25f, 0.25f);
        tuckAnim += MathHelper.clamp((vy > 0.02 ? 1 : 0.3f) - tuckAnim, -0.12f, 0.12f);
        if (ground && !wasOnGround && lastVy < -0.45) {
            landTicks = 8;
            BlockState below = getWorld().getBlockState(getBlockPos().down());
            if (!below.isAir()) {
                for (int i = 0; i < 24; ++i) {
                    double a = Math.PI * 2 * i / 24;
                    getWorld().addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, below),
                            getX() + Math.cos(a) * 0.7, getY() + 0.05, getZ() + Math.sin(a) * 0.7,
                            Math.cos(a) * 0.25, 0.12, Math.sin(a) * 0.25);
                }
            }
            getWorld().playSound(getX(), getY(), getZ(), SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.HOSTILE,
                    1.0f, 0.55f, false);
        }
        wasOnGround = ground;
        lastVy = vy;
    }

    private void localSound(SoundEvent sound, float volume, float pitch) {
        getWorld().playSound(getX(), getY() + 1.7, getZ(), sound, SoundCategory.HOSTILE, volume, pitch, false);
    }

    /** The muzzle of its shotgun, held before its chest on its right, pointing where it looks. */
    private Vec3d muzzle() {
        double yaw = Math.toRadians(bodyYaw);
        Vec3d fwd = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        return getPos().add(0, 1.58, 0).add(fwd.multiply(1.35)).add(right.multiply(0.12));
    }

    void shoot(LivingEntity target) {
        Vec3d from = muzzle();
        EntitySuitShell shell = new EntitySuitShell(getWorld(), this, 10f);
        shell.setPosition(from);
        Vec3d to = target.getPos().add(0, target.getHeight() * 0.55, 0).subtract(from);
        double horizontal = Math.sqrt(to.x * to.x + to.z * to.z);
        shell.setVelocity(to.x, to.y + horizontal * 0.02, to.z, 2.6f, 2.5f);
        getWorld().spawnEntity(shell);
        --drum;
        getWorld().sendEntityStatus(this, STATUS_FIRE);
        getWorld().playSound(null, from.x, from.y, from.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE,
                0.9f, 1.7f);
        if (drum <= 0) {
            reloadTicks = 50;
            dataTracker.set(RELOADING, true);
            playSound(SoundEvents.ITEM_CROSSBOW_LOADING_START.value(), 1.0f, 0.7f);
        }
    }

    /**
     * Whether two suits fight on the same side: both free, or controlled (Mental Out) by the same player; not when
     * Mental Out turned them against each other (Mind Scramble, Common Enemy).
     */
    public static boolean sameSide(net.minecraft.entity.Entity a, net.minecraft.entity.Entity b) {
        if (cn.academy.ability.vanilla.mentalout.MentalOutHelper.turnedAgainst(a, b)) {
            return false;
        }
        return java.util.Objects.equals(cn.academy.ability.vanilla.mentalout.MentalOutHelper.controller(a),
                cn.academy.ability.vanilla.mentalout.MentalOutHelper.controller(b));
    }

    /** A blank shot: its shock wave throws back and stuns what stands close in front of it. */
    void blank() {
        Vec3d from = muzzle();
        Vec3d look = getRotationVec(1);
        for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(5),
                e -> e != this && e.isAlive() && !(e instanceof EntityPoweredSuit s && sameSide(this, s)))) {
            Vec3d to = e.getPos().subtract(getPos());
            if (to.lengthSquared() > 25 || to.normalize().dotProduct(new Vec3d(look.x, 0, look.z).normalize()) < 0.3) {
                continue;
            }
            e.damage(getDamageSources().mobAttack(this), 4);
            if (cn.academy.ability.vanilla.vecmanip.skill.VecReflection.reflects(e)) {
                continue;   // a Vector Reflection absorbs the shock wave: not thrown back nor stunned
            }
            Vec3d push = new Vec3d(to.x, 0, to.z).normalize();
            e.addVelocity(push.x * 1.6, 0.45, push.z * 1.6);
            e.velocityModified = true;
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1), this);
        }
        getWorld().sendEntityStatus(this, STATUS_BLANK);
        getWorld().playSound(null, from.x, from.y, from.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE,
                1.3f, 1.2f);
    }

    /** A great leap toward its target. */
    void leap(LivingEntity target) {
        Vec3d to = target.getPos().subtract(getPos());
        Vec3d dir = new Vec3d(to.x, 0, to.z);
        double dist = dir.length();
        dir = dist < 1e-6 ? Vec3d.ZERO : dir.multiply(1 / dist);
        double speed = Math.min(1.4, 0.35 + dist * 0.07);
        setVelocity(dir.x * speed, 0.95, dir.z * speed);
        velocityDirty = true;
        playSound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 0.6f);
    }

    @Override
    public void handleStatus(byte status) {
        if (status == STATUS_FIRE) {
            recoilTicks = 6;
            drumTarget += 60;
            Vec3d m = muzzle();
            for (int i = 0; i < 6; ++i) {
                getWorld().addParticle(i < 2 ? ParticleTypes.FLAME : ParticleTypes.SMOKE, m.x, m.y, m.z,
                        (getRandom().nextDouble() - 0.5) * 0.1, 0.02, (getRandom().nextDouble() - 0.5) * 0.1);
            }
        } else if (status == STATUS_BLANK) {
            blankTicks = 10;
            Vec3d m = muzzle();
            for (int i = 0; i < 24; ++i) {
                double a = Math.PI * 2 * i / 24;
                getWorld().addParticle(ParticleTypes.CLOUD, m.x, m.y - 0.3, m.z, Math.cos(a) * 0.4, 0.05, Math.sin(a) * 0.4);
            }
            getWorld().addParticle(ParticleTypes.EXPLOSION, m.x, m.y, m.z, 0, 0, 0);
        } else {
            super.handleStatus(status);
        }
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false; // built for its great leaps
    }

    @Override
    protected void dropLoot(DamageSource damageSource, boolean causedByPlayer) {
        super.dropLoot(damageSource, causedByPlayer);
        if (!causedByPlayer) {
            return;
        }
        Random random = getRandom();
        if (random.nextFloat() < 0.15f) {
            ItemStack gun = new ItemStack(EnemyContent.REVOLVER_SHOTGUN);
            ItemRevolverShotgun.setDrum(gun, random.nextInt(DRUM + 1));
            dropStack(gun);
        }
        if (random.nextFloat() < 0.6f) {
            dropStack(new ItemStack(EnemyContent.SHELL, 2 + random.nextInt(3)));
        }
        if (random.nextFloat() < 0.5f) {
            dropStack(new ItemStack(ACItems.reinforced_iron_plate, 1 + random.nextInt(2)));
        }
        if (random.nextFloat() < 0.5f) {
            dropStack(new ItemStack(AssemblyContent.SUIT_ACTUATOR, 1 + random.nextInt(2)));
        }
        PlanLoot.drop(this, attackingPlayer, 0.15f, null);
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
        playSound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 0.8f, 0.9f);
    }

    // ---- Saving

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Camo", getVariant());
        nbt.putInt("Drum", drum);
        nbt.putBoolean("SquadLeader", squadLeader);
        if (leader != null) {
            nbt.putUuid("Leader", leader);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(VARIANT, MathHelper.clamp(nbt.getInt("Camo"), 0, CAMOS.length - 1));
        drum = nbt.contains("Drum") ? nbt.getInt("Drum") : DRUM;
        squadLeader = nbt.getBoolean("SquadLeader");
        leader = nbt.containsUuid("Leader") ? nbt.getUuid("Leader") : null;
    }

    // ---- Goals

    /**
     * The fight: it aims at its target, keeps 6 to 16 blocks from it and fires its shotgun (6 shots, then it reloads
     * from its backpack); a blank shot when the target comes too close; a great leap when it is far or hidden.
     */
    static class CombatGoal extends Goal {

        private final EntityPoweredSuit suit;
        private int repath;

        CombatGoal(EntityPoweredSuit suit) {
            this.suit = suit;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Nullable
        private LivingEntity target() {
            LivingEntity t = suit.getTarget();
            return t != null && t.isAlive() && !(t instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) ? t : null;
        }

        @Override
        public boolean canStart() {
            return target() != null;
        }

        @Override
        public boolean shouldContinue() {
            LivingEntity t = target();
            return t != null && suit.squaredDistanceTo(t) < 48 * 48;
        }

        @Override
        public void start() {
            suit.dataTracker.set(AIMING, true);
            repath = 0;
        }

        @Override
        public void stop() {
            suit.dataTracker.set(AIMING, false);
            suit.getNavigation().stop();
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
            suit.getLookControl().lookAt(t, 30, 30);
            double d = suit.distanceTo(t);
            boolean sees = suit.getVisibilityCache().canSee(t);
            if (--repath <= 0) {
                repath = 10;
                if (d > 16 || !sees) {
                    suit.getNavigation().startMovingTo(t, 1.0);
                } else if (d < 6) {
                    Vec3d away = suit.getPos().subtract(t.getPos()).multiply(1, 0, 1);
                    away = away.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : away.normalize();
                    Vec3d to = suit.getPos().add(away.multiply(4));
                    suit.getNavigation().startMovingTo(to.x, to.y, to.z, 0.9);
                } else {
                    suit.getNavigation().stop();
                }
            }
            if (d < 4.5 && sees && suit.blankCooldown <= 0) {
                suit.blank();
                suit.blankCooldown = 120;
                suit.fireCooldown = Math.max(suit.fireCooldown, 15);
            } else if (sees && !suit.isReloading() && suit.fireCooldown <= 0 && suit.drum > 0 && d < 30) {
                suit.shoot(t);
                suit.fireCooldown = 24;
            }
            if (suit.leapCooldown <= 0 && suit.isOnGround() && (d > 14 || !sees) && d < 40) {
                suit.leap(t);
                suit.leapCooldown = 200;
            }
        }

    }

    /**
     * The squad on patrol: its leader walks toward places 30 to 60 blocks away, one after the other; the others follow
     * it (one takes the lead if it is gone).
     */
    static class SquadPatrolGoal extends Goal {

        private final EntityPoweredSuit suit;

        SquadPatrolGoal(EntityPoweredSuit suit) {
            this.suit = suit;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Nullable
        private EntityPoweredSuit leaderEntity() {
            if (suit.leader == null || !(suit.getWorld() instanceof ServerWorld world)) {
                return null;
            }
            return world.getEntity(suit.leader) instanceof EntityPoweredSuit l && l.isAlive() ? l : null;
        }

        @Override
        public boolean canStart() {
            if (suit.getTarget() != null || !suit.getNavigation().isIdle()) {
                return false;
            }
            if (!suit.squadLeader) {
                EntityPoweredSuit l = leaderEntity();
                if (l == null) {
                    suit.squadLeader = true; // the leader is gone: it leads now
                    suit.leader = null;
                } else {
                    return suit.squaredDistanceTo(l) > 5 * 5;
                }
            }
            return suit.getRandom().nextInt(20) == 0;
        }

        @Override
        public void start() {
            if (suit.squadLeader) {
                if (suit.patrolTarget == null || suit.patrolTarget.isWithinDistance(suit.getPos(), 6)) {
                    double a = suit.getRandom().nextDouble() * Math.PI * 2, r = 30 + suit.getRandom().nextDouble() * 30;
                    BlockPos p = BlockPos.ofFloored(suit.getX() + Math.cos(a) * r, suit.getY(), suit.getZ() + Math.sin(a) * r);
                    suit.patrolTarget = suit.getWorld().getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, p);
                }
                BlockPos t = suit.patrolTarget;
                suit.getNavigation().startMovingTo(t.getX() + 0.5, t.getY(), t.getZ() + 0.5, 0.75);
            } else {
                EntityPoweredSuit l = leaderEntity();
                if (l != null) {
                    suit.getNavigation().startMovingTo(l, 0.85);
                }
            }
        }

        @Override
        public boolean shouldContinue() {
            return suit.getTarget() == null && !suit.getNavigation().isIdle();
        }

    }

}
