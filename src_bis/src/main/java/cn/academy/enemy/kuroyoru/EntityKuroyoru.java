package cn.academy.enemy.kuroyoru;

import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.assembly.PlanLoot;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.ShortCircuit;
import cn.academy.enemy.Gestures;
import cn.academy.enemy.RareAppearances;
import cn.academy.enemy.UniqueState;
import cn.academy.enemy.kuroyoru.ArmPoses.Kind;
import cn.academy.enemy.sogiita.GunhaParticles;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Kuroyoru Umidori (not part of the original mod), a Level 4 of the darkness of Academy City, made a cyborg to have more
 * hands: Bomber Lance, her power, fires lances of nitrogen out of her palms. Spec: KUROYORU_UMIDORI.md.
 * <ul>
 *     <li>She appears very rarely anywhere (KuroyoruContent), crossing the country by great leaps, the nitrogen out of her
 *     palms pushing her (white trails seen from afar), and gets rid of the hostile mobs on her way. Only one of her exists
 *     (UniqueState). Any player she sees is a toy: the duel begins (a boss bar).</li>
 *     <li>First, she fights with her right hand only, an inflatable dolphin under her left arm: lances, fans of lances, a
 *     lance held like a blade, a burst that throws back those who come close.</li>
 *     <li>At half her health: the dolphin bursts, her coat flies away: the sixteen cyborg arms it hid spread out of her
 *     flanks, as many palms. Barrages, rains of lances, whips, a shell of arms, and the great lance that they gather above
 *     her, the most dangerous: wounded enough meanwhile, she loses it. Electricity short-circuits them.</li>
 *     <li>Beaten, she doesn't die: pieces of her arms may stay behind her (Cyborg Arm Fragment: CYBORG.md), and she leaves.
 *     </li>
 * </ul>
 * The animations: assets/academy/animations/kuroyoru.json (their keys match the ticks below).
 */
public class EntityKuroyoru extends PathAwareEntity {

    public static final String ID = "kuroyoru";

    public static final byte ACT_NONE = 0, ACT_SHOT = 1, ACT_SWEEP = 2, ACT_BURST = 3, ACT_LEAP = 4, ACT_VOLLEY = 5,
            ACT_TAUNT = 6, ACT_STEP = 7, ACT_PHASE = 8, ACT_BARRAGE = 9, ACT_RAIN = 10, ACT_WHIP = 11, ACT_SPIN = 12,
            ACT_SHELL = 13, ACT_GREAT = 14, ACT_STUN = 15, ACT_BEATEN = 16;
    /** Action lengths and their key ticks. */
    public static final int SHOT_FIRST = 8, SHOT_EVERY = 6, SWEEP_LEN = 18, SWEEP_HIT = 9, BURST_LEN = 14, BURST_HIT = 6,
            LEAP_GO = 4, VOLLEY_LEN = 22, VOLLEY_HIT = 13, TAUNT_LEN = 40, STEP_LEN = 8, PHASE_LEN = 70, PHASE_OPEN = 14,
            BARRAGE_FIRST = 12, BARRAGE_EVERY = 2, RAIN_LEN = 40, RAIN_FIRST = 8, RAIN_LAST = 22, WHIP_LEN = 36, SPIN_LEN = 30,
            SPIN_GO = 12, SPIN_END = 21, SHELL_LEN = 62, SHELL_OPEN = 47, GREAT_LEN = 104, GREAT_LOCK = 46, GREAT_GO = 58,
            BEATEN_LEN = 112, BEATEN_GO = 84;
    /** When her whips strike: the arms on her right, on her left, all together. */
    public static final int[] WHIP_HITS = { 9, 17, 25 };
    /** What a leap is for (ARG). */
    private static final byte LEAP_MOVE = 0, LEAP_FIRE = 1, LEAP_ROAM = 2;
    /** How far her whips and the arms that she spins reach. */
    private static final double WHIP_REACH = 6.2, SPIN_REACH = 3.7;
    /** The damage that makes her lose the great lance, how long she is stunned then, how long by electricity. */
    private static final float GREAT_BREAK = 28;
    private static final int GREAT_STUN = 60, SHOCK_STUN = 50, SHOCK_COOLDOWN = 240;
    private static final int XP = 120;
    private static final int WHITE = EntityBomberLance.WHITE, PALE = EntityBomberLance.PALE;

