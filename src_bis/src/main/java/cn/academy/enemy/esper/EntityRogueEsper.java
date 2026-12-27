package cn.academy.enemy.esper;

import cn.academy.assembly.PlanLoot;
import cn.academy.enemy.Gestures;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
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
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.UUID;

/**
 * A rogue esper of Academy City (not part of the original mod): a delinquent with a power, who roams the surface at
 * night in small gangs of 1 to 3, sometimes led by a Level 3 leader. Each one draws his power (EsperPowers), which
 * chooses and runs his attacks; this class does the rest (the fight at a distance, the gang, the data synced to the
 * clients). Spec: ROGUE_ESPER.md.
 */
public class EntityRogueEsper extends HostileEntity {

    /** The skins of the common espers (rogue_esper_0 to 11), whatever their power; from GIRLS on, the girls'. */
    public static final int SKINS = 12, GIRLS = 6;
    /** The chance that the first of a gang that spawns naturally is a leader (Level 3). */
    public static final float LEADER_CHANCE = 0.25f;
    /** How long (ticks) a pose fades into the next one. */
    public static final float POSE_BLEND = 3;

    private static final TrackedData<Byte> POWER = DataTracker.registerData(EntityRogueEsper.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Byte> LEVEL = DataTracker.registerData(EntityRogueEsper.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Byte> SKIN = DataTracker.registerData(EntityRogueEsper.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Boolean> LEADER =
            DataTracker.registerData(EntityRogueEsper.class, TrackedDataHandlerRegistry.BOOLEAN);
    /** The action running: (sequence << 8) | action, so that the clients see an action started twice in a row. */
    private static final TrackedData<Integer> ACTION =
            DataTracker.registerData(EntityRogueEsper.class, TrackedDataHandlerRegistry.INTEGER);
    /** Where a continuous attack (the jet) is aimed: a unit vector, zero when there is none. */
    private static final TrackedData<Vector3f> AIM = DataTracker.registerData(EntityRogueEsper.class, TrackedDataHandlerRegistry.VECTOR3F);

    private final int[] cooldowns = new int[8];
    private int actionTicks, actionSeq, toldSeq;
    /** The damage he took since his action started. */
    private float actionDamage;
    /** Server: a point that his action remembers (where a telekinetic holds his catch). */
    @Nullable
    public Vec3d actionPoint;
    /** The esper he follows (the first of his gang), null if he leads it or is alone. */
    @Nullable
    private UUID gangLeader;
    private int gangCheck;

    // ---- Client: the pose played and the one fading out, his hands (from the last frame drawn)

    public int clientAction, clientLastAction, clientActionTicks, clientLastTicks;
    public int clientSinceChange = 100;
    private int clientActionId = -1;
    /** Out of a fight: the ticks left of his power's little trick, over his palm (client only, cosmetic). */
    public int clientTrick;
    /** How much his hands are in his pockets (out of a fight), how much he holds his trick up (0 to 1, smoothed). */
    public float clientPocket = 1, clientPrevPocket = 1, clientTrickPose, clientPrevTrickPose;
    /** How fast he goes (0 to 1, smoothed): the wind in a leader's coat, in the sukeban's skirt (client only). */
    public float clientClothSpeed, clientPrevClothSpeed;
    /** The bit of the ground that floats over his palm during his trick (EsperPower#playsWithPebble). */
    @Nullable
    public BlockState clientPebble;
    @Nullable
    public Vec3d clientRightHand, clientLeftHand, clientBetweenHands;
    public int clientHandAge = -100;

    public EntityRogueEsper(EntityType<? extends EntityRogueEsper> type, World world) {
        super(type, world);
        experiencePoints = 8;
        if (!world.isClient) {   // drawn here, not in initialize: /summon with data doesn't call it
            dataTracker.set(SKIN, (byte) random.nextInt(SKINS));
            setPower(EsperPowers.random(random));
        }
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 24)
                .add(EntityAttributes.GENERIC_ARMOR, 2)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.28)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(POWER, (byte) 0);
        builder.add(LEVEL, (byte) 2);
        builder.add(SKIN, (byte) 0);
        builder.add(LEADER, false);
        builder.add(ACTION, 0);
        builder.add(AIM, new Vector3f());
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new CombatGoal());
        goalSelector.add(4, new FollowGangGoal());
        goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 10));
        goalSelector.add(7, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this, EntityRogueEsper.class).setGroupRevenge());
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    // ---- Data

    public EsperPower getPower() {
        return EsperPowers.byIndex(dataTracker.get(POWER));
    }

    public void setPower(EsperPower p) {
        dataTracker.set(POWER, (byte) EsperPowers.indexOf(p));
    }

    public int getLevel() {
        return dataTracker.get(LEVEL);
    }

    public boolean isLeader() {
        return dataTracker.get(LEADER);
    }

    /** The skin of a common esper (a leader has his power's: rogue_esper_leader_*). */
    public int getSkin() {
        return dataTracker.get(SKIN);
    }

    public boolean isGirl() {
        return !isLeader() && getSkin() >= GIRLS;
    }

    public int getAction() {
        return dataTracker.get(ACTION) & 0xFF;
    }

    public Vec3d getAim() {
        Vector3f v = dataTracker.get(AIM);
        return new Vec3d(v.x, v.y, v.z);
    }

    public void setAim(Vec3d v) {
        dataTracker.set(AIM, new Vector3f((float) v.x, (float) v.y, (float) v.z));
    }

    /** Starts an action of his power (0: none). */
    public void startAction(int action) {
        actionSeq = (actionSeq + 1) & 0xFFFFFF;
        dataTracker.set(ACTION, actionSeq << 8 | (action & 0xFF));
        actionTicks = 0;
        actionDamage = 0;
    }

    /** What he has just begun is told at once (Gestures): his hands are where his power is heard. */
    private void tellAction() {
        if (actionSeq != toldSeq) {
            toldSeq = actionSeq;
            if (getAction() != 0) {
                Gestures.tell(this, ACTION, AIM);
            }
        }
    }

    /** Server: the damage he took since his action started. */
    public float getActionDamage() {
        return actionDamage;
    }

    public int cooldown(int slot) {
        return cooldowns[slot];
    }

    public void setCooldown(int slot, int ticks) {
        cooldowns[slot] = ticks;
    }

    /** Makes him the leader of his gang: Level 3, his own skin, a little taller, tougher. */
    public void becomeLeader() {
        dataTracker.set(LEADER, true);
        dataTracker.set(LEVEL, (byte) 3);
        base(EntityAttributes.GENERIC_MAX_HEALTH, 40);
        base(EntityAttributes.GENERIC_ARMOR, 4);
        base(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.30);
        base(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4);
        base(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.3);
        base(EntityAttributes.GENERIC_SCALE, 1.08);
        setHealth(getMaxHealth());
        experiencePoints = 20;
    }

    private void base(RegistryEntry<EntityAttribute> attribute, double value) {
        EntityAttributeInstance i = getAttributeInstance(attribute);
        if (i != null) {
            i.setBaseValue(value);
        }
    }

    /** What the espers of a gang that spawns together share: who leads it (the first one). */
    public record GangData(UUID leader) implements EntityData {}

    @Override
    @Nullable
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason,
                                 @Nullable EntityData entityData) {
        super.initialize(world, difficulty, reason, entityData);
        setLeftHanded(false);   // his power comes out of his right hand
        if (entityData instanceof GangData gang) {
            gangLeader = gang.leader();
            return entityData;
        }
        if ((reason == SpawnReason.NATURAL || reason == SpawnReason.CHUNK_GENERATION) && random.nextFloat() < LEADER_CHANCE) {
            becomeLeader();
        }
        return new GangData(getUuid());
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putString("Power", getPower().id);
        nbt.putByte("Level", (byte) getLevel());
        nbt.putBoolean("Leader", isLeader());
        nbt.putByte("Skin", (byte) getSkin());
        if (gangLeader != null) {
            nbt.putUuid("GangLeader", gangLeader);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        EsperPower p = EsperPowers.byId(nbt.getString("Power"));
        if (p != null) {
            setPower(p);
        }
        if (nbt.contains("Level")) {
            dataTracker.set(LEVEL, (byte) MathHelper.clamp(nbt.getByte("Level"), 0, 5));
        }
        if (nbt.contains("Skin")) {
            dataTracker.set(SKIN, (byte) MathHelper.clamp(nbt.getByte("Skin"), 0, SKINS - 1));
        }
        dataTracker.set(LEADER, nbt.getBoolean("Leader"));
        if (isLeader()) {
            experiencePoints = 20;
        }
        gangLeader = nbt.containsUuid("GangLeader") ? nbt.getUuid("GangLeader") : null;
        // the leader's spawn egg, or /summon academy:rogue_esper ~ ~ ~ {SpawnAsLeader:1b} (never saved back)
        if (nbt.getBoolean("SpawnAsLeader")) {
            becomeLeader();
        }
    }

    // ---- What he is

    /** "Rogue Pyrokinetic (Level 2)", "Pyrokinetic Gang Leader (Level 3)". */
    @Override
    protected Text getDefaultName() {
        return Text.translatable(isLeader() ? "ac.rogue_esper.name_leader" : "ac.rogue_esper.name", getPower().kindName(),
                getLevel());
    }

    /** A pyrokinetic doesn't burn (fire, lava); another power wouldn't protect him. */
    @Override
    public boolean isFireImmune() {
        return super.isFireImmune() || getPower().isFireImmune();
    }

    /** The rogue espers never fight each other. */
    @Override
    public boolean isTeammate(Entity other) {
        return other instanceof EntityRogueEsper || super.isTeammate(other);
    }

    /** Whether two entities are rogue espers or the blocks they lifted (their attacks spare each other). */
    public static boolean allies(@Nullable Entity a, @Nullable Entity b) {
        return isGang(a) && isGang(b);
    }

    private static boolean isGang(@Nullable Entity e) {
        return e instanceof EntityRogueEsper || e instanceof EntityLiftedBlock b && b.getOwner() instanceof EntityRogueEsper;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        float before = getHealth();
        boolean hurt = super.damage(source, amount);
        if (hurt && !getWorld().isClient && isAlive()) {
            actionDamage += before - getHealth();
            getPower().onHurt(this);
            tellAction();
        }
        return hurt;
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit) {
            getPower().onMeleeHit(this, target);
        }
        return hit;
    }

    /** A stolen plan, now and then (the same for every power: his loot doesn't tell which one he had). */
    @Override
    protected void dropLoot(DamageSource source, boolean causedByPlayer) {
        super.dropLoot(source, causedByPlayer);
        PlanLoot.drop(this, causedByPlayer ? attackingPlayer : null, isLeader() ? 0.4f : 0.08f, null);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_PLAYER_DEATH;
    }

    /** A point by him (blocks, scaled with him): to his right, up from his feet, forward along his body. */
    public Vec3d bodyPoint(double right, double up, double forward) {
        float s = getScale();
        Vec3d f = Vec3d.fromPolar(0, getBodyYaw()), r = new Vec3d(-f.z, 0, f.x);
        return getPos().add(r.multiply(right * s)).add(f.multiply(forward * s)).add(0, up * s, 0);
    }

    /** Client: where one of his hands is (from the last frame drawn, or roughly if he wasn't drawn). */
    public Vec3d clientHand(boolean right) {
        Vec3d h = right ? clientRightHand : clientLeftHand;
        return h != null && age - clientHandAge <= 2 ? h : bodyPoint(right ? 0.37 : -0.37, 0.75, 0.1);
    }

    /** Client: the point between his hands raised over his head (the volley's fireball). */
    public Vec3d clientHandsMiddle() {
        return clientBetweenHands != null && age - clientHandAge <= 2 ? clientBetweenHands : bodyPoint(0, 2.3, 0.1);
    }

    // ---- Life

    @Override
    protected void mobTick() {
        super.mobTick();
        for (int i = 0; i < cooldowns.length; ++i) {
            if (cooldowns[i] > 0) {
                --cooldowns[i];
            }
        }
        int a = getAction();
        if (a != 0) {
            int seq = actionSeq;
            boolean going = getPower().tickAction(this, a, actionTicks++, getTarget());
            if (!going && seq == actionSeq) {   // over, and it didn't chain into another action
                startAction(0);
            }
        }
        tellAction();
        if (++gangCheck >= 10) {
            gangCheck = 0;
            joinGangFight();
        }
    }

    /** A gang fights together: when the one he follows takes a target, he takes it too. */
    private void joinGangFight() {
        if (getTarget() != null || gangLeader == null) {
            return;
        }
        EntityRogueEsper l = gangLeaderEntity();
        LivingEntity t = l == null ? null : l.getTarget();
        if (t != null && t.isAlive() && canTarget(t) && squaredDistanceTo(t) < 32 * 32) {
            setTarget(t);
        }
    }

    @Nullable
    private EntityRogueEsper gangLeaderEntity() {
        if (gangLeader == null || !(getWorld() instanceof ServerWorld sw)) {
            return null;
        }
        return sw.getEntity(gangLeader) instanceof EntityRogueEsper r && r.isAlive() && squaredDistanceTo(r) < 64 * 64 ? r : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            clientTick();
        }
    }

    private void clientTick() {
        int id = dataTracker.get(ACTION);
        if (id != clientActionId) {
            clientLastAction = clientAction;
            clientLastTicks = clientActionTicks;
            clientSinceChange = 0;
            clientActionId = id;
            clientAction = id & 0xFF;
            clientActionTicks = 0;
        } else {
            ++clientActionTicks;
            if (clientSinceChange < 100) {
                ++clientSinceChange;
            }
        }
        getPower().clientTick(this, clientAction, clientActionTicks);
        boolean calm = !isAttacking() && clientAction == 0;
        clientPrevPocket = clientPocket;
        clientPrevTrickPose = clientTrickPose;
        clientPocket += ((calm ? 1 : 0) - clientPocket) * 0.2f;
        clientTrickPose += ((calm && clientTrick > 0 ? 1 : 0) - clientTrickPose) * 0.25f;
        double dx = getX() - prevX, dz = getZ() - prevZ;
        clientPrevClothSpeed = clientClothSpeed;
        clientClothSpeed += ((float) MathHelper.clamp(Math.sqrt(dx * dx + dz * dz) * 2.6, 0, 1) - clientClothSpeed) * 0.18f;
    }

    /** Natural spawns: on the surface (under the sky), in the dark (the night) like the monsters. */
    public static boolean canSpawn(EntityType<EntityRogueEsper> type, ServerWorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        if (reason != SpawnReason.NATURAL && reason != SpawnReason.CHUNK_GENERATION) {
            return HostileEntity.canSpawnIgnoreLightLevel(type, world, reason, pos, random);
        }
        return world.isSkyVisible(pos) && HostileEntity.canSpawnInDark(type, world, reason, pos, random);
    }

    // ---- Goals

    /**
     * The fight, the same for every power: he keeps the power's distance (circling around his target like a
     * skeleton, backing off, coming closer when it is far or hidden) and lets his power start its attacks.
     */
    final class CombatGoal extends Goal {

        private int seeTicks, strafeTicks, repath;
        private boolean left;

        CombatGoal() {
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        private boolean valid(@Nullable LivingEntity t) {
            return t != null && t.isAlive() && canTarget(t) && squaredDistanceTo(t) < 48 * 48;
        }

        @Override
        public boolean canStart() {
            return valid(getTarget());
        }

        @Override
        public boolean shouldContinue() {
            return valid(getTarget());
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void start() {
            setAttacking(true);
            seeTicks = 0;
            repath = 0;
            left = random.nextBoolean();
        }

        @Override
        public void stop() {
            setAttacking(false);
            getNavigation().stop();
            if (getTarget() != null && !valid(getTarget())) {
                setTarget(null);
            }
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) {
                return;
            }
            double dist = distanceTo(t);
            boolean see = getVisibilityCache().canSee(t);
            seeTicks = see ? Math.max(seeTicks, 0) + 1 : Math.min(seeTicks, 0) - 1;
            EsperPower power = getPower();
            int a = getAction();
            EsperPower.Movement mv = a == 0 ? EsperPower.Movement.FREE : power.movement(a);
            getLookControl().lookAt(t, 30, 30);
            if (mv == EsperPower.Movement.ROOTED) {
                getNavigation().stop();
                lookAtEntity(t, 30, 30);
            } else {
                move(t, dist, power, mv == EsperPower.Movement.SLOW ? 0.5f : 1f);
            }
            if (a == 0) {
                power.chooseAttack(EntityRogueEsper.this, t, dist, see && seeTicks >= 3);
            }
        }

        private void move(LivingEntity t, double dist, EsperPower power, float speed) {
            float min = power.minRange(EntityRogueEsper.this), max = power.maxRange(EntityRogueEsper.this);
            if (dist > max || seeTicks < -20) {   // too far, or hidden for a while: he comes closer
                if (--repath <= 0) {
                    getNavigation().startMovingTo(t, speed);
                    repath = 10;
                }
                return;
            }
            getNavigation().stop();
            repath = 0;
            if (++strafeTicks >= 20) {
                strafeTicks = 0;
                if (random.nextFloat() < 0.3f) {
                    left = !left;
                }
            }
            float forward = dist < min ? -0.5f : dist > (min + max) / 2 + 2 ? 0.35f : 0;
            getMoveControl().strafeTo(forward * speed, (left ? 0.5f : -0.5f) * speed);
            if (horizontalCollision && isOnGround() && canHop()) {
                getJumpControl().setActive();
            }
            lookAtEntity(t, 30, 30);
        }

        /** Whether what stops him is one block high: out of the holes of a telekinetic, up a slope (strafing can't). */
        private boolean canHop() {
            BlockPos p = getBlockPos();
            if (!free(p.up(2))) {
                return false;
            }
            for (Direction d : Direction.Type.HORIZONTAL) {
                BlockPos q = p.offset(d);
                if (!free(q) && free(q.up()) && free(q.up(2)) &&
                        getBoundingBox().offset(d.getOffsetX() * 0.1, 0, d.getOffsetZ() * 0.1).intersects(new Box(q))) {
                    return true;
                }
            }
            return false;
        }

        private boolean free(BlockPos p) {
            return getWorld().getBlockState(p).getCollisionShape(getWorld(), p).isEmpty();
        }

    }

    /** Out of a fight, the espers of a gang follow its first one. */
    final class FollowGangGoal extends Goal {

        @Nullable
        private EntityRogueEsper leader;
        private int repath;

        FollowGangGoal() {
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public boolean canStart() {
            if (getTarget() != null || gangLeader == null || random.nextInt(10) != 0) {
                return false;
            }
            leader = gangLeaderEntity();
            return leader != null && squaredDistanceTo(leader) > 7 * 7;
        }

        @Override
        public boolean shouldContinue() {
            return getTarget() == null && leader != null && leader.isAlive() && squaredDistanceTo(leader) > 3 * 3;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            leader = null;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (leader != null && --repath <= 0) {
                repath = 10;
                getNavigation().startMovingTo(leader, 1.0);
            }
        }

    }

}