    /** The current action in the low byte, a counter above (an action started again is seen by the clients). */
    private static final TrackedData<Integer> ACTION =
            DataTracker.registerData(EntityKuroyoru.class, TrackedDataHandlerRegistry.INTEGER);
    /** A detail of the action: how many lances, what a leap is for, how long she is stunned. */
    private static final TrackedData<Byte> ARG = DataTracker.registerData(EntityKuroyoru.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Boolean> PHASE2 =
            DataTracker.registerData(EntityKuroyoru.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> FIGHTING =
            DataTracker.registerData(EntityKuroyoru.class, TrackedDataHandlerRegistry.BOOLEAN);
    /** What her palms aim at: from her feet to it. */
    private static final TrackedData<Vector3f> AIM =
            DataTracker.registerData(EntityKuroyoru.class, TrackedDataHandlerRegistry.VECTOR3F);

    private static final int M_SHOT = 0, M_VOLLEY = 1, M_SWEEP = 2, M_BURST = 3, M_LEAP = 4, M_BARRAGE = 5, M_RAIN = 6,
            M_WHIP = 7, M_SPIN = 8, M_SHELL = 9, M_GREAT = 10, M_COUNT = 11;

    private final ServerBossBar bossBar = (ServerBossBar) new ServerBossBar(Text.translatable("entity.academy.kuroyoru_umidori"),
            BossBar.Color.BLUE, BossBar.Style.NOTCHED_10).setDarkenSky(false);

    private int actionTicks, actionSeq, toldSeq;
    private int globalCd, volleyCd, burstCd, leapCd, stepCd, barrageCd, rainCd, spinCd, shellCd, greatCd, shockCd;
    private int lastMove = -1, repath, strafeTicks, lostTicks, roamWait = 40;
    private float strafeDir = 1, greatDamage;
    private boolean duel, knockedOut, allowDeath;
    private Vec3d leapFrom = Vec3d.ZERO, leapTo = Vec3d.ZERO;
    private int leapTime, leapBlocked;
    private double leapTop;
    @Nullable
    private UUID duelId, lastPlayerHit;
    private final Set<UUID> hitOnce = new HashSet<>();
    private final List<Falling> rain = new ArrayList<>();

    /** A lance of her rain about to fall: where, when (the world's time) it hits the ground. */
    private record Falling(Vec3d at, long time) {}

    // Client: the current action (see KuroyoruRender), the wind in her coat, her sixteen arms
    public byte clientAction;
    public int clientActionTicks;
    private int clientActionId = -1;
    public float coatSpeed, prevCoatSpeed, coatLift, prevCoatLift;
    public final ArmState arms = new ArmState();

    public EntityKuroyoru(EntityType<? extends EntityKuroyoru> type, World world) {
        super(type, world);
        experiencePoints = 0;   // she isn't killed: see giveLoot
        bossBar.setVisible(false);
        setPersistent();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 320)
                .add(EntityAttributes.GENERIC_ARMOR, 4)
                .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 2)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.4)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ACTION, 0);
        builder.add(ARG, (byte) 0);
        builder.add(PHASE2, false);
        builder.add(FIGHTING, false);
        builder.add(AIM, new Vector3f(0, 1, 6));
    }

    @Override
    protected void initGoals() {
        // she fights with her own logic (mobTick); the goals only make her wander when nothing happens
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.75) {
            @Override
            public boolean canStart() {
                return calm() && super.canStart();
            }

            @Override
            public boolean shouldContinue() {
                return calm() && super.shouldContinue();
            }
        });
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 16f) {
            @Override
            public boolean canStart() {
                return calm() && super.canStart();
            }
        });
        goalSelector.add(8, new LookAroundGoal(this) {
            @Override
            public boolean canStart() {
                return calm() && super.canStart();
            }
        });
    }

    /** Nothing to fight, no action: she wanders. */
    private boolean calm() {
        return !duel && getAction() == ACT_NONE && getTarget() == null;
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason,
                                 @Nullable EntityData data) {
        EntityData d = super.initialize(world, difficulty, reason, data);
        setPersistent();
        // the newest takes the place (a spawn egg, a command): the other one vanishes
        MinecraftServer server = world.toServerWorld().getServer();
        UniqueState.get(server, ID).claim(getUuid(), UniqueState.now(server));
        return d;
    }

    // ---- State

    public byte getAction() {
        return (byte) (dataTracker.get(ACTION) & 0xFF);
    }

    public byte getArg() {
        return dataTracker.get(ARG);
    }

    public boolean isPhase2() {
        return dataTracker.get(PHASE2);
    }

    public boolean isFighting() {
        return dataTracker.get(FIGHTING);
    }

    /** What her palms aim at, from her feet (the world's axes). */
    public Vec3d getAim() {
        Vector3f a = dataTracker.get(AIM);
        return new Vec3d(a.x, a.y, a.z);
    }

    /** The current leap fires lances down on her target. */
    public boolean isLeapFiring() {
        return getArg() == LEAP_FIRE;
    }

    private void setAction(byte a, int arg) {
        actionSeq = (actionSeq + 1) & 0xFFFFFF;
        dataTracker.set(ARG, (byte) arg);
        dataTracker.set(ACTION, actionSeq << 8 | (a & 0xFF));
        actionTicks = 0;
        hitOnce.clear();
        if (a != ACT_NONE) {
            getMoveControl().strafeTo(0, 0);   // she stands still for it (else she would slide aside)
        }
    }

    /**
     * What she has just begun is told at once (Gestures): her palms are where her nitrogen is heard. Her leaps wait: the screens
     * show her a little behind where she is.
     */
    private void tellAction() {
        if (actionSeq != toldSeq) {
            toldSeq = actionSeq;
            byte a = getAction();
            if (a != ACT_NONE && a != ACT_LEAP) {
                Gestures.tell(this, ACTION, ARG, AIM, PHASE2, FIGHTING);
            }
        }
    }

    private float cdScale() {
        return isPhase2() ? 0.75f : 1f;
    }

    private Vec3d forward() {
        return Vec3d.fromPolar(0, getYaw());
    }

    /** A point of her space (ArmPoses: to her left, up, in front) in the world. */
    private Vec3d at(Vec3d p) {
        return getPos().add(ArmPoses.toWorld(p, getBodyYaw()));
    }

    /** The palm of her right hand, her arm stretched in front of her. */
    private Vec3d rightPalm() {
        return at(new Vec3d(-0.22, 1.06, 0.55));
    }

    /** Turns toward a point (her body, her head), at most maxDeg degrees. */
    private void faceTowards(Vec3d p, float maxDeg) {
        double dx = p.x - getX(), dz = p.z - getZ();
        if (dx * dx + dz * dz > 1e-4) {
            float want = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90;
            float yaw = getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(want - getYaw()), -maxDeg, maxDeg);
            setYaw(yaw);
            setBodyYaw(yaw);
            setHeadYaw(yaw);
        }
        getLookControl().lookAt(p.x, p.y, p.z, 40, 40);
    }

    private void faceTowards(Entity t, float maxDeg) {
        faceTowards(t.getEyePos(), maxDeg);
    }

    /** Busy, her body turns with her (on the clients too: her arms are drawn from it), not after her head. */
    @Override
    protected float turnHead(float bodyRotation, float headRotation) {
        if (isFighting() || getAction() != ACT_NONE) {
            setBodyYaw(getYaw());
            return headRotation;
        }
        return super.turnHead(bodyRotation, headRotation);
    }

    private void aimAt(Vec3d p) {
        Vec3d r = p.subtract(getPos());
        dataTracker.set(AIM, new Vector3f((float) r.x, (float) r.y, (float) r.z));
    }

    // ---- Life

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
            clientActionId = id;
            clientAction = getAction();
            clientActionTicks = 0;
        } else {
            ++clientActionTicks;
        }
        // the wind in her coat: her speed, her fall
        double dx = getX() - prevX, dy = getY() - prevY, dz = getZ() - prevZ;
        float speed = (float) MathHelper.clamp(Math.sqrt(dx * dx + dz * dz) * 2.6, 0, 1);
        float lift = (float) MathHelper.clamp(-dy * 1.8, -0.4, 1);
        prevCoatSpeed = coatSpeed;
        prevCoatLift = coatLift;
        coatSpeed += (speed - coatSpeed) * 0.18f;
        coatLift += (lift - coatLift) * 0.2f;
        arms.tick(this);
        World w = getWorld();
        if (clientAction == ACT_GREAT && clientActionTicks > 4 && clientActionTicks < GREAT_GO) {   // the air rushes to it
            Vec3d c = at(ArmPoses.GREAT);
            for (int i = 0; i < 3; ++i) {
                Vec3d off = new Vec3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize()
                        .multiply(1.6 + random.nextDouble());
                Vec3d p = c.add(off), v = off.multiply(-0.11);
                w.addParticle(GunhaParticles.spark(random.nextInt(3) == 0 ? PALE : WHITE, 0.10f), p.x, p.y, p.z, v.x, v.y, v.z);
            }
        }
        if (clientAction == ACT_STUN || clientAction == ACT_BEATEN && clientActionTicks < BEATEN_GO) {   // her arms crackle
            if (random.nextInt(3) == 0) {
                int arm = random.nextInt(ArmPoses.COUNT);
                Vec3d p = at(arms.wrist(arm));
                w.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y + 0.05, p.z, random.nextGaussian() * 0.06, 0.08,
                        random.nextGaussian() * 0.06);
            }
        }
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld w)) {
            return;
        }
        if ((age % 20 == 0 || age == 1) && !holdPlace(w)) {
            return;
        }
        int doing = actionSeq;
        tickCooldowns();
        bossBar.setPercent(getAction() == ACT_BEATEN ? 0 : getHealth() / getMaxHealth());
        bossBar.setVisible(duel);
        if (knockedOut) {
            knockedOut = false;
            onKnockedOut(w);
        }
        tickRainFall(w);
        if (duel) {
            tickDuel(w);
        } else {
            tickRoam(w);
        }
        // what she has just begun counts from the next tick on, but for a step aside: it answers a blow that is coming
        if (actionSeq == doing || getAction() == ACT_STEP) {
            ++actionTicks;
            tickAction(w);
        }
        LivingEntity t = getTarget();
        dataTracker.set(FIGHTING, duel || t != null);
        if (t != null && !isAimLocked()) {
            aimAt(middle(t));
        }
        tellAction();
    }

    /** Some blows are aimed a little before they land: it can be dodged. */
    private boolean isAimLocked() {
        return switch (getAction()) {
            case ACT_GREAT -> actionTicks >= GREAT_LOCK && actionTicks < GREAT_GO + 12;
            case ACT_WHIP -> true;   // tickWhip aims
            case ACT_PHASE, ACT_STUN, ACT_BEATEN -> true;
            default -> false;
        };
    }

    private static Vec3d middle(Entity e) {
        return e.getPos().add(0, e.getHeight() * 0.55, 0);
    }

    /** Only one of her: she renews her place, or vanishes if another one holds it. */
    private boolean holdPlace(ServerWorld w) {
        MinecraftServer server = w.getServer();
        UniqueState st = UniqueState.get(server, ID);
        long now = UniqueState.now(server);
        if (st.isMine(getUuid()) || st.isFree(now)) {
            st.claim(getUuid(), now);
            return true;
        }
        GunhaParticles.explosion(w, getPos().add(0, 0.8, 0), 0.7f, 4, 0.4, WHITE);
        discard();
        return false;
    }

    private void tickCooldowns() {
        if (globalCd > 0) --globalCd;
        if (volleyCd > 0) --volleyCd;
        if (burstCd > 0) --burstCd;
        if (leapCd > 0) --leapCd;
        if (stepCd > 0) --stepCd;
        if (barrageCd > 0) --barrageCd;
        if (rainCd > 0) --rainCd;
        if (spinCd > 0) --spinCd;
        if (shellCd > 0) --shellCd;
        if (greatCd > 0) --greatCd;
        if (shockCd > 0) --shockCd;
    }

    // ---- Roaming: great leaps, the hostile mobs on her way; a player in sight: the duel

    private void tickRoam(ServerWorld w) {
        if (getAction() == ACT_NONE) {
            PlayerEntity p = findChallenger(w);
            if (p != null) {
                startDuel(w, p);
                return;
            }
        }
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || !isPrey(t) || squaredDistanceTo(t) > 30 * 30)) {
            setTarget(null);
            t = null;
        }
        if (t == null && age % 10 == 5) {
            t = findPrey(w);
            setTarget(t);
        }
        if (age % 10 == 0 && isAlive() && getHealth() < getMaxHealth()) {
            heal(4);
        }
        if (getAction() != ACT_NONE) {
            return;
        }
        if (t != null) {
            fightMob(t);
        } else if (--roamWait <= 0 && isOnGround()) {
            roamWait = 50 + random.nextInt(90);
            roamLeap(w);
        }
    }

    @Nullable
    private PlayerEntity findChallenger(ServerWorld w) {
        if (w.getDifficulty() == Difficulty.PEACEFUL) {
            return null;
        }
        PlayerEntity best = null;
        double bd = 28 * 28;
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (!challengeable(p)) {
                continue;
            }
            double d = squaredDistanceTo(p);
            if (d < bd && getVisibilityCache().canSee(p)) {
                best = p;
                bd = d;
            }
        }
        return best;
    }

    private static boolean challengeable(PlayerEntity p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    /** What she gets rid of on her way: the hostile mobs, and who attacks her; not what belongs to the players. */
    private boolean isPrey(LivingEntity e) {
        if (e == this || e instanceof EntityKuroyoru || e instanceof PlayerEntity || !e.isAlive()) {
            return false;
        }
        if (MentalOutHelper.controller(e) != null || e instanceof TameableEntity te && te.isTamed()) {
            return false;
        }
        return e instanceof Monster || e == getAttacker();
    }

    @Nullable
    private LivingEntity findPrey(ServerWorld w) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (MobEntity m : w.getEntitiesByClass(MobEntity.class, getBoundingBox().expand(14, 8, 14), this::isPrey)) {
            double d = squaredDistanceTo(m);
            if (d < bd && getVisibilityCache().canSee(m)) {
                best = m;
                bd = d;
            }
        }
        return best;
    }

    /** Against the mobs: they don't deserve more than her lances. */
    private void fightMob(LivingEntity t) {
        double d = distanceTo(t);
        boolean sees = getVisibilityCache().canSee(t);
        faceTowards(t, 40);
        keepDistance(t, d, sees, 5, 12, 1.1);
        if (globalCd > 0) {
            return;
        }
        if (d < 4) {
            if (random.nextBoolean()) {
                startSweep();
            } else {
                startBurst();
            }
        } else if (sees && d < 20) {
            if (volleyCd <= 0 && random.nextInt(3) == 0) {
                startVolley();
            } else {
                startShot(1 + random.nextInt(2));
            }
        }
    }

    /** Closer, or around it, or away from it, always facing it. */
    private void keepDistance(LivingEntity t, double d, boolean sees, double near, double far, double speed) {
        if (d > far || !sees) {
            if (--repath <= 0) {
                repath = 8;
                getNavigation().startMovingTo(t, speed);
            }
            return;
        }
        getNavigation().stop();
        if (--strafeTicks <= 0) {
            strafeTicks = 25 + random.nextInt(45);
            strafeDir = -strafeDir;
        }
        getMoveControl().strafeTo(d < near ? -0.6f : d > far * 0.8 ? 0.35f : 0, strafeDir * 0.5f);
    }

    /** Where she goes: rather toward the nearest player (around him, not on him), else anywhere. */
    private void roamLeap(ServerWorld w) {
        PlayerEntity p = w.getClosestPlayer(getX(), getY(), getZ(), 96, e -> e instanceof PlayerEntity pl && challengeable(pl));
        for (int i = 0; i < 10; ++i) {
            double a = random.nextDouble() * Math.PI * 2, r;
            Vec3d to;
            if (p != null && random.nextInt(3) != 0) {
                r = 10 + random.nextDouble() * 10;
                to = p.getPos().add(Math.cos(a) * r, 0, Math.sin(a) * r);
                Vec3d v = to.subtract(getPos());
                double far = 20 + random.nextDouble() * 8;
                if (v.horizontalLength() > far) {
                    to = getPos().add(v.multiply(far / v.horizontalLength()));
                }
            } else {
                r = 16 + random.nextDouble() * 12;
                to = getPos().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            }
            BlockPos g = RareAppearances.findGround(w, BlockPos.ofFloored(to), 12);
            if (g != null && leapTo(Vec3d.ofBottomCenter(g), LEAP_ROAM)) {
                return;
            }
        }
    }

    // ---- The duel

    private void startDuel(ServerWorld w, PlayerEntity p) {
        cancelAction();
        duel = true;
        duelId = p.getUuid();
        lastPlayerHit = null;
        setTarget(p);
        lostTicks = 0;
        setAction(ACT_TAUNT, 0);
    }

    private void tickDuel(ServerWorld w) {
        if (getAction() == ACT_BEATEN) {
            return;
        }
        PlayerEntity main = duelId == null ? null : w.getPlayerByUuid(duelId);
        if (w.getDifficulty() == Difficulty.PEACEFUL) {
            backToRoam(w);
            return;
        }
        if (main != null && !main.isAlive()) {   // her toy is broken: the next one, if there is one
            say(w, "win");
            PlayerEntity next = pickChallenger(w, null);
            if (next == null) {
                backToRoam(w);
                return;
            }
            duelId = next.getUuid();
            setTarget(next);
            main = next;
        }
        LivingEntity t = getTarget();
        boolean ok = t != null && t.isAlive() && (!(t instanceof PlayerEntity tp) || challengeable(tp)) &&
                squaredDistanceTo(t) < 56 * 56;
        if (!ok) {
            PlayerEntity next = pickChallenger(w, main);
            setTarget(next);
            if (next == null) {
                if (++lostTicks > 100) {
                    say(w, "escape");
                    backToRoam(w);
                }
                return;
            }
            t = next;
        }
        lostTicks = 0;
        byte a = getAction();
        if (!isPhase2() && a != ACT_PHASE && getHealth() <= getMaxHealth() * 0.5f) {
            startPhase();
        } else if (a == ACT_NONE) {
            duelMove(w, t);
        }
    }

    /** Who is next: whoever hit her last, her opponent, another player in sight. */
    @Nullable
    private PlayerEntity pickChallenger(ServerWorld w, @Nullable PlayerEntity main) {
        PlayerEntity last = lastPlayerHit == null ? null : w.getPlayerByUuid(lastPlayerHit);
        if (last != null && challengeable(last) && squaredDistanceTo(last) < 48 * 48) {
            return last;
        }
        if (main != null && challengeable(main) && squaredDistanceTo(main) < 56 * 56) {
            return main;
        }
        return findChallenger(w);
    }

    /** The end of the duel: she puts her coat back on, and goes. */
    private void backToRoam(ServerWorld w) {
        cancelAction();
        duel = false;
        duelId = null;
        setTarget(null);
        rain.clear();
        resetPhase(w);
        setHealth(getMaxHealth());
        roamWait = 30;
    }

    private void resetPhase(@Nullable ServerWorld w) {
        if (isPhase2() && w != null) {
            GunhaParticles.explosion(w, getPos().add(0, 0.8, 0), 0.9f, 8, 0.7, WHITE);
            playSound(SoundEvents.ITEM_ARMOR_EQUIP_ELYTRA.value(), 1.2f, 0.9f);
        }
        dataTracker.set(PHASE2, false);
        bossBar.setColor(BossBar.Color.BLUE);
    }

    private void duelMove(ServerWorld w, LivingEntity t) {
        double d = distanceTo(t);
        boolean sees = getVisibilityCache().canSee(t), p2 = isPhase2();
        faceTowards(t, 45);
        keepDistance(t, d, sees, p2 ? 3.5 : 6, p2 ? 10 : 14, p2 ? 1.35 : 1.2);
        if (!p2 && stepCd <= 0 && age % 2 == 0 && dodge(w, t, d)) {
            return;
        }
        if (globalCd > 0) {
            return;
        }
        // out of reach for long (on a pillar, behind a wall, far): a leap to its level
        if ((!sees || d > 26 || Math.abs(t.getY() - getY()) > 6) && leapCd <= 0 && leapNear(w, t, 4, 9, LEAP_FIRE)) {
            lastMove = M_LEAP;
            return;
        }
        startMove(w, pickMove(w, t, d, sees), t, d);
    }

    /** A projectile coming, or a fist raised in front of her: a jet of nitrogen pushes her aside. */
    private boolean dodge(ServerWorld w, LivingEntity t, double d) {
        boolean threat = d < 3 && random.nextInt(12) == 0;
        if (!threat) {
            for (ProjectileEntity p : w.getEntitiesByClass(ProjectileEntity.class, getBoundingBox().expand(6, 3, 6),
                    p -> p.getOwner() != this && p.getVelocity().lengthSquared() > 0.1)) {
                Vec3d to = middle(this).subtract(p.getPos());
                if (to.normalize().dotProduct(p.getVelocity().normalize()) > 0.9 && random.nextInt(3) != 0) {
                    threat = true;
                    break;
                }
            }
        }
        if (!threat) {
            return false;
        }
        stepCd = 35 + random.nextInt(25);
        setAction(ACT_STEP, random.nextBoolean() ? 1 : -1);
        return true;
    }

    /** A move chosen by the distance, the cooldowns, rarely the same twice in a row. */
    private int pickMove(ServerWorld w, LivingEntity t, double d, boolean sees) {
        float[] wt = new float[M_COUNT];
        if (!isPhase2()) {
            if (sees && d > 3) {
                wt[M_SHOT] = 3;
                if (volleyCd <= 0) wt[M_VOLLEY] = 2;
            }
            if (d < 4.4) wt[M_SWEEP] = 3;
            if (d < 3.8 && burstCd <= 0) wt[M_BURST] = 3;
            if (leapCd <= 0) wt[M_LEAP] = d < 4.5 ? 2 : d > 15 ? 2.5f : 0.9f;
        } else {
            if (sees && d > 3) {
                wt[M_SHOT] = 0.8f;
                if (barrageCd <= 0) wt[M_BARRAGE] = 3;
                if (greatCd <= 0 && d > 5) wt[M_GREAT] = 2.2f;
            }
            if (rainCd <= 0 && d > 3 && isSkyOpen(w, t)) wt[M_RAIN] = 2.2f;
            if (d < 6.2) wt[M_WHIP] = 3;
            if (d < 4.5 && spinCd <= 0) wt[M_SPIN] = 2.6f;
            if (shellCd <= 0) wt[M_SHELL] = getHealth() < getMaxHealth() * 0.25f ? 2 : 0.7f;
            if (leapCd <= 0) wt[M_LEAP] = d > 14 ? 2 : 0.6f;
        }
        if (lastMove >= 0) {
            wt[lastMove] *= 0.25f;
        }
        float sum = 0;
        for (float x : wt) sum += x;
        if (sum <= 0) {
            return -1;   // she walks closer
        }
        float r = random.nextFloat() * sum;
        int chosen = -1;
        for (int i = 0; i < M_COUNT; ++i) {
            if (wt[i] > 0) {
                chosen = i;
                r -= wt[i];
                if (r <= 0) {
                    break;
                }
            }
        }
        return chosen;
    }

    private void startMove(ServerWorld w, int m, LivingEntity t, double d) {
        if (m < 0) {
            return;
        }
        lastMove = m;
        switch (m) {
            case M_SHOT -> startShot(isPhase2() ? 3 : 1 + random.nextInt(3));
            case M_VOLLEY -> startVolley();
            case M_SWEEP -> startSweep();
            case M_BURST -> startBurst();
            case M_LEAP -> {
                if (!leapNear(w, t, d < 4.5 ? 9 : 5, 13, LEAP_FIRE)) {
                    startShot(2);
                }
            }
            case M_BARRAGE -> startBarrage(12);
            case M_RAIN -> startRain();
            case M_WHIP -> startWhip();
            case M_SPIN -> startSpin();
            case M_SHELL -> startShell();
            case M_GREAT -> startGreat();
            default -> {
            }
        }
    }

    // ---- What her blows hurt

    /** Whether her lances, her blows can hurt it: in a duel the players and what fights for them, the hostile mobs. */
    public boolean canHurt(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof EntityKuroyoru || e instanceof ArmorStandEntity) {
            return false;
        }
        if (e instanceof PlayerEntity p) {
            return duel && challengeable(p);
        }
        if (!duel) {
            return isPrey(e);
        }
        return !(e instanceof PassiveEntity) || e instanceof TameableEntity te && te.isTamed();
    }

    private boolean strike(LivingEntity e, float base) {
        return e.damage(getDamageSources().mobAttack(this), base);
    }

    /** Hurts what stands around her: within reach, in a cone in front of her (cosine of its half angle; -1: all around). */
    private List<LivingEntity> strikeArea(double reach, double cos, double maxDy, float base) {
        Vec3d f = forward();
        List<LivingEntity> hits = new ArrayList<>();
        for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(reach, maxDy, reach),
                this::canHurt)) {
            if (hitOnce.contains(e.getUuid())) {
                continue;
            }
            Vec3d to = e.getPos().subtract(getPos());
            double h = to.horizontalLength();
            if (h - e.getWidth() / 2 > reach || h > 0.5 && (to.x * f.x + to.z * f.z) / h < cos || Math.abs(to.y) > maxDy) {
                continue;
            }
            hitOnce.add(e.getUuid());
            if (strike(e, base)) {
                hits.add(e);
            }
        }
        return hits;
    }

    private static void push(LivingEntity e, double vx, double vy, double vz) {
        if (VecReflection.reflects(e)) {
            return;
        }
        double k = 1 - 0.7 * MathHelper.clamp(e.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE), 0, 1);
        e.setVelocity(e.getVelocity().multiply(0.3).add(vx * k, vy * k, vz * k));
        e.velocityModified = true;
    }

    private void sound(ServerWorld w, SoundEvent s, float volume, float pitch) {
        w.playSound(null, getX(), getY(), getZ(), s, SoundCategory.HOSTILE, volume, pitch);
    }

    private void say(ServerWorld w, String key) {
        Text line = Text.translatable("ac.kuroyoru.says", Text.translatable("ac.kuroyoru." + key))
                .formatted(Formatting.LIGHT_PURPLE);
        for (ServerPlayerEntity p : w.getPlayers(q -> q.squaredDistanceTo(this) < 64 * 64)) {
            p.sendMessage(line, false);
        }
    }

    /** Fires a lance from a point toward another one. */
    private EntityBomberLance fire(ServerWorld w, Vec3d from, Vec3d to, float size, float damage, double speed, double spread) {
        Vec3d dir = to.subtract(from);
        dir = dir.lengthSquared() < 1e-4 ? forward() : dir.normalize();
        if (spread > 0) {
            dir = dir.add(random.nextGaussian() * spread, random.nextGaussian() * spread * 0.6, random.nextGaussian() * spread)
                    .normalize();
        }
        EntityBomberLance l = new EntityBomberLance(w, this, size, damage);
        l.launch(from, dir, speed);
        w.spawnEntity(l);
        w.spawnParticles(GunhaParticles.smoke(WHITE, 0.2f + size), from.x, from.y, from.z, 1, 0.03, 0.03, 0.03, 0.01);
        w.playSound(null, from.x, from.y, from.z, SoundEvents.ENTITY_BREEZE_SHOOT, SoundCategory.HOSTILE, 0.7f,
                1.45f + random.nextFloat() * 0.25f);
        return l;
    }

    /** Where it will be when a lance gets there (a part of the way only: it can be dodged). */
    private static Vec3d lead(LivingEntity t, Vec3d from, double speed, double part) {
        Vec3d p = middle(t), v = t.getMovement();
        double time = p.distanceTo(from) / speed * part;
        return p.add(v.x * time, 0, v.z * time);
    }

    // ---- Actions

    private void tickAction(ServerWorld w) {
        LivingEntity t = getTarget();
        switch (getAction()) {
            case ACT_SHOT -> tickShot(w, t);
            case ACT_VOLLEY -> tickVolley(w, t);
            case ACT_SWEEP -> tickSweep(w, t);
            case ACT_BURST -> tickBurst(w, t);
            case ACT_LEAP -> tickLeap(w, t);
            case ACT_TAUNT -> tickTaunt(w, t);
            case ACT_STEP -> tickStep(w, t);
            case ACT_PHASE -> tickPhase(w, t);
            case ACT_BARRAGE -> tickBarrage(w, t);
            case ACT_RAIN -> tickRain(w, t);
            case ACT_WHIP -> tickWhip(w, t);
            case ACT_SPIN -> tickSpin(w, t);
            case ACT_SHELL -> tickShell(w, t);
            case ACT_GREAT -> tickGreat(w, t);
            case ACT_STUN -> tickStun();
            case ACT_BEATEN -> tickBeaten(w);
            default -> {
            }
        }
    }

    private void endMove(int pause) {
        setAction(ACT_NONE, 0);
        setNoGravity(false);
        globalCd = Math.round(pause * cdScale());
    }

    private void cancelAction() {
        setAction(ACT_NONE, 0);
        setNoGravity(false);
        getNavigation().stop();
    }

    /** She stands still for a move. */
    private void begin(byte action, int arg) {
        getNavigation().stop();
        setAction(action, arg);
    }

    // "Well, well. A toy that walks up on its own."

    private void tickTaunt(ServerWorld w, @Nullable LivingEntity t) {
        getNavigation().stop();
        if (t != null) {
            faceTowards(t, 25);
        }
        if (actionTicks == 5) {
            say(w, "taunt");
        }
        if (actionTicks >= TAUNT_LEN) {
            endMove(4);
        }
    }

    // One to three lances out of her right palm (in phase 2: out of three of her arms)

    private void startShot(int n) {
        begin(ACT_SHOT, n);
    }

    private void tickShot(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null) {
            faceTowards(t, 25);
        }
        int i = actionTicks - SHOT_FIRST, n = getArg();
        if (t != null && i >= 0 && i % SHOT_EVERY == 0 && i / SHOT_EVERY < n) {
            Vec3d from = isPhase2() ? palm(ArmPoses.firing(i / SHOT_EVERY), Kind.FAN) : rightPalm();
            fire(w, from, lead(t, from, 1.7, 0.6), 0.10f, 7, 1.7, 0);
        }
        if (actionTicks >= SHOT_FIRST + SHOT_EVERY * (n - 1) + 8) {
            endMove(8 + random.nextInt(10));
        }
    }

    /** The palm of an arm in a pose, in the world. */
    private Vec3d palm(int arm, Kind kind) {
        Vec3d aim = ArmPoses.toHer(getAim().subtract(0, 1.1, 0), getBodyYaw()).normalize();
        ArmPoses.Pose p = ArmPoses.pose(kind, arm, age, aim, 0, 0);
        return at(p.wrist().add(p.fingers().multiply(0.05)).add(p.palm().multiply(0.05)));
    }

    // Three lances at once, a fan

    private void startVolley() {
        volleyCd = 60;
        begin(ACT_VOLLEY, 0);
    }

    private void tickVolley(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < VOLLEY_HIT) {
            faceTowards(t, 25);
        }
        if (actionTicks == VOLLEY_HIT && t != null) {
            Vec3d from = rightPalm(), to = lead(t, from, 1.7, 0.4).subtract(from);
            for (int i = -1; i <= 1; ++i) {
                fire(w, from, from.add(to.rotateY((float) Math.toRadians(i * 11))), 0.10f, 6, 1.7, 0);
            }
        }
        if (actionTicks >= VOLLEY_LEN) {
            endMove(14 + random.nextInt(8));
        }
    }

    // A lance that she keeps in her hand: a blade

    private void startSweep() {
        begin(ACT_SWEEP, 0);
        playSound(SoundEvents.ENTITY_BREEZE_INHALE, 0.8f, 1.6f);
    }

    private void tickSweep(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < SWEEP_HIT) {
            faceTowards(t, 30);
            if (actionTicks == SWEEP_HIT - 2 && distanceTo(t) > 2.6) {   // a step forward
                Vec3d f = forward();
                setVelocity(f.x * 0.55, getVelocity().y, f.z * 0.55);
                velocityDirty = true;
            }
        }
        if (actionTicks == SWEEP_HIT) {
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 1.3f);
            playSound(SoundEvents.ENTITY_BREEZE_SLIDE, 1.0f, 1.5f);
        }
        if (actionTicks >= SWEEP_HIT && actionTicks <= SWEEP_HIT + 3) {
            Vec3d f = forward(), left = new Vec3d(f.z, 0, -f.x);
            for (LivingEntity e : strikeArea(4.3, -0.1, 2.4, 9)) {
                push(e, left.x * 0.7 + f.x * 0.35, 0.28, left.z * 0.7 + f.z * 0.35);
            }
        }
        if (actionTicks >= SWEEP_LEN) {
            endMove(8 + random.nextInt(8));
        }
    }

    // Her palm on it: all the nitrogen at once

    private void startBurst() {
        burstCd = 50;
        begin(ACT_BURST, 0);
        playSound(SoundEvents.ENTITY_BREEZE_INHALE, 1.0f, 1.2f);
    }

    private void tickBurst(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < BURST_HIT) {
            faceTowards(t, 40);
        }
        if (actionTicks == BURST_HIT) {
            Vec3d f = forward(), p = rightPalm();
            for (LivingEntity e : strikeArea(3.8, 0.25, 2.4, 8)) {
                push(e, f.x * 1.9, 0.5, f.z * 1.9);
            }
            GunhaParticles.explosion(w, p.add(f.multiply(0.6)), 0.5f, 3, 0.2, WHITE);
            GunhaParticles.stream(w, p, f, 5, WHITE, 10);
            w.spawnParticles(ParticleTypes.GUST, p.x + f.x, p.y, p.z + f.z, 1, 0, 0, 0, 0);
            sound(w, SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), 1.4f, 0.8f);
            setVelocity(-f.x * 0.45, 0.12, -f.z * 0.45);   // it pushes her too
            velocityDirty = true;
        }
        if (actionTicks >= BURST_LEN) {
            endMove(10);
        }
    }

    // Great leaps, pushed by the nitrogen

    /** A leap to a place around it (between min and max blocks). */
    private boolean leapNear(ServerWorld w, LivingEntity t, double min, double max, byte arg) {
        double base = Math.atan2(getZ() - t.getZ(), getX() - t.getX());
        for (int i = 0; i < 12; ++i) {
            double a = base + (random.nextDouble() - 0.5) * (1.6 + i * 0.4), r = min + random.nextDouble() * (max - min);
            BlockPos g = RareAppearances.findGround(w, BlockPos.ofFloored(t.getX() + Math.cos(a) * r, t.getY(),
                    t.getZ() + Math.sin(a) * r), 5);
            if (g != null && leapTo(Vec3d.ofBottomCenter(g), arg)) {
                leapCd = Math.round(100 * cdScale());
                return true;
            }
        }
        return false;
    }

    private boolean leapTo(Vec3d to, byte arg) {
        double d = to.subtract(getPos()).horizontalLength();
        if (d < 3 || d > 32) {
            return false;
        }
        leapFrom = getPos();
        leapTo = to;
        leapTop = (arg == LEAP_ROAM ? 3 : 1.6) + d * (arg == LEAP_ROAM ? 0.22 : 0.14) + Math.max(0, (to.y - getY()) * 0.5);
        leapTime = MathHelper.clamp((int) Math.round(d * 0.9), arg == LEAP_FIRE ? 14 : 9, 27);
        for (int i = 1; i < 8; ++i) {   // nothing in her way
            if (!getWorld().isSpaceEmpty(this, getDimensions(getPose()).getBoxAt(arc(i / 8.0)).contract(0.05))) {
                return false;
            }
        }
        getNavigation().stop();
        leapBlocked = 0;
        setAction(ACT_LEAP, arg);
        return true;
    }

    /** Where she is in her leap (u: 0 to 1). */
    private Vec3d arc(double u) {
        return leapFrom.lerp(leapTo, u).add(0, 4 * leapTop * u * (1 - u), 0);
    }

    private void tickLeap(ServerWorld w, @Nullable LivingEntity t) {
        if (getArg() == LEAP_ROAM || t == null) {
            faceTowards(leapTo.add(0, 1, 0), 40);
        } else {
            faceTowards(t, 40);
        }
        if (actionTicks < LEAP_GO) {
            return;
        }
        if (actionTicks == LEAP_GO) {
            setNoGravity(true);
            Vec3d p = getPos();
            GunhaParticles.explosion(w, p.add(0, 0.25, 0), 0.6f, 4, 0.5, WHITE);
            GunhaParticles.send(w, ParticleTypes.GUST, p.x, p.y + 0.3, p.z, 1, 0, 0, 0, 0);
            sound(w, SoundEvents.ENTITY_BREEZE_JUMP, 1.8f, 1.1f);
        }
        int k = actionTicks - LEAP_GO;
        double u = Math.min(1, (k + 1) / (double) leapTime);
        Vec3d v = arc(u).subtract(getPos());
        if (v.lengthSquared() > 2.4 * 2.4) {
            v = v.normalize().multiply(2.4);
        }
        setVelocity(v);
        velocityDirty = true;
        fallDistance = 0;
        if (getArg() == LEAP_FIRE && t != null && (k == leapTime / 2 - 2 || k == leapTime / 2 + 1 || k == leapTime / 2 + 4)) {
            Vec3d from = isPhase2() ? palm(ArmPoses.firingInLeap(k / 3), Kind.FAN) : rightPalm();
            fire(w, from, lead(t, from, 1.8, 0.5), 0.10f, 7, 1.8, 0.01);
        }
        // the nitrogen behind her, seen from afar while she roams
        Vec3d back = v.lengthSquared() < 1e-4 ? Vec3d.ZERO : v.normalize().multiply(-0.12);
        for (int i = 0; i < 2; ++i) {
            double x = getX() - v.x * i * 0.5 + random.nextGaussian() * 0.12, y = getY() + 0.5 - v.y * i * 0.5,
                    z = getZ() - v.z * i * 0.5 + random.nextGaussian() * 0.12;
            GunhaParticles.send(w, GunhaParticles.smoke(random.nextInt(3) == 0 ? PALE : WHITE, 0.4f + random.nextFloat() * 0.3f),
                    x, y, z, 0, back.x, back.y - 0.02, back.z, 1);
        }
        if (k > 2 && (horizontalCollision || verticalCollision)) {
            ++leapBlocked;
        }
        if (k >= leapTime || leapBlocked > 2 || k > leapTime / 2 && isOnGround()) {
            setVelocity(v.x * 0.15, Math.min(v.y, 0) * 0.3, v.z * 0.15);
            GunhaParticles.explosion(w, getPos().add(0, 0.15, 0), 0.45f, 3, 0.5, WHITE);
            playSound(SoundEvents.ENTITY_BREEZE_LAND, 1.2f, 1.1f);
            endMove(getArg() == LEAP_ROAM ? 0 : 6);
        }
    }

    // A jet of nitrogen on one side: she is already somewhere else

    private void tickStep(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null) {
            faceTowards(t, 40);
        }
        if (actionTicks == 1) {
            getNavigation().stop();
            Vec3d f = forward(), side = new Vec3d(f.z, 0, -f.x).multiply(getArg());
            setVelocity(side.x * 0.95 - f.x * 0.2, 0.16, side.z * 0.95 - f.z * 0.2);
            velocityDirty = true;
            GunhaParticles.stream(w, getPos().add(0, 0.8, 0), side.multiply(-1), 2.5, WHITE, 6);
            playSound(SoundEvents.ENTITY_BREEZE_SLIDE, 1.1f, 1.5f);
        }
        if (actionTicks >= STEP_LEN) {
            endMove(2);
        }
    }

    // Phase 2: the dolphin bursts, her coat flies away, her sixteen arms spread

    private void startPhase() {
        cancelAction();
        setAction(ACT_PHASE, 0);
    }

    private void tickPhase(ServerWorld w, @Nullable LivingEntity t) {
        getNavigation().stop();
        if (t != null && actionTicks < PHASE_OPEN) {
            faceTowards(t, 30);
        }
        if (actionTicks == 1) {   // a leap back
            Vec3d f = forward();
            setVelocity(-f.x * 0.85, 0.42, -f.z * 0.85);
            velocityDirty = true;
            playSound(SoundEvents.ENTITY_BREEZE_JUMP, 1.2f, 1.2f);
        }
        if (actionTicks == 4) {
            say(w, "phase2");
        }
        if (actionTicks == PHASE_OPEN) {
            dataTracker.set(PHASE2, true);
            Gestures.tell(this, PHASE2);
            bossBar.setColor(BossBar.Color.PURPLE);
            setHealth(Math.max(getHealth(), getMaxHealth() * 0.5f));   // one enormous blow doesn't end both phases
            Vec3d p = at(new Vec3d(0.3, 0.8, 0.2));
            w.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.BLUE_WOOL)), p.x, p.y, p.z, 26,
                    0.15, 0.15, 0.15, 0.22);
            w.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.WHITE_WOOL)), p.x, p.y, p.z, 12,
                    0.15, 0.15, 0.15, 0.2);
            GunhaParticles.explosion(w, p, 0.7f, 4, 0.4, WHITE);
            sound(w, SoundEvents.ENTITY_PUFFER_FISH_BLOW_OUT, 2.0f, 0.7f);
            sound(w, SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), 2.0f, 0.7f);
            sound(w, SoundEvents.ITEM_ARMOR_EQUIP_ELYTRA.value(), 2.0f, 0.6f);
        }
        if (actionTicks > PHASE_OPEN && actionTicks < PHASE_OPEN + 30 && actionTicks % 2 == 0) {   // one after the other
            sound(w, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), 1.6f, 0.7f + (actionTicks - PHASE_OPEN) * 0.03f);
            sound(w, SoundEvents.ENTITY_IRON_GOLEM_STEP, 0.9f, 1.5f);
        }
        if (actionTicks == PHASE_OPEN + 4) {
            GunhaParticles.send(w, ParticleTypes.GUST_EMITTER_SMALL, getX(), getY() + 0.8, getZ(), 1, 0, 0, 0, 0);
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(5), this::canHurt)) {
                Vec3d d = e.getPos().subtract(getPos());
                double h = Math.max(0.5, d.horizontalLength());
                push(e, d.x / h * 1.2, 0.45, d.z / h * 1.2);
            }
        }
        if (actionTicks >= PHASE_LEN) {
            greatCd = 60;
            endMove(4);
        }
    }

    // One palm after the other

    private void startBarrage(int n) {
        barrageCd = 90;
        begin(ACT_BARRAGE, n);
        playSound(SoundEvents.ENTITY_BREEZE_INHALE, 1.2f, 0.9f);
    }

    private void tickBarrage(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null) {
            faceTowards(t, 14);
        }
        int i = actionTicks - BARRAGE_FIRST, n = getArg();
        if (t != null && i >= 0 && i % BARRAGE_EVERY == 0 && i / BARRAGE_EVERY < n) {
            Vec3d from = palm(ArmPoses.firing(i / BARRAGE_EVERY), Kind.FAN);
            fire(w, from, lead(t, from, 1.7, random.nextDouble() * 0.9), 0.10f, 5, 1.7, 0.035);
        }
        if (actionTicks >= BARRAGE_FIRST + BARRAGE_EVERY * n + 8) {
            endMove(14 + random.nextInt(8));
        }
    }

    // Lances into the sky, which fall back one after the other where marks show them

    private static boolean isSkyOpen(ServerWorld w, LivingEntity t) {
        Vec3d p = t.getEyePos();
        return w.raycast(new RaycastContext(p, p.add(0, 12, 0), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, t)).getType() == HitResult.Type.MISS;
    }

    private void startRain() {
        rainCd = 220;
        begin(ACT_RAIN, 0);
        playSound(SoundEvents.ENTITY_BREEZE_INHALE, 1.4f, 0.7f);
    }

    private void tickRain(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null) {
            faceTowards(t, 12);
        }
        if (actionTicks >= RAIN_FIRST && actionTicks <= RAIN_LAST && actionTicks % 2 == 0) {
            Vec3d from = palm(ArmPoses.firing(actionTicks / 2), Kind.SKY);
            fire(w, from, from.add(random.nextGaussian() * 0.06, 1, random.nextGaussian() * 0.06), 0.10f, 5, 1.8, 0).life(16);
        }
        if (actionTicks == RAIN_FIRST + 4 && t != null) {
            int n = 16;
            for (int i = 0; i < n; ++i) {
                Vec3d c = t.getPos().add(t.getMovement().multiply(i * 1.2, 0, i * 1.2));
                double a = random.nextDouble() * Math.PI * 2, r = i % 4 == 0 ? 0 : 1.2 + random.nextDouble() * 5.2;
                Vec3d p = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                BlockHitResult g = w.raycast(new RaycastContext(p.add(0, 2, 0), p.add(0, -8, 0), RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.ANY, this));
                if (g.getType() != HitResult.Type.MISS) {
                    rain.add(new Falling(g.getPos(), w.getTime() + 26 + i * 2));
                }
            }
        }
        if (actionTicks >= RAIN_LEN) {
            endMove(10);
        }
    }

    private void tickRainFall(ServerWorld w) {
        if (rain.isEmpty()) {
            return;
        }
        long now = w.getTime();
        for (Falling f : rain) {
            long left = f.time - now;
            Vec3d p = f.at;
            if (left > 0 && left <= 20 && left % 5 == 0) {   // its mark on the ground: a ring that closes
                double r = 0.4 + left * 0.06;
                for (int i = 0; i < 8; ++i) {
                    double a = Math.PI * 2 * i / 8 + left;
                    w.spawnParticles(GunhaParticles.spark(WHITE, 0.07f), p.x + Math.cos(a) * r, p.y + 0.06, p.z + Math.sin(a) * r,
                            0, 0, 0, 0, 0);
                }
            }
            if (left == 7) {
                Vec3d top = p.add(0, 13.5, 0);
                BlockHitResult roof = w.raycast(new RaycastContext(p.add(0, 1.2, 0), top, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, this));
                if (roof.getType() == HitResult.Type.MISS) {
                    EntityBomberLance l = new EntityBomberLance(w, this, 0.12f, 8).splash(1.7f, 5);
                    l.launch(top, new Vec3d(0, -1, 0), 1.9);
                    w.spawnEntity(l);
                }
            }
        }
        rain.removeIf(f -> f.time <= now);
    }

    // Her arms, whips: those on her right, those on her left, all of them

    private void startWhip() {
        begin(ACT_WHIP, 0);
        playSound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), 1.2f, 0.8f);
    }

    private void tickWhip(ServerWorld w, @Nullable LivingEntity t) {
        for (int i = 0; i < WHIP_HITS.length; ++i) {
            int left = WHIP_HITS[i] - actionTicks;
            if (left > 2 && left <= 8 && t != null) {   // aimed a little before it strikes
                faceTowards(t, 25);
                Vec3d to = (i == 2 ? t.getPos().add(0, 0.2, 0) : middle(t)).subtract(chest());
                if (to.length() > WHIP_REACH) {
                    to = to.normalize().multiply(WHIP_REACH);
                }
                aimAt(chest().add(to));
            }
            if (left == 1) {
                playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.8f);
                playSound(SoundEvents.ENTITY_BREEZE_SLIDE, 1.0f, 0.8f);
            }
            if (left == 0) {
                hitOnce.clear();
                whip(w, i == 2);
            }
        }
        if (actionTicks >= WHIP_LEN) {
            endMove(12 + random.nextInt(8));
        }
    }

    private Vec3d chest() {
        return getPos().add(0, 0.9, 0);
    }

    /** What is on the way of her arms, or around where they all crash. */
    private void whip(ServerWorld w, boolean slam) {
        Vec3d a = chest(), b = getPos().add(getAim()), f = forward();
        Box box = new Box(a, b).expand(slam ? 3 : 1.6);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box, this::canHurt)) {
            Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
            double d = slam ? e.getPos().distanceTo(b) : distToSegment(c, a, b);
            if (d > (slam ? 2.5 : 1.1) + e.getWidth() * 0.5) {
                continue;
            }
            e.timeUntilRegen = 0;
            if (strike(e, slam ? 10 : 8)) {
                if (slam) {
                    Vec3d o = e.getPos().subtract(b);
                    double h = Math.max(0.6, o.horizontalLength());
                    push(e, o.x / h * 0.6, 0.6, o.z / h * 0.6);
                } else {
                    push(e, f.x * 0.75, 0.22, f.z * 0.75);
                }
            }
        }
        if (slam) {
            GunhaParticles.explosion(w, b.add(0, 0.2, 0), 0.6f, 5, 0.9, WHITE);
            sound(w, SoundEvents.ITEM_MACE_SMASH_GROUND, 1.6f, 0.9f);
        } else {
            w.spawnParticles(ParticleTypes.SWEEP_ATTACK, b.x, b.y, b.z, 1, 0, 0, 0, 0);
            sound(w, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.9f);
        }
    }

    private static double distToSegment(Vec3d p, Vec3d a, Vec3d b) {
        Vec3d ab = b.subtract(a);
        double l2 = ab.lengthSquared();
        double k = l2 < 1e-9 ? 0 : MathHelper.clamp(p.subtract(a).dotProduct(ab) / l2, 0, 1);
        return p.distanceTo(a.add(ab.multiply(k)));
    }

    // Her arms stretched around her, a whole turn

    private void startSpin() {
        spinCd = 100;
        begin(ACT_SPIN, 0);
        playSound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), 1.4f, 0.6f);
    }

    private void tickSpin(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < SPIN_GO) {
            faceTowards(t, 25);
        }
        if (actionTicks == SPIN_GO) {
            sound(w, SoundEvents.ENTITY_BREEZE_WHIRL, 1.6f, 1.2f);
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f, 0.6f);
        }
        if (actionTicks >= SPIN_GO && actionTicks < SPIN_END) {
            if (t != null) {   // toward it
                Vec3d to = t.getPos().subtract(getPos());
                double h = to.horizontalLength();
                if (h > 1.6) {
                    setVelocity(to.x / h * 0.34, getVelocity().y, to.z / h * 0.34);
                    velocityDirty = true;
                }
            }
            for (LivingEntity e : strikeArea(SPIN_REACH, -1.1, 2.2, 8)) {
                Vec3d o = e.getPos().subtract(getPos());
                double h = Math.max(0.5, o.horizontalLength());
                push(e, o.x / h * 1.3, 0.4, o.z / h * 1.3);
            }
        }
        if (actionTicks >= SPIN_LEN) {
            endMove(12);
        }
    }

    // Her arms wound around her, a shell; it opens, all the palms fire at once

    private void startShell() {
        shellCd = 420;
        begin(ACT_SHELL, 0);
        playSound(SoundEvents.ENTITY_ARMADILLO_ROLL, 1.6f, 0.6f);
        playSound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), 1.4f, 0.6f);
        if (getWorld() instanceof ServerWorld w) {
            say(w, "shell");
        }
    }

    private void tickShell(ServerWorld w, @Nullable LivingEntity t) {
        getNavigation().stop();
        if (t != null && actionTicks > 10 && actionTicks < SHELL_OPEN) {
            faceTowards(t, 6);
        }
        if (actionTicks > 14 && actionTicks < SHELL_OPEN && actionTicks % 6 == 0) {
            playSound(SoundEvents.ENTITY_BREEZE_INHALE, 0.9f, 0.7f + actionTicks * 0.015f);
        }
        if (actionTicks == SHELL_OPEN) {
            double a0 = random.nextDouble() * Math.PI;
            Vec3d c = getPos().add(0, 0.95, 0);
            for (int i = 0; i < ArmPoses.COUNT; ++i) {
                double a = a0 + Math.PI * 2 * i / ArmPoses.COUNT;
                Vec3d d = new Vec3d(Math.cos(a), 0, Math.sin(a)), from = c.add(d.multiply(0.7));
                Vec3d to = from.add(d.multiply(8)).add(0, t == null ? 0 : MathHelper.clamp(middle(t).y - from.y, -3, 3) *
                        Math.min(1, 8 / Math.max(1, distanceTo(t))), 0);
                fire(w, from, to, 0.10f, 6, 1.25, 0);
            }
            for (LivingEntity e : strikeArea(2.6, -1.1, 2.2, 6)) {
                Vec3d o = e.getPos().subtract(getPos());
                double h = Math.max(0.5, o.horizontalLength());
                push(e, o.x / h * 1.4, 0.45, o.z / h * 1.4);
            }
            GunhaParticles.explosion(w, c, 0.8f, 6, 0.8, WHITE);
            sound(w, SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), 2.0f, 0.7f);
        }
        if (actionTicks >= SHELL_LEN) {
            endMove(14);
        }
    }

    // The great lance: all her palms feed it above her; wounded enough, she loses it

    private void startGreat() {
        greatCd = 340;
        greatDamage = 0;
        begin(ACT_GREAT, 0);
        playSound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 2.0f, 1.2f);
    }

    private void tickGreat(ServerWorld w, @Nullable LivingEntity t) {
        getNavigation().stop();
        if (t != null && actionTicks < GREAT_LOCK) {
            faceTowards(t, 10);
        }
        if (actionTicks == 6) {
            say(w, "great");
        }
        if (actionTicks < GREAT_GO && actionTicks % 8 == 4) {
            sound(w, SoundEvents.ENTITY_BREEZE_INHALE, 1.6f, 0.6f + actionTicks * 0.012f);
        }
        if (actionTicks == GREAT_LOCK) {   // it is pointed: the last moment to move
            if (t != null) {
                aimAt(lead(t, at(ArmPoses.GREAT), 2.2, 0.5));
            }
            sound(w, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.6f, 1.6f);
        }
        if (actionTicks == GREAT_GO) {
            Vec3d c = at(ArmPoses.GREAT), to = getPos().add(getAim()), dir = to.subtract(c).normalize();
            EntityBomberLance l = new EntityBomberLance(w, this, 0.46f, 26).pierce().splash(4, 14).life(40);
            l.launch(c.subtract(dir.multiply(2.2)), dir, 2.2);
            w.spawnEntity(l);
            GunhaParticles.explosion(w, c.subtract(dir.multiply(1.2)), 1.0f, 6, 0.8, WHITE);
            GunhaParticles.send(w, ParticleTypes.GUST_EMITTER_SMALL, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            sound(w, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 2.5f, 1.2f);
            sound(w, SoundEvents.ENTITY_BREEZE_SHOOT, 2.5f, 0.6f);
            setVelocity(-dir.x * 0.5, 0.1, -dir.z * 0.5);
            velocityDirty = true;
        }
        if (actionTicks >= GREAT_LEN) {
            endMove(6);
        }
    }

    // Her arms short-circuited, or the great lance lost

    private void stun(ServerWorld w, int ticks) {
        cancelAction();
        setAction(ACT_STUN, ticks);
        Vec3d p = getPos().add(0, 1, 0);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 40, 0.7, 0.6, 0.7, 0.25);
        sound(w, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.4f, 1.7f);
        sound(w, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), 1.6f, 0.5f);
        say(w, "stunned");
    }

    private void tickStun() {
        getNavigation().stop();
        if (actionTicks >= getArg()) {
            endMove(4);
        }
    }

    // Beaten: she kneels among the pieces of her arms, then leaves

    private void onKnockedOut(ServerWorld w) {
        if (!duel) {
            return;   // outside a duel she just gets back up
        }
        if (!isPhase2()) {
            if (getAction() != ACT_PHASE) {
                startPhase();
            }
        } else if (getAction() != ACT_BEATEN) {
            cancelAction();
            rain.clear();
            setAction(ACT_BEATEN, 0);
            Vec3d p = getPos().add(0, 0.9, 0);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 60, 0.8, 0.7, 0.8, 0.3);
            GunhaParticles.explosion(w, p, 0.7f, 4, 0.6, WHITE);
            sound(w, SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 1.6f, 1.2f);
            playSound(SoundEvents.ENTITY_PLAYER_BIG_FALL, 1.2f, 1.2f);
        }
    }

    private void tickBeaten(ServerWorld w) {
        getNavigation().stop();
        if (actionTicks == 20) {
            say(w, "defeat");
        }
        if (actionTicks == 60) {
            giveLoot(w);
        }
        if (actionTicks == BEATEN_GO) {
            setNoGravity(true);
            GunhaParticles.explosion(w, getPos().add(0, 0.3, 0), 0.8f, 6, 0.7, WHITE);
            sound(w, SoundEvents.ENTITY_BREEZE_JUMP, 2.0f, 0.9f);
        }
        if (actionTicks >= BEATEN_GO) {
            Vec3d f = forward();
            setVelocity(-f.x * 0.55, 1.1, -f.z * 0.55);
            velocityDirty = true;
            GunhaParticles.send(w, GunhaParticles.smoke(WHITE, 0.6f), getX(), getY() + 0.3, getZ(), 1, 0.1, 0.1, 0.1, 0.01);
        }
        if (actionTicks >= BEATEN_LEN) {
            GunhaParticles.explosion(w, getPos().add(0, 0.8, 0), 1.2f, 8, 0.8, WHITE);
            discard();   // her place frees (remove)
        }
    }

    /** What stays where she knelt: her loot table (a piece of one of her arms, sometimes), one of her plans, experience. */
    private void giveLoot(ServerWorld w) {
        PlayerEntity p = lastPlayerHit == null ? null : w.getPlayerByUuid(lastPlayerHit);
        if (p == null && duelId != null) {
            p = w.getPlayerByUuid(duelId);
        }
        if (w.getGameRules().getBoolean(net.minecraft.world.GameRules.DO_MOB_LOOT)) {
            dropLoot(p != null ? getDamageSources().playerAttack(p) : getDamageSources().generic(), p != null);
            PlanLoot.drop(this, p, 1, CyborgPart.CYBORG_ARM.item);
            ExperienceOrbEntity.spawn(w, getPos().add(0, 0.5, 0), XP);
        }
    }

    // ---- Damage: she can't be killed (except by the void or a command)

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (!(getWorld() instanceof ServerWorld w)) {
            return false;
        }
        boolean bypass = source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
        byte a = getAction();
        if (!bypass) {
            if (a == ACT_PHASE || a == ACT_BEATEN) {
                return false;
            }
            PlayerEntity p = source.getAttacker() instanceof PlayerEntity pl ? pl : null;
            if (p == null) {
                amount *= 0.25f;   // the mobs barely scratch her
            } else {
                if (!duel && challengeable(p) && w.getDifficulty() != Difficulty.PEACEFUL) {
                    startDuel(w, p);
                }
                lastPlayerHit = p.getUuid();
            }
            if (a == ACT_SHELL && actionTicks < SHELL_OPEN && actionTicks > 3 && !ShortCircuit.isElectric(source)) {
                amount *= 0.15f;
                playSound(SoundEvents.ENTITY_ARMADILLO_HURT_REDUCED, 1.2f, 0.8f);
            }
        }
        allowDeath = bypass;
        boolean hurt;
        try {
            hurt = super.damage(source, amount);
        } finally {
            allowDeath = false;
        }
        if (hurt && !bypass && isPhase2() && !knockedOut) {
            if (shockCd <= 0 && ShortCircuit.isElectric(source)) {
                shockCd = SHOCK_COOLDOWN;
                stun(w, SHOCK_STUN);
            } else if (getAction() == ACT_GREAT && actionTicks < GREAT_GO && (greatDamage += amount) >= GREAT_BREAK) {
                GunhaParticles.explosion(w, at(ArmPoses.GREAT), 0.9f, 8, 0.9, WHITE);
                sound(w, SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), 2.0f, 0.6f);
                stun(w, GREAT_STUN);
            }
        }
        tellAction();
        return hurt;
    }

    @Override
    public void setHealth(float health) {
        // at the end of her strength she doesn't die: she shows her arms, or she is beaten
        if (health <= 0 && !allowDeath && getWorld() != null && !getWorld().isClient) {
            health = 1;
            knockedOut = true;
        }
        super.setHealth(health);
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if ((reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED) && getWorld() instanceof ServerWorld w) {
            UniqueState.get(w.getServer(), ID).release(getUuid());
        }
    }

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Text name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_PLAYER_DEATH;
    }

    @Override
    public float getSoundPitch() {
        return 1.35f + random.nextFloat() * 0.1f;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    // ---- Saving (a duel isn't saved: she roams again)

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        setNoGravity(false);
        resetPhase(null);
        if (hasCustomName()) {
            bossBar.setName(getDisplayName());
        }
    }

}
