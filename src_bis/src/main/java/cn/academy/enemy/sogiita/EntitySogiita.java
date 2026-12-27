package cn.academy.enemy.sogiita;

import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.assembly.AssemblyContent;
import cn.academy.enemy.EntityPoweredSuit;
import cn.academy.enemy.Gestures;
import cn.academy.enemy.UniqueState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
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
import java.util.function.Consumer;

/**
 * Sogiita Gunha (not part of the original mod), the seventh Level 5 of Academy City, a hot-blooded brawler who doesn't
 * understand his own power: it comes out as colorful explosions. Spec: SOGIITA_GUNHA.md.
 * <ul>
 *     <li>He appears very rarely anywhere (SogiitaContent), always fighting a squad of HsPS-15 (then the other hostile
 *     mobs around): his explosions are seen from afar. Only one of him exists (UniqueState).</li>
 *     <li>When he sees a player, he goes to his level (a blink), says he looks like he has guts, charges at him and
 *     greets him with a Super Sugoi Punch: the duel begins (a boss bar).</li>
 *     <li>His moves chain fast: blinks behind his opponent then horizontal or vertical blows, an uppercut then a combo
 *     in the air and a slam, teleports to his level, punch flurries, rings of explosions, a dive from the sky, the
 *     charged Super Sugoi Punch (a wave of colored explosions).</li>
 *     <li>At half his health: a wall of rainbow smoke behind him, his fist raised, he heals completely and speeds up.</li>
 *     <li>Beaten, he doesn't die: he follows the player who beat him (at least 30 minutes, then every 10 minutes one
 *     chance in two that he leaves; he may appear again later as a boss).</li>
 * </ul>
 */
public class EntitySogiita extends PathAwareEntity {

    public static final byte MODE_ROAM = 0, MODE_GREET = 1, MODE_DUEL = 2, MODE_FOLLOW = 3;

    public static final byte ACT_NONE = 0, ACT_PUNCH = 1, ACT_SWEEP = 2, ACT_CHOP = 3, ACT_UPPERCUT = 4, ACT_AIR_COMBO = 5,
            ACT_SLAM = 6, ACT_CHARGE = 7, ACT_SUPER = 8, ACT_RUSH = 9, ACT_RING = 10, ACT_DIVE = 11, ACT_BLINK = 12,
            ACT_POINT = 13, ACT_DASH = 14, ACT_PHASE = 15, ACT_KNEEL = 16, ACT_LEAVE = 17, ACT_LAND = 18;
    /** Action lengths and their key ticks (they match the keyframes of assets/academy/animations/sogiita.json). */
    public static final int PUNCH_LEN = 14, PUNCH_HIT = 6, SWEEP_LEN = 14, SWEEP_HIT = 6, CHOP_LEN = 15, CHOP_HIT = 8,
            UPPER_LEN = 10, UPPER_HIT = 5, AIR_LEN = 12, AIR_HIT = 6, SLAM_LEN = 16, SLAM_HIT = 5, SUPER_LEN = 18,
            RUSH_LEN = 18, RUSH_HIT = 9, RING_LEN = 26, RING_HIT = 8, DIVE_LEN = 40, DIVE_HANG = 10, DIVE_GO = 14,
            BLINK_LEN = 5, POINT_LEN = 44, DASH_LEN = 30, PHASE_LEN = 72, KNEEL_LEN = 80, KNEEL_UP = 60, LEAVE_LEN = 36;
    /** How far the beam of his Super Sugoi Punch reaches (it stops at a wall). */
    public static final double BEAM_RANGE = 24;
    /** Where the beam comes from: his height, how far ahead of him; when it leaves (seconds after the blow). */
    public static final double BEAM_EYE = 1.35, BEAM_FROM = 0.8, BEAM_START = 0.06;
    private static final double BEAM_OUT = 0.27, BEAM_SLOWS = 1.35;
    /** A follower stays at least 30 minutes, then every 10 minutes he leaves one time in two. */
    public static final int FOLLOW_MIN = 36000, FOLLOW_CHECK = 12000;
    /** A follower's regeneration, each tick (all his health in under 5 seconds). */
    public static final float FOLLOW_REGEN = 4;

    private static final TrackedData<Byte> MODE = DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.BYTE);
    /** The current action in the low byte, a counter above (an action started again is seen by the clients). */
    private static final TrackedData<Integer> ACTION =
            DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.INTEGER);
    /** A detail of the action: the fist of a punch (0 right, 1 left), the length of a charge, the opening punch. */
    private static final TrackedData<Byte> ARG = DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Boolean> PHASE2 =
            DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.BOOLEAN);
    /** Vanished in his smoke (a blink): not drawn. */
    private static final TrackedData<Boolean> VANISHED =
            DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.BOOLEAN);
    /** He has someone to fight (his guard up). */
    private static final TrackedData<Boolean> FIGHTING =
            DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.BOOLEAN);
    /** The beam of his Super Sugoi Punch: its direction times its length (from his fist). */
    private static final TrackedData<Vector3f> BEAM =
            DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.VECTOR3F);
    /** The colour of what he is doing (SogiitaEffects): the brush has it before the blow, its smoke after. */
    private static final TrackedData<Byte> COLOR = DataTracker.registerData(EntitySogiita.class, TrackedDataHandlerRegistry.BYTE);

    private static final Identifier PHASE2_SPEED_ID = AcademyCraft.id("sogiita_phase2");
    private static final EntityAttributeModifier PHASE2_SPEED =
            new EntityAttributeModifier(PHASE2_SPEED_ID, 0.3, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);

    private static final int M_PUNCH = 0, M_SWEEP = 1, M_CHOP = 2, M_UPPER = 3, M_RUSH = 4, M_RING = 5, M_SUPER = 6,
            M_DIVE = 7, M_BLINK_SWEEP = 8, M_BLINK_CHOP = 9, M_BLINK_UPPER = 10, M_BLINK_PUNCH = 11, M_COUNT = 12;

    private final ServerBossBar bossBar = (ServerBossBar) new ServerBossBar(Text.translatable("entity.academy.sogiita_gunha"),
            BossBar.Color.YELLOW, BossBar.Style.NOTCHED_10).setDarkenSky(false);

    private int actionTicks, actionSeq;
    private int globalCd, superCd, ringCd, rushCd, upperCd, diveCd, blinkCd;
    private int lastMove = -1, repath, strafeTicks, lostTicks, greetStep;
    private float strafeDir = 1;
    private byte blinkNext;
    private Vec3d blinkTo = Vec3d.ZERO, superFrom = Vec3d.ZERO, superDir = Vec3d.ZERO, diveTo = Vec3d.ZERO;
    private double superReach, superDone;
    @Nullable
    private UUID duelId, ownerId, lastPlayerHit;
    private int followTicks, nextLeaveCheck = FOLLOW_MIN;
    private boolean leaving, knockedOut, allowDeath;
    private final Set<UUID> hitOnce = new HashSet<>();
    @Nullable
    private LivingEntity airTarget, slamVictim;
    private int slamWatch, lastColor = -1;

    // Client: the current action (see SogiitaRender), its number
    public byte clientAction;
    public int clientActionTicks, clientActionId = -1;
    /** Client: what draws his power (SogiitaFx), told of each of his ticks. */
    public static Consumer<EntitySogiita> clientHook = e -> {};

    public EntitySogiita(EntityType<? extends EntitySogiita> type, World world) {
        super(type, world);
        experiencePoints = 100;
        bossBar.setVisible(false);
        setPersistent();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 360)
                .add(EntityAttributes.GENERIC_ARMOR, 8)
                .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 4)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.85)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(MODE, MODE_ROAM);
        builder.add(ACTION, 0);
        builder.add(ARG, (byte) 0);
        builder.add(PHASE2, false);
        builder.add(VANISHED, false);
        builder.add(FIGHTING, false);
        builder.add(BEAM, new Vector3f());
        builder.add(COLOR, (byte) 0);
    }

    @Override
    protected void initGoals() {
        // he fights with his own logic (mobTick); the goals only make him wander when nothing happens
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.9) {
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

    /** Nothing to fight, no action, nobody to follow: he wanders. */
    private boolean calm() {
        return getMode() == MODE_ROAM && getAction() == ACT_NONE && getTarget() == null;
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason,
                                 @Nullable EntityData data) {
        EntityData d = super.initialize(world, difficulty, reason, data);
        setPersistent();
        // the newest takes the place (a spawn egg, a command): the other one vanishes
        MinecraftServer server = world.toServerWorld().getServer();
        UniqueState.get(server, "sogiita").claim(getUuid(), UniqueState.now(server));
        if (reason == SpawnReason.SPAWN_EGG) {   // he always comes with the HsPS-15 he is fighting
            SogiitaContent.spawnEscort(world.toServerWorld(), this);
        }
        return d;
    }

    // ---- State

    public byte getMode() {
        return dataTracker.get(MODE);
    }

    private void setMode(byte mode) {
        dataTracker.set(MODE, mode);
    }

    public byte getAction() {
        return (byte) (dataTracker.get(ACTION) & 0xFF);
    }

    public byte getArg() {
        return dataTracker.get(ARG);
    }

    public boolean isPhase2() {
        return dataTracker.get(PHASE2);
    }

    public boolean isVanished() {
        return dataTracker.get(VANISHED);
    }

    public boolean isFighting() {
        return dataTracker.get(FIGHTING);
    }

    public Vector3f getBeam() {
        return dataTracker.get(BEAM);
    }

    public int getColor() {
        return MathHelper.clamp(dataTracker.get(COLOR), 0, SogiitaEffects.COLORS - 1);
    }

    /** How far the head of the beam is (blocks), t seconds after it left; it slows down as it goes. */
    public static double beamHead(double t) {
        return BEAM_RANGE * (1 - Math.pow(1 - MathHelper.clamp(t / BEAM_OUT, 0, 1), BEAM_SLOWS));
    }

    /** When its head is that far. */
    public static double beamTime(double blocks) {
        return BEAM_OUT * (1 - Math.pow(1 - MathHelper.clamp(blocks / BEAM_RANGE, 0, 1), 1 / BEAM_SLOWS));
    }

    private void setAction(byte a, int arg) {
        actionSeq = (actionSeq + 1) & 0xFFFFFF;
        if (a != ACT_NONE && a != ACT_LAND && a != ACT_CHARGE && a != ACT_SUPER && a != ACT_PHASE) {
            dataTracker.set(COLOR, (byte) nextColor());
        }
        dataTracker.set(ARG, (byte) arg);
        dataTracker.set(ACTION, actionSeq << 8 | (a & 0xFF));
        actionTicks = 0;
        hitOnce.clear();
    }

    private float cdScale() {
        return isPhase2() ? 0.65f : 1f;
    }

    private Vec3d forward() {
        return Vec3d.fromPolar(0, getYaw());
    }

    /** Turns toward an entity (his body, his head), at most maxDeg degrees. */
    private void faceTowards(Entity t, float maxDeg) {
        double dx = t.getX() - getX(), dz = t.getZ() - getZ();
        if (dx * dx + dz * dz > 1e-4) {
            float want = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90;
            float yaw = getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(want - getYaw()), -maxDeg, maxDeg);
            setYaw(yaw);
            setBodyYaw(yaw);
            setHeadYaw(yaw);
        }
        getLookControl().lookAt(t, 40, 40);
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
        clientHook.accept(this);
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
        bossBar.setPercent(getHealth() / getMaxHealth());
        bossBar.setVisible(getMode() == MODE_DUEL);
        if (knockedOut) {
            knockedOut = false;
            onKnockedOut(w);
        }
        tickSlamVictim(w);
        tickRegen();
        switch (getMode()) {
            case MODE_GREET -> tickGreet(w);
            case MODE_DUEL -> tickDuel(w);
            case MODE_FOLLOW -> tickFollow(w);
            default -> tickRoam(w);
        }
        if (actionSeq == doing) {   // (what he has just begun counts from the next tick on)
            ++actionTicks;
            tickAction(w);
        }
        dataTracker.set(FIGHTING, getTarget() != null);
        if (actionSeq != doing) {
            tellAction();
        }
    }

    /**
     * What he begins on his feet is told at once (Gestures): his fist is where its smoke and its sound are. What carries him
     * elsewhere waits: the screens show him a little behind where he is.
     */
    private void tellAction() {
        byte a = getAction();
        if (a == ACT_NONE || a == ACT_BLINK || a == ACT_RUSH || a == ACT_DASH || a == ACT_DIVE || a == ACT_LAND) {
            return;
        }
        Gestures.tell(this, ACTION, ARG, COLOR, BEAM, VANISHED, FIGHTING);
    }

    /** Only one of him: he renews his place, or vanishes if another one holds it. */
    private boolean holdPlace(ServerWorld w) {
        MinecraftServer server = w.getServer();
        UniqueState st = UniqueState.get(server, "sogiita");
        long now = UniqueState.now(server);
        if (st.isMine(getUuid()) || st.isFree(now)) {
            st.claim(getUuid(), now);
            return true;
        }
        fx(SogiitaEffects.VANISH, getPos(), UP);
        discard();
        return false;
    }

    private void tickCooldowns() {
        if (globalCd > 0) --globalCd;
        if (superCd > 0) --superCd;
        if (ringCd > 0) --ringCd;
        if (rushCd > 0) --rushCd;
        if (upperCd > 0) --upperCd;
        if (diveCd > 0) --diveCd;
        if (blinkCd > 0) --blinkCd;
    }

    /**
     * Outside a duel he gets back up: roaming, he heals steadily; as a follower his regeneration is huge (FOLLOW_REGEN
     * each tick): he is almost invincible, only one enormous blow can bring him down.
     */
    private void tickRegen() {
        if (!isAlive() || getHealth() >= getMaxHealth()) {
            return;
        }
        byte m = getMode();
        if (m == MODE_FOLLOW) {
            heal(FOLLOW_REGEN);
        } else if (m == MODE_ROAM && age % 10 == 0) {
            heal(2);
        }
    }

    // ---- Roaming: the HsPS-15 first, then the other hostile mobs; a player in sight: the greeting

    private void tickRoam(ServerWorld w) {
        if (getAction() == ACT_NONE) {
            PlayerEntity p = findChallenger(w);
            if (p != null) {
                startGreet(p);
                return;
            }
        }
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || !isPrey(t) || squaredDistanceTo(t) > 40 * 40)) {
            setTarget(null);
            t = null;
        }
        if (t == null && age % 10 == 5) {
            t = findPrey(w);
            setTarget(t);
        }
        if (getAction() == ACT_NONE && t != null) {
            fightMob(t);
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

    /** What he fights while roaming: the HsPS-15 and the hostile mobs, not what belongs to the players. */
    private boolean isPrey(LivingEntity e) {
        if (e == this || e instanceof EntitySogiita || !e.isAlive()) {
            return false;
        }
        if (MentalOutHelper.controller(e) != null || e instanceof TameableEntity te && te.isTamed()) {
            return false;
        }
        return e instanceof EntityPoweredSuit || e instanceof Monster;
    }

    @Nullable
    private LivingEntity findPrey(ServerWorld w) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (EntityPoweredSuit s : w.getEntitiesByClass(EntityPoweredSuit.class, getBoundingBox().expand(32), this::isPrey)) {
            double d = squaredDistanceTo(s);
            if (d < bd) {
                best = s;
                bd = d;
            }
        }
        if (best != null) {
            return best;
        }
        for (MobEntity m : w.getEntitiesByClass(MobEntity.class, getBoundingBox().expand(24), this::isPrey)) {
            double d = squaredDistanceTo(m);
            if (d < bd) {
                best = m;
                bd = d;
            }
        }
        return best;
    }

    /** Against the mobs (roaming, following): a lighter choice of moves. */
    private void fightMob(LivingEntity t) {
        double d = distanceTo(t);
        faceTowards(t, 35);
        approach(t, d, 2.6, 1.25);
        if (globalCd > 0) {
            return;
        }
        boolean sees = getVisibilityCache().canSee(t);
        if (sees && d > 6 && d < 22 && superCd <= 0 && random.nextInt(3) == 0) {
            startCharge(24);
            return;
        }
        if (d > 3.6) {
            if (blinkCd <= 0 && random.nextInt(3) != 0) {
                byte next = switch (random.nextInt(4)) {
                    case 0 -> ACT_SWEEP;
                    case 1 -> ACT_CHOP;
                    case 2 -> upperCd <= 0 && t.getHeight() < 2.6f ? ACT_UPPERCUT : ACT_PUNCH;
                    default -> ACT_PUNCH;
                };
                startBlinkBehind(t, next);
            }
            return;
        }
        int r = random.nextInt(10);
        if (r < 3) {
            startPunch();
        } else if (r < 5) {
            startSweep();
        } else if (r < 7 && upperCd <= 0 && t.getHeight() < 2.6f) {
            startUppercut();
        } else if (r < 8 && ringCd <= 0) {
            startRing();
        } else if (r < 9 && rushCd <= 0) {
            startRush();
        } else {
            startChop();
        }
    }

    private void approach(LivingEntity t, double d, double near, double speed) {
        if (d > near) {
            if (--repath <= 0) {
                repath = 8;
                getNavigation().startMovingTo(t, speed);
            }
        } else {
            getNavigation().stop();
        }
    }

    // ---- The greeting: to the player's level, "you look like you've got guts", a charge, the Super Sugoi Punch

    private void startGreet(PlayerEntity p) {
        cancelAction();
        setMode(MODE_GREET);
        duelId = p.getUuid();
        lastPlayerHit = null;
        setTarget(p);
        greetStep = 0;
        resetPhase();
        setHealth(getMaxHealth());
    }

    private void tickGreet(ServerWorld w) {
        PlayerEntity p = duelId == null ? null : w.getPlayerByUuid(duelId);
        if (p == null || !challengeable(p) || squaredDistanceTo(p) > 64 * 64) {
            backToRoam();
            return;
        }
        setTarget(p);
        if (getAction() != ACT_NONE) {
            return;
        }
        double d = distanceTo(p);
        switch (greetStep) {
            case 0 -> {    // to his level
                if (Math.abs(p.getY() - getY()) > 2.5 || d > 16 || !getVisibilityCache().canSee(p)) {
                    Vec3d spot = findSpotNear(w, p, 7, 9);
                    if (spot != null) {
                        greetStep = 1;
                        startBlinkTo(spot, ACT_NONE);
                        return;
                    }
                    faceTowards(p, 30);
                    approach(p, d, 8, 1.3);
                    return;
                }
                greetStep = 1;
            }
            case 1 -> {
                faceTowards(p, 30);
                if (d > 11) {
                    approach(p, d, 10, 1.2);
                    return;
                }
                getNavigation().stop();
                greetStep = 2;
                startPoint();
            }
            case 2 -> {
                greetStep = 3;
                startDash();
            }
            case 3 -> {
                greetStep = 4;
                startSuper(true);
            }
            default -> startDuel(p);
        }
    }

    private void startDuel(PlayerEntity p) {
        setMode(MODE_DUEL);
        setTarget(p);
        lostTicks = 0;
        globalCd = 8;
    }

    // ---- The duel

    private void tickDuel(ServerWorld w) {
        PlayerEntity main = duelId == null ? null : w.getPlayerByUuid(duelId);
        if (main != null && !main.isAlive()) {
            endDuel(w, "win");
            return;
        }
        LivingEntity t = getTarget();
        boolean ok = t != null && t.isAlive() && (!(t instanceof PlayerEntity tp) || challengeable(tp)) &&
                squaredDistanceTo(t) < 64 * 64;
        if (!ok) {
            PlayerEntity next = pickChallenger(w, main);
            if (next == null) {
                setTarget(null);
                if (++lostTicks > 100) {
                    endDuel(w, main == null || !main.isAlive() ? "win" : "escape");
                }
                return;
            }
            setTarget(next);
            t = next;
        }
        lostTicks = 0;
        if (!isPhase2() && getHealth() <= getMaxHealth() * 0.5f && getAction() != ACT_PHASE && getAction() != ACT_KNEEL) {
            startPhase();
            return;
        }
        if (getAction() == ACT_NONE) {
            duelMove(t);
        }
    }

    /** Another opponent for the duel: whoever hit him last, the challenger, another player in sight. */
    @Nullable
    private PlayerEntity pickChallenger(ServerWorld w, @Nullable PlayerEntity main) {
        PlayerEntity last = lastPlayerHit == null ? null : w.getPlayerByUuid(lastPlayerHit);
        if (last != null && challengeable(last) && squaredDistanceTo(last) < 48 * 48) {
            return last;
        }
        if (main != null && challengeable(main) && squaredDistanceTo(main) < 64 * 64) {
            return main;
        }
        PlayerEntity p = findChallenger(w);
        return p != null && squaredDistanceTo(p) < 32 * 32 ? p : null;
    }

    private void endDuel(ServerWorld w, String key) {
        say(w, key);
        backToRoam();
    }

    private void backToRoam() {
        cancelAction();
        setMode(MODE_ROAM);
        duelId = null;
        setTarget(null);
        resetPhase();
        setHealth(getMaxHealth());
    }

    private void duelMove(LivingEntity t) {
        double d = distanceTo(t), dy = t.getY() - getY();
        faceTowards(t, 45);
        if (d > 3.8) {
            approach(t, d, 3.4, isPhase2() ? 1.45 : 1.3);
        } else {   // he circles around him
            getNavigation().stop();
            if (--strafeTicks <= 0) {
                strafeTicks = 25 + random.nextInt(40);
                strafeDir = -strafeDir;
            }
            getMoveControl().strafeTo(d < 2.2 ? -0.4f : 0.1f, strafeDir * 0.55f);
        }
        if (globalCd > 0) {
            return;
        }
        // to his level: on a pillar, in a pit, flying, far: he teleports next to him
        if ((Math.abs(dy) > 3.0 || d > 20) && blinkCd <= 0 && startBlinkBehind(t, random.nextBoolean() ? ACT_SWEEP : ACT_PUNCH)) {
            lastMove = M_BLINK_SWEEP;
            return;
        }
        startMove(pickMove(t, d), t);
    }

    /** A move chosen by the distance, the cooldowns, never the same twice in a row (rarely). */
    private int pickMove(LivingEntity t, double d) {
        float[] wt = new float[M_COUNT];
        boolean sees = getVisibilityCache().canSee(t);
        if (d <= 3.8) {
            wt[M_PUNCH] = 3;
            wt[M_SWEEP] = 2.2f;
            wt[M_CHOP] = 1.6f;
            if (upperCd <= 0) wt[M_UPPER] = 3;
            if (rushCd <= 0) wt[M_RUSH] = 2.2f;
            if (ringCd <= 0) wt[M_RING] = 1.4f;
            if (blinkCd <= 0) {
                wt[M_BLINK_SWEEP] = 1.2f;
                wt[M_BLINK_CHOP] = 1;
            }
        } else if (d <= 12) {
            if (blinkCd <= 0) {
                wt[M_BLINK_SWEEP] = 3;
                wt[M_BLINK_CHOP] = 2.4f;
                wt[M_BLINK_PUNCH] = 1.6f;
                if (upperCd <= 0) wt[M_BLINK_UPPER] = 2.2f;
            }
            if (rushCd <= 0) wt[M_RUSH] = 2;
            if (ringCd <= 0 && d < 8) wt[M_RING] = 1.4f;
            if (superCd <= 0 && sees) wt[M_SUPER] = 1.8f;
            if (diveCd <= 0) wt[M_DIVE] = 1.6f;
        } else {
            if (superCd <= 0 && sees) wt[M_SUPER] = 3.5f;
            if (diveCd <= 0) wt[M_DIVE] = 2.4f;
            if (blinkCd <= 0) {
                wt[M_BLINK_SWEEP] = 2.5f;
                wt[M_BLINK_CHOP] = 2;
                if (upperCd <= 0) wt[M_BLINK_UPPER] = 1.5f;
            }
        }
        if (isPhase2()) {
            wt[M_SUPER] *= 1.4f;
            wt[M_BLINK_UPPER] *= 1.3f;
            wt[M_RUSH] *= 1.2f;
        }
        if (lastMove >= 0) {
            wt[lastMove] *= 0.25f;
        }
        float sum = 0;
        for (float x : wt) sum += x;
        if (sum <= 0) {
            return -1;  // he walks closer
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

    private void startMove(int m, LivingEntity t) {
        if (m < 0) {
            return;
        }
        lastMove = m;
        switch (m) {
            case M_PUNCH -> startPunch();
            case M_SWEEP -> startSweep();
            case M_CHOP -> startChop();
            case M_UPPER -> startUppercut();
            case M_RUSH -> startRush();
            case M_RING -> startRing();
            case M_SUPER -> startCharge(isPhase2() ? 20 : 30);
            case M_DIVE -> startDive();
            case M_BLINK_SWEEP -> {
                if (!startBlinkBehind(t, ACT_SWEEP)) startRush();
            }
            case M_BLINK_CHOP -> {
                if (!startBlinkBehind(t, ACT_CHOP)) startPunch();
            }
            case M_BLINK_UPPER -> {
                if (!startBlinkBehind(t, ACT_UPPERCUT)) startPunch();
            }
            case M_BLINK_PUNCH -> {
                if (!startBlinkBehind(t, ACT_PUNCH)) startPunch();
            }
            default -> {
            }
        }
    }

    // ---- Following the player who beat him

    @Nullable
    private PlayerEntity owner(ServerWorld w) {
        return ownerId == null ? null : w.getPlayerByUuid(ownerId);
    }

    private void tickFollow(ServerWorld w) {
        ++followTicks;
        if (followTicks >= nextLeaveCheck) {
            nextLeaveCheck += FOLLOW_CHECK;
            if (random.nextBoolean()) {
                leaving = true;
            }
        }
        if (leaving && getAction() == ACT_NONE) {
            startLeave(w);
            return;
        }
        PlayerEntity o = owner(w);
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || !canFollowerAttack(t, o) || o != null && t.squaredDistanceTo(o) > 24 * 24)) {
            setTarget(null);
            t = null;
        }
        if (t == null && o != null && age % 10 == 3) {
            t = findOwnerFoe(w, o);
            setTarget(t);
        }
        if (getAction() != ACT_NONE) {
            return;
        }
        if (t != null) {
            fightMob(t);
            return;
        }
        if (o == null) {
            getNavigation().stop();
            return;
        }
        double d = distanceTo(o);
        if (d > 24 && blinkCd <= 0) {   // far behind: a blink next to his friend
            Vec3d spot = findSpotNear(w, o, 2, 4);
            if (spot != null) {
                startBlinkTo(spot, ACT_NONE);
                return;
            }
        }
        if (d > 5) {
            if (--repath <= 0) {
                repath = 10;
                getNavigation().startMovingTo(o, d > 10 ? 1.35 : 1.0);
            }
        } else {
            getNavigation().stop();
            getLookControl().lookAt(o, 10, 40);
        }
    }

    /** His friend's foe: what attacked him or what he attacks, else the nearest hostile mob around him. */
    @Nullable
    private LivingEntity findOwnerFoe(ServerWorld w, PlayerEntity o) {
        LivingEntity a = o.getAttacker();
        if (a != null && a.isAlive() && canFollowerAttack(a, o) && a.squaredDistanceTo(o) < 24 * 24) {
            return a;
        }
        LivingEntity b = o.getAttacking();
        if (b != null && b.isAlive() && canFollowerAttack(b, o) && b.squaredDistanceTo(o) < 24 * 24) {
            return b;
        }
        LivingEntity best = null;
        double bd = 14 * 14;
        for (MobEntity m : w.getEntitiesByClass(MobEntity.class, o.getBoundingBox().expand(14),
                e -> e instanceof Monster && !(e instanceof CreeperEntity) && canFollowerAttack(e, o))) {
            double d = m.squaredDistanceTo(o);
            if (d < bd) {
                bd = d;
                best = m;
            }
        }
        return best;
    }

    /** A follower spares his friend, his friend's pets and guards, and the players who didn't attack them. */
    private boolean canFollowerAttack(LivingEntity e, @Nullable PlayerEntity o) {
        if (e == this || !e.isAlive() || e instanceof EntitySogiita || e instanceof ArmorStandEntity) {
            return false;
        }
        if (ownerId != null) {
            if (ownerId.equals(e.getUuid()) || e instanceof TameableEntity te && ownerId.equals(te.getOwnerUuid()) ||
                    ownerId.equals(MentalOutHelper.controller(e))) {
                return false;
            }
        }
        if (e instanceof PassiveEntity && !(e instanceof TameableEntity)) {
            return false;
        }
        if (e instanceof PlayerEntity p) {
            return challengeable(p) && (p == getAttacker() || o != null && p == o.getAttacker());
        }
        return true;
    }

    // ---- What his blows hurt

    private boolean canHurt(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof EntitySogiita || e instanceof ArmorStandEntity) {
            return false;
        }
        if (e instanceof PlayerEntity p && !challengeable(p)) {
            return false;
        }
        byte m = getMode();
        if (m == MODE_FOLLOW) {
            return canFollowerAttack(e, getWorld() instanceof ServerWorld w ? owner(w) : null) &&
                    (!(e instanceof PlayerEntity) || e == getTarget());
        }
        if (m == MODE_ROAM) {
            return isPrey(e);
        }
        // greeting, duel: the players and what fights for them, the hostile mobs; not the peaceful animals, villagers
        return !(e instanceof PassiveEntity) || e instanceof TameableEntity te && te.isTamed();
    }

    private boolean strike(LivingEntity e, float base) {
        float dmg = base * (isPhase2() ? 1.15f : 1f) * (getMode() == MODE_ROAM ? 0.6f : 1f);
        return e.damage(getDamageSources().mobAttack(this), dmg);
    }

    /** Hurts what stands in front of him: within reach, in a cone (cosine of its half angle). */
    private List<LivingEntity> strikeArea(double reach, double cos, double maxDy, float base, boolean repeat) {
        Vec3d f = forward();
        List<LivingEntity> hits = new ArrayList<>();
        for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(reach, maxDy, reach),
                this::canHurt)) {
            Vec3d to = e.getPos().subtract(getPos());
            double h = Math.sqrt(to.x * to.x + to.z * to.z);
            if (h - e.getWidth() / 2 > reach || h > 0.5 && (to.x * f.x + to.z * f.z) / h < cos || Math.abs(to.y) > maxDy) {
                continue;
            }
            if (repeat) {
                e.timeUntilRegen = 0;   // a flurry: every blow counts
            }
            if (strike(e, base)) {
                hits.add(e);
            }
        }
        return hits;
    }

    /** Throws it (his blows push even the sturdy ones a little). */
    private static void push(LivingEntity e, double vx, double vy, double vz) {
        double res = MathHelper.clamp(e.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE), 0, 1);
        double k = 1 - res * 0.7;
        e.setVelocity(e.getVelocity().multiply(0.3).add(vx * k, vy * k, vz * k));
        e.velocityModified = true;
    }

    private void lunge(LivingEntity t, double speed) {
        Vec3d to = t.getPos().subtract(getPos());
        Vec3d h = new Vec3d(to.x, 0, to.z);
        if (h.lengthSquared() < 1e-4) {
            return;
        }
        h = h.normalize().multiply(speed);
        setVelocity(h.x, getVelocity().y, h.z);
        velocityDirty = true;
    }

    /** The colour of a blow: one plain colour for each, never the same twice in a row. */
    private int nextColor() {
        int c = random.nextInt(lastColor < 0 ? SogiitaEffects.COLORS : SogiitaEffects.COLORS - 1);
        return lastColor = lastColor < 0 || c < lastColor ? c : c + 1;
    }

    private static final Vec3d UP = new Vec3d(0, 1, 0);

    /** What the players around see of his power (SogiitaEffects), in the colour of what he is doing. */
    private void fx(int what, Vec3d at, Vec3d dir) {
        SogiitaEffects.send(this, what, getColor(), at, dir);
    }

    /** Where a blow lands on it: its middle, on his side. */
    private Vec3d hitPoint(LivingEntity e) {
        Vec3d c = e.getPos().add(0, e.getHeight() * 0.6, 0);
        Vec3d toMe = getPos().add(0, 1.2, 0).subtract(c);
        if (toMe.lengthSquared() > 1e-4) {
            c = c.add(toMe.normalize().multiply(Math.min(0.5, e.getWidth() * 0.5)));
        }
        return c;
    }

    /** Where his blow ends when it hits nothing: in front of him, at his chest's height. */
    private Vec3d reachPoint(double d) {
        return getPos().add(forward().multiply(d)).add(0, 1.2, 0);
    }

    // ---- His sounds (SogiitaSounds): the volume is how far they are heard, 16 blocks each

    /** A sound where he is, never twice quite the same (the ones that must end in time are played at pitch 1, with playSound). */
    private void sound(SoundEvent s, float volume, float pitch) {
        soundAt(getPos(), s, volume, pitch);
    }

    private void soundAt(Vec3d p, SoundEvent s, float volume, float pitch) {
        if (!isSilent()) {
            getWorld().playSound(null, p.x, p.y, p.z, s, getSoundCategory(), volume, pitch * (0.97f + random.nextFloat() * 0.06f));
        }
    }

    /** The brush, as a blow begins: it warns of it. */
    private void brushSound(float pitch) {
        sound(SogiitaSounds.BRUSH, 1.5f, pitch);
    }

    /** His blow as it lands, or his fist that meets nothing. */
    private void blowSound(boolean landed, float pitch) {
        sound(landed ? SogiitaSounds.BLOW : SogiitaSounds.MISS, 1.5f, pitch);
    }

    /** A boss, then a friend: the sound settings of the hostile creatures, then of the friendly ones. */
    @Override
    public SoundCategory getSoundCategory() {
        return getMode() == MODE_FOLLOW ? SoundCategory.NEUTRAL : SoundCategory.HOSTILE;
    }

    private void say(ServerWorld w, String key) {
        Text line = Text.translatable("ac.sogiita.says", Text.translatable("ac.sogiita." + key)).formatted(Formatting.GOLD);
        for (ServerPlayerEntity p : w.getPlayers(q -> q.squaredDistanceTo(this) < 64 * 64)) {
            p.sendMessage(line, false);
        }
    }

    private void shout(ServerWorld w, String key) {
        Text line = Text.translatable("ac.sogiita." + key).formatted(Formatting.GOLD, Formatting.BOLD);
        for (ServerPlayerEntity p : w.getPlayers(q -> q.squaredDistanceTo(this) < 48 * 48)) {
            p.sendMessage(line, true);
        }
    }

    // ---- Actions (single heavy blows, each with a burst of smoke of one color)

    private void tickAction(ServerWorld w) {
        LivingEntity t = getTarget();
        switch (getAction()) {
            case ACT_PUNCH -> tickPunch(w, t);
            case ACT_SWEEP -> tickSweep(w, t);
            case ACT_CHOP -> tickChop(w, t);
            case ACT_UPPERCUT -> tickUppercut(w, t);
            case ACT_AIR_COMBO -> tickAirHook(w);
            case ACT_SLAM -> tickSlam(w);
            case ACT_CHARGE -> tickCharge(w, t);
            case ACT_SUPER -> tickSuper(w);
            case ACT_RUSH -> tickDashStrike(w, t);
            case ACT_RING -> tickRing(w);
            case ACT_DIVE -> tickDive(w, t);
            case ACT_BLINK -> tickBlink(w, t);
            case ACT_POINT -> tickPoint(w, t);
            case ACT_DASH -> tickDash(w, t);
            case ACT_PHASE -> tickPhase(w, t);
            case ACT_KNEEL -> tickKneel(w);
            case ACT_LEAVE -> tickLeave(w);
            case ACT_LAND -> tickLand();
            default -> {
            }
        }
    }

    private void endMove(int pause) {
        setAction(ACT_NONE, 0);
        setNoGravity(false);
        airTarget = null;
        dataTracker.set(VANISHED, false);
        globalCd = Math.round(pause * cdScale());
    }

    /** After a blow, in a fight, he may follow up at once with another one (more often in phase 2). */
    private void endOrChain(int pause) {
        LivingEntity t = getTarget();
        if (t != null && t.isAlive() && getMode() != MODE_GREET && random.nextFloat() < (isPhase2() ? 0.5f : 0.25f)) {
            setNoGravity(false);
            if (distanceTo(t) < 3.4 && upperCd <= 0 && random.nextBoolean()) {
                startUppercut();
                return;
            }
            if (blinkCd <= 0 && startBlinkBehind(t, random.nextBoolean() ? ACT_SWEEP : ACT_CHOP)) {
                return;
            }
        }
        endMove(pause);
    }

    private void cancelAction() {
        if (getAction() == ACT_CHARGE && getWorld() instanceof ServerWorld w) {   // no blow will come: it stops being heard
            w.getChunkManager().sendToNearbyPlayers(this, new StopSoundS2CPacket(SogiitaSounds.charge(getArg()).getId(), null));
        }
        setAction(ACT_NONE, 0);
        setNoGravity(false);
        airTarget = null;
        dataTracker.set(VANISHED, false);
        getNavigation().stop();
    }

    // A straight punch, one, heavy (mostly his right fist)

    private void startPunch() {
        getNavigation().stop();
        setAction(ACT_PUNCH, random.nextInt(3) == 0 ? 1 : 0);
        brushSound(1);
    }

    private void tickPunch(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks <= PUNCH_HIT) {
            faceTowards(t, 35);
            if (actionTicks == PUNCH_HIT - 2 && distanceTo(t) > 2.4) {
                lunge(t, 0.6);
            }
        }
        if (actionTicks == PUNCH_HIT) {
            Vec3d f = forward();
            List<LivingEntity> hits = strikeArea(3.4, 0.45, 2.6, 10f, false);
            for (LivingEntity e : hits) {
                push(e, f.x * 1.25, 0.35, f.z * 1.25);
            }
            fx(SogiitaEffects.PUNCH, getPos().add(f.multiply(1.2)).add(0, 1, 0), f);   // out of his fist
            blowSound(!hits.isEmpty(), 1);
        }
        if (actionTicks >= PUNCH_LEN) {
            endOrChain(16);
        }
    }

    // A horizontal hook (often right after a blink behind)

    private void startSweep() {
        getNavigation().stop();
        setAction(ACT_SWEEP, 0);
        brushSound(1);
    }

    private void tickSweep(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < SWEEP_HIT) {
            faceTowards(t, 30);
            if (actionTicks == SWEEP_HIT - 2 && distanceTo(t) > 2.6) {
                lunge(t, 0.5);
            }
        }
        if (actionTicks == SWEEP_HIT) {
            Vec3d f = forward(), left = new Vec3d(f.z, 0, -f.x);
            List<LivingEntity> hits = strikeArea(3.7, -0.25, 2.6, 10f, false);
            for (LivingEntity e : hits) {
                push(e, left.x * 1.45 + f.x * 0.3, 0.3, left.z * 1.45 + f.z * 0.3);
            }
            // the hook ends to his left: its smoke goes there
            Vec3d sweep = left.multiply(0.85).add(f.multiply(0.5)).normalize();
            fx(SogiitaEffects.SWEEP, hits.isEmpty() ? reachPoint(1.6).add(left.multiply(0.6)) : hitPoint(hits.get(0)), sweep);
            blowSound(!hits.isEmpty(), 1.06f);
        }
        if (actionTicks >= SWEEP_LEN) {
            endOrChain(16);
        }
    }

    // A vertical hammer blow: down to the ground, or down from the air

    private void startChop() {
        getNavigation().stop();
        setAction(ACT_CHOP, 0);
        brushSound(0.85f);
    }

    private void tickChop(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < CHOP_HIT) {
            faceTowards(t, 30);
            if (actionTicks == CHOP_HIT - 3 && distanceTo(t) > 2.6) {
                lunge(t, 0.45);
            }
        }
        if (actionTicks == CHOP_HIT) {
            Vec3d f = forward();
            List<LivingEntity> hits = strikeArea(3.3, 0.35, 2.8, 11f, false);
            for (LivingEntity e : hits) {
                if (e.isOnGround()) {
                    push(e, f.x * 0.35, 0.3, f.z * 0.35);
                } else {
                    push(e, 0, -1.6, 0);
                }
            }
            fx(SogiitaEffects.CHOP, getPos(), f);   // the smoke rushes forward along the ground
            sound(SogiitaSounds.GROUND, 2, 1.06f);
        }
        if (actionTicks >= CHOP_LEN) {
            endOrChain(18);
        }
    }

    // The uppercut launches it; he jumps after it, a heavy hook in the air, then the slam

    private void startUppercut() {
        getNavigation().stop();
        upperCd = Math.round(85 * cdScale());
        setAction(ACT_UPPERCUT, 0);
        brushSound(1.1f);
    }

    private void tickUppercut(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < UPPER_HIT) {
            faceTowards(t, 40);
            if (actionTicks == 2 && distanceTo(t) > 2.3) {
                lunge(t, 0.5);
            }
        }
        if (actionTicks == UPPER_HIT) {
            Vec3d f = forward();
            LivingEntity launched = null;
            List<LivingEntity> hits = strikeArea(3.2, 0.4, 2.6, 8f, false);
            for (LivingEntity e : hits) {
                push(e, f.x * 0.12, 1.25, f.z * 0.12);
                e.fallDistance = 0;
                if (e == t || launched == null) {
                    launched = e;
                }
            }
            fx(SogiitaEffects.UPPERCUT, hits.isEmpty() ? reachPoint(1.4) : hitPoint(hits.get(0)), new Vec3d(f.x * 0.3, 1, f.z * 0.3));
            blowSound(!hits.isEmpty(), 1.12f);   // (he leaps in that sound: the next brush comes at once)
            if (launched != null) {
                airTarget = launched;
                setVelocity(0, 1.15, 0);
                velocityDirty = true;
                fx(SogiitaEffects.JUMP, getPos(), UP);
            }
        }
        if (actionTicks >= UPPER_LEN) {
            if (airTarget != null && airTarget.isAlive()) {
                setAction(ACT_AIR_COMBO, 0);
                sound(SogiitaSounds.BRUSH, 0.8f, 1.15f);
            } else {
                endMove(18);
            }
        }
    }

    /** In the air beside it (dist blocks away on his side), facing it. */
    private void followInAir(LivingEntity a, double dist) {
        Vec3d to = getPos().subtract(a.getPos());
        Vec3d h = new Vec3d(to.x, 0, to.z);
        h = h.lengthSquared() < 1e-4 ? forward().multiply(-1) : h.normalize();
        Vec3d want = a.getPos().add(h.multiply(dist + a.getWidth() * 0.5));
        Vec3d v = want.subtract(getPos()).multiply(0.55);
        if (v.lengthSquared() > 1.6 * 1.6) {
            v = v.normalize().multiply(1.6);
        }
        setVelocity(v);
        velocityDirty = true;
        faceTowards(a, 60);
    }

    private void tickAirHook(ServerWorld w) {
        LivingEntity a = airTarget;
        if (a == null || !a.isAlive() || squaredDistanceTo(a) > 10 * 10) {
            endMove(16);
            return;
        }
        if (actionTicks == 1) {
            setNoGravity(true);
        }
        followInAir(a, 1.3);
        if (actionTicks == AIR_HIT) {
            a.timeUntilRegen = 0;
            Vec3d f = forward(), left = new Vec3d(f.z, 0, -f.x);
            boolean hit = strike(a, 8f);
            if (hit) {
                push(a, left.x * 0.3, 0.3, left.z * 0.3);   // it stays up for the slam
            }
            a.fallDistance = 0;
            fx(SogiitaEffects.AIR_HOOK, hitPoint(a), left.multiply(0.92).add(f.multiply(0.4)));
            blowSound(hit, 1.04f);
        }
        if (actionTicks >= AIR_LEN) {
            setAction(ACT_SLAM, 0);
            sound(SogiitaSounds.BRUSH, 0.8f, 0.95f);
        }
    }

    private void tickSlam(ServerWorld w) {
        LivingEntity a = airTarget;
        if (actionTicks <= SLAM_HIT && a != null && a.isAlive()) {
            followInAir(a, 1.1);
        }
        if (actionTicks == SLAM_HIT && a != null && a.isAlive()) {
            a.timeUntilRegen = 0;
            boolean hit = strike(a, 10f);
            if (hit) {
                push(a, 0, -2.3, 0);
                slamVictim = a;
                slamWatch = 30;
            }
            fx(SogiitaEffects.SLAM, hitPoint(a), new Vec3d(forward().x * 0.25, -1, forward().z * 0.25));
            blowSound(hit, 0.92f);
        }
        if (actionTicks == SLAM_HIT + 3) {
            setNoGravity(false);
            setVelocity(0, -1.1, 0);
            velocityDirty = true;
        }
        if (actionTicks >= SLAM_LEN) {
            endMove(22);
        }
    }

    /** What he slammed down hits the ground: a ring of smoke there. */
    private void tickSlamVictim(ServerWorld w) {
        LivingEntity v = slamVictim;
        if (v == null) {
            return;
        }
        if (!v.isAlive()) {
            slamVictim = null;
            return;
        }
        if (v.isOnGround() || v.isTouchingWater() || --slamWatch <= 0) {
            slamVictim = null;
            Vec3d p = v.getPos();
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(p, p).expand(2.6, 1.5, 2.6), this::canHurt)) {
                e.timeUntilRegen = 0;
                if (strike(e, 4f)) {
                    push(e, 0, 0.35, 0);
                }
            }
            SogiitaEffects.send(this, SogiitaEffects.LANDS, nextColor(), p, UP);
            soundAt(p, SogiitaSounds.GROUND, 0.5f, 1.25f);
        }
    }

    // The Super Sugoi Punch: charged (his eyes red, light gathering in his fist), then a great beam of light

    private void startCharge(int len) {
        getNavigation().stop();
        superCd = Math.round(170 * cdScale());
        setAction(ACT_CHARGE, len);
    }

    private void tickCharge(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null) {
            faceTowards(t, isPhase2() ? 10 : 6);
        }
        if (actionTicks == Math.round(getArg() / 6f)) {   // his foot strikes the ground (SogiitaLight.Charge): it ends with the blow
            playSound(SogiitaSounds.charge(getArg()), 1.5f, 1);
        }
        if (actionTicks >= getArg()) {
            startSuper(false);
        }
    }

    private void startSuper(boolean opening) {
        getNavigation().stop();
        LivingEntity t = getTarget();
        Vec3d eye = getPos().add(0, 1.35, 0);
        Vec3d dir = forward();
        if (t != null) {
            faceTowards(t, 180);
            Vec3d to = t.getPos().add(0, t.getHeight() * 0.5, 0).subtract(eye);
            if (to.lengthSquared() > 1e-4) {
                dir = to.normalize();
                double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
                double maxY = Math.tan(Math.toRadians(35)) * h;   // within 35 degrees up or down
                if (Math.abs(dir.y) > maxY && h > 1e-3) {
                    dir = new Vec3d(dir.x, Math.signum(dir.y) * maxY, dir.z).normalize();
                }
            }
        }
        superFrom = eye.add(dir.multiply(BEAM_FROM));
        superDir = dir;
        // the beam stops at a wall
        BlockHitResult hr = getWorld().raycast(new RaycastContext(superFrom, superFrom.add(dir.multiply(BEAM_RANGE)),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
        superReach = hr.getType() == HitResult.Type.MISS ? BEAM_RANGE : hr.getPos().distanceTo(superFrom);
        dataTracker.set(BEAM, new Vector3f((float) (dir.x * superReach), (float) (dir.y * superReach), (float) (dir.z * superReach)));
        setAction(ACT_SUPER, opening ? 1 : 0);
        if (getWorld() instanceof ServerWorld w) {
            shout(w, "super");
            playSound(SogiitaSounds.SUPER, 4, 1);
        }
    }

    private void tickSuper(ServerWorld w) {
        if (actionTicks >= 2 && actionTicks <= 12) {
            double len = Math.min(superReach, beamHead(actionTicks / 20.0 - BEAM_START));   // it grows as on the clients
            Vec3d a = superFrom, b = superFrom.add(superDir.multiply(len));
            float dmg = getArg() == 1 ? 12f : 16f;
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(a, b).expand(2.0), this::canHurt)) {
                if (hitOnce.contains(e.getUuid())) {
                    continue;
                }
                Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
                if (distToSegment(c, a, b) > 1.1 + e.getWidth() * 0.5) {
                    continue;
                }
                hitOnce.add(e.getUuid());
                e.timeUntilRegen = 0;
                if (strike(e, dmg)) {
                    push(e, superDir.x * 2.2, 0.5 + Math.max(0, superDir.y), superDir.z * 2.2);
                }
            }
            if (superReach < BEAM_RANGE && actionTicks == MathHelper.ceil((BEAM_START + beamTime(superReach)) * 20)) {   // it strikes a wall
                Vec3d end = superFrom.add(superDir.multiply(superReach));
                soundAt(end, SogiitaSounds.GROUND, 1.5f, 1.12f);
            }
        }
        if (actionTicks >= SUPER_LEN) {
            endMove(getMode() == MODE_GREET ? 0 : 28);
        }
    }

    private static double distToSegment(Vec3d p, Vec3d a, Vec3d b) {
        Vec3d ab = b.subtract(a);
        double l2 = ab.lengthSquared();
        double k = l2 < 1e-9 ? 0 : MathHelper.clamp(p.subtract(a).dotProduct(ab) / l2, 0, 1);
        return p.distanceTo(a.add(ab.multiply(k)));
    }

    // He rushes in and lands one devastating straight

    private void startRush() {
        getNavigation().stop();
        rushCd = Math.round(110 * cdScale());
        setAction(ACT_RUSH, 0);
        sound(SogiitaSounds.RUSH, 1.5f, 1);
    }

    private void tickDashStrike(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks <= RUSH_HIT) {
            faceTowards(t, 40);
            if (actionTicks < RUSH_HIT - 1 && distanceTo(t) > 2.3) {
                lunge(t, 0.85);
            }
        }
        if (actionTicks == RUSH_HIT) {
            Vec3d f = forward();
            List<LivingEntity> hits = strikeArea(3.4, 0.35, 2.6, 14f, false);
            for (LivingEntity e : hits) {
                push(e, f.x * 2.0, 0.45, f.z * 2.0);
            }
            fx(SogiitaEffects.RUSH, hits.isEmpty() ? reachPoint(1.8) : hitPoint(hits.get(0)), f);
            blowSound(!hits.isEmpty(), 0.88f);
            sound(SogiitaSounds.GROUND, 0.5f, 1.2f);   // its smoke tears the ground up
        }
        if (actionTicks >= RUSH_LEN) {
            endMove(20);
        }
    }

    // A ring of smoke out of the ground, growing around him

    private void startRing() {
        getNavigation().stop();
        ringCd = Math.round(130 * cdScale());
        setAction(ACT_RING, 0);
        brushSound(0.85f);
    }

    private void tickRing(ServerWorld w) {
        if (actionTicks == RING_HIT) {
            sound(SogiitaSounds.GROUND, 2, 0.92f);
            fx(SogiitaEffects.RING, getPos(), forward());
        }
        if (actionTicks >= RING_HIT && actionTicks <= RING_HIT + 12) {
            double r = 1.5 + (actionTicks - RING_HIT) * 0.65;   // as fast as its smoke (SogiitaFx)
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(r + 1, 2.2, r + 1), this::canHurt)) {
                if (hitOnce.contains(e.getUuid())) {
                    continue;
                }
                double dx = e.getX() - getX(), dz = e.getZ() - getZ(), h = Math.sqrt(dx * dx + dz * dz);
                if (h < r - 1.3 || h > r + 0.7 || Math.abs(e.getY() - getY()) > 2.2) {
                    continue;
                }
                hitOnce.add(e.getUuid());
                if (strike(e, 8f)) {
                    double k = h < 1e-3 ? 0 : 1 / h;
                    push(e, dx * k, 0.45, dz * k);
                }
            }
        }
        if (actionTicks >= RING_LEN) {
            endMove(20);
        }
    }

    // A dive from the sky: an air jump high above it, then down on it

    private void startDive() {
        getNavigation().stop();
        diveCd = Math.round(150 * cdScale());
        setAction(ACT_DIVE, 0);
        setVelocity(0, 1.3, 0);
        velocityDirty = true;
        fx(SogiitaEffects.JUMP, getPos(), UP);
        sound(SogiitaSounds.JUMP, 1.5f, 0.95f);
    }

    private void tickDive(ServerWorld w, @Nullable LivingEntity t) {
        if (actionTicks == 2) {
            setNoGravity(true);
        }
        if (actionTicks < DIVE_HANG) {
            Vec3d goal = (t != null ? t.getPos() : getPos()).add(0, 7, 0);
            Vec3d v = goal.subtract(getPos()).multiply(0.3);
            if (v.lengthSquared() > 1.3 * 1.3) {
                v = v.normalize().multiply(1.3);
            }
            setVelocity(v);
            velocityDirty = true;
            if (t != null) {
                faceTowards(t, 30);
            }
        } else if (actionTicks < DIVE_GO) {
            setVelocity(Vec3d.ZERO);
            velocityDirty = true;
            if (t != null) {
                faceTowards(t, 30);
            }
            if (actionTicks == DIVE_GO - 1) {
                brushSound(0.9f);
            }
        } else {
            if (actionTicks == DIVE_GO) {
                diveTo = t != null ? t.getPos() : getPos().add(0, -8, 0);
            }
            Vec3d dir = diveTo.subtract(getPos());
            if (dir.lengthSquared() < 1.2 * 1.2 || isOnGround() || horizontalCollision && actionTicks > DIVE_GO + 1 ||
                    actionTicks >= DIVE_LEN) {
                diveImpact(w);
                int pause = Math.round(24 * cdScale());
                endMove(24);
                if (w.raycast(new RaycastContext(getPos().add(0, 0.2, 0), getPos().add(0, -2, 0), RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, this)).getType() != HitResult.Type.MISS) {
                    setAction(ACT_LAND, Math.min(22, pause));   // his fist stays on the ground a moment, all along that pause
                }
                return;
            }
            setVelocity(dir.normalize().multiply(1.7));
            velocityDirty = true;
        }
    }

    private void tickLand() {
        getNavigation().stop();
        if (actionTicks >= getArg()) {
            int left = globalCd;
            endMove(0);
            globalCd = left;
        }
    }

    private void diveImpact(ServerWorld w) {
        setNoGravity(false);
        Vec3d p = getPos();
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(3.8, 2.5, 3.8), this::canHurt)) {
            double dx = e.getX() - p.x, dz = e.getZ() - p.z, h = Math.sqrt(dx * dx + dz * dz);
            if (h > 3.8) {
                continue;
            }
            e.timeUntilRegen = 0;
            if (strike(e, 12f)) {
                double k = h < 1e-3 ? 0 : 1 / h;
                push(e, dx * k * 1.3, 0.6, dz * k * 1.3);
            }
        }
        BlockHitResult ground = w.raycast(new RaycastContext(p.add(0, 0.2, 0), p.add(0, -2, 0), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, this));
        Vec3d f = forward();
        fx(SogiitaEffects.DIVE, (ground.getType() == HitResult.Type.MISS ? p : ground.getPos()).add(f.multiply(0.45)), f);   // under his fist
        sound(SogiitaSounds.GROUND, 2.5f, 0.94f);
    }

    // Blinks: he vanishes in a puff of smoke and appears behind it (or at its side), then strikes

    private boolean startBlinkBehind(LivingEntity t, byte next) {
        if (!(getWorld() instanceof ServerWorld w)) {
            return false;
        }
        Vec3d spot = findBlinkSpot(w, t);
        if (spot == null) {
            return false;
        }
        startBlinkTo(spot, next);
        return true;
    }

    private void startBlinkTo(Vec3d spot, byte next) {
        getNavigation().stop();
        blinkTo = spot;
        blinkNext = next;
        blinkCd = Math.round(24 * cdScale());
        setAction(ACT_BLINK, 0);
        dataTracker.set(VANISHED, true);
        fx(SogiitaEffects.VANISH, getPos(), UP);
        sound(SogiitaSounds.VANISH, 1.5f, 1);
    }

    private void tickBlink(ServerWorld w, @Nullable LivingEntity t) {
        if (actionTicks == 2) {
            setVelocity(Vec3d.ZERO);
            requestTeleport(blinkTo.x, blinkTo.y, blinkTo.z);
            if (t != null) {
                faceTowards(t, 180);
            }
            fx(SogiitaEffects.APPEAR, blinkTo, UP);
            soundAt(blinkTo, SogiitaSounds.PUFF, 1.5f, 1);   // it says where he is
        }
        if (actionTicks == 3) {
            dataTracker.set(VANISHED, false);
        }
        if (actionTicks >= BLINK_LEN) {
            dataTracker.set(VANISHED, false);
            switch (blinkNext) {
                case ACT_SWEEP -> startSweep();
                case ACT_CHOP -> startChop();
                case ACT_UPPERCUT -> startUppercut();
                case ACT_PUNCH -> startPunch();
                default -> endMove(4);
            }
        }
    }

    /** Behind it (where it doesn't look), else at its side, else in front: a place to stand (or the air, if it flies). */
    @Nullable
    private Vec3d findBlinkSpot(ServerWorld w, LivingEntity t) {
        Vec3d look = Vec3d.fromPolar(0, t instanceof PlayerEntity ? t.getHeadYaw() : t.getBodyYaw());
        boolean air = !t.isOnGround();
        for (double a : new double[] { 180, 145, -145, 90, -90, 0 }) {
            Vec3d dir = look.rotateY((float) Math.toRadians(a));
            Vec3d ok = standAt(w, t.getPos().add(dir.multiply(2.1 + t.getWidth() * 0.5)), air ? 0 : 2);
            if (ok != null) {
                return ok;
            }
        }
        return null;
    }

    /** Near another entity (at its level, between min and max blocks, on his side first): a place to stand. */
    @Nullable
    private Vec3d findSpotNear(ServerWorld w, Entity p, double min, double max) {
        Vec3d to = getPos().subtract(p.getPos());
        double base = Math.atan2(to.z, to.x);
        for (int i = 0; i < 12; ++i) {
            double a = base + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * (Math.PI / 6);
            double r = min + random.nextDouble() * (max - min);
            Vec3d ok = standAt(w, p.getPos().add(Math.cos(a) * r, 0, Math.sin(a) * r), 3);
            if (ok != null) {
                return ok;
            }
        }
        return null;
    }

    /** A place to stand at p, or up to search blocks above or below (search 0: p itself, even in the air). */
    @Nullable
    private Vec3d standAt(ServerWorld w, Vec3d p, int search) {
        if (search == 0) {
            return w.isSpaceEmpty(this, getDimensions(getPose()).getBoxAt(p)) && w.getWorldBorder().contains(BlockPos.ofFloored(p))
                    ? p : null;
        }
        BlockPos base = BlockPos.ofFloored(p);
        for (int i = 0; i <= search * 2; ++i) {
            int oy = (i & 1) == 0 ? i / 2 : -(i + 1) / 2;
            BlockPos feet = base.up(oy), below = feet.down();
            if (w.getBlockState(below).getCollisionShape(w, below).isEmpty() || !w.getFluidState(feet).isEmpty() ||
                    !w.getWorldBorder().contains(feet)) {
                continue;
            }
            double top = below.getY() + w.getBlockState(below).getCollisionShape(w, below).getMax(net.minecraft.util.math.Direction.Axis.Y);
            Vec3d q = new Vec3d(p.x, Math.max(top, feet.getY()), p.z);
            if (w.isSpaceEmpty(this, getDimensions(getPose()).getBoxAt(q))) {
                return q;
            }
        }
        return null;
    }

    // The greeting: he points at him ("you look like you've got guts"), then charges at him

    private void startPoint() {
        getNavigation().stop();
        setAction(ACT_POINT, 0);
    }

    private void tickPoint(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null) {
            faceTowards(t, 20);
        }
        if (actionTicks == 4) {
            say(w, "greet");
            sound(SogiitaSounds.PUFF, 1.5f, 1.2f);
            fx(SogiitaEffects.POP, getPos().add(0, 2.3, 0), UP);
        }
        if (actionTicks >= POINT_LEN) {
            endMove(0);
        }
    }

    private void startDash() {
        getNavigation().stop();
        setAction(ACT_DASH, 0);
        sound(SogiitaSounds.RUSH, 1.5f, 0.95f);
    }

    private void tickDash(ServerWorld w, @Nullable LivingEntity t) {
        if (t == null) {
            endMove(0);
            return;
        }
        faceTowards(t, 30);
        lunge(t, 0.8);
        if (distanceTo(t) <= 3.4 || actionTicks >= DASH_LEN) {
            setVelocity(getVelocity().multiply(0.3, 1, 0.3));
            endMove(0);
        }
    }

    // Phase 2: a wall of rainbow smoke behind him, his fist raised; he heals completely

    private void startPhase() {
        cancelAction();
        setAction(ACT_PHASE, 0);
    }

    private void tickPhase(ServerWorld w, @Nullable LivingEntity t) {
        if (t != null && actionTicks < 10) {
            faceTowards(t, 30);
        }
        if (actionTicks == 1) {   // a leap back
            Vec3d f = forward();
            setVelocity(-f.x * 0.9, 0.45, -f.z * 0.9);
            velocityDirty = true;
        }
        if (actionTicks == 3) {
            brushSound(0.8f);
        }
        if (actionTicks == 10) {
            dataTracker.set(PHASE2, true);
            bossBar.setColor(BossBar.Color.RED);
            EntityAttributeInstance speed = getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
            if (speed != null && !speed.hasModifier(PHASE2_SPEED_ID)) {
                speed.addPersistentModifier(PHASE2_SPEED);
            }
            say(w, "phase2");
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(5), this::canHurt)) {
                Vec3d d = e.getPos().subtract(getPos());
                double h = Math.max(0.5, Math.sqrt(d.x * d.x + d.z * d.z));
                push(e, d.x / h * 1.2, 0.5, d.z / h * 1.2);
            }
        }
        if (actionTicks == 13) {   // the first column bursts (SogiitaFx.phase)
            playSound(SogiitaSounds.WALL, 3, 1);
        }
        if (actionTicks >= 12 && actionTicks <= 50) {
            heal((getMaxHealth() - getHealth()) / (51 - actionTicks));
        }
        if (actionTicks >= PHASE_LEN) {
            endMove(10);
        }
    }

    private void resetPhase() {
        dataTracker.set(PHASE2, false);
        bossBar.setColor(BossBar.Color.YELLOW);
        EntityAttributeInstance speed = getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(PHASE2_SPEED_ID);
        }
    }

    // Beaten: he kneels, laughs, and follows the one who beat him

    private void onKnockedOut(ServerWorld w) {
        if (getMode() != MODE_DUEL) {
            return;   // outside a duel he just gets back up
        }
        if (!isPhase2()) {
            if (getAction() != ACT_PHASE) {
                startPhase();
            }
        } else if (getAction() != ACT_KNEEL) {
            startKneel(w);
        }
    }

    private void startKneel(ServerWorld w) {
        cancelAction();
        setAction(ACT_KNEEL, 0);
        sound(SogiitaSounds.PUFF, 1.5f, 0.75f);
        fx(SogiitaEffects.FALL, getPos(), UP);
    }

    private void tickKneel(ServerWorld w) {
        getNavigation().stop();
        if (actionTicks == 20) {
            say(w, "defeat");
        }
        if (actionTicks == KNEEL_UP) {
            becomeFollower(w);
        }
        if (actionTicks >= KNEEL_LEN) {
            endMove(10);
        }
    }

    private void becomeFollower(ServerWorld w) {
        setMode(MODE_FOLLOW);
        ownerId = lastPlayerHit != null ? lastPlayerHit : duelId;
        duelId = null;
        setTarget(null);
        followTicks = 0;
        nextLeaveCheck = FOLLOW_MIN;
        leaving = false;
        resetPhase();
        bossBar.setVisible(false);
        fx(SogiitaEffects.FIVE, getPos(), UP);
        playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        sound(SogiitaSounds.FIVE, 1.5f, 1);
        if (w.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)) {   // what he found on his way, for the one who has guts
            dropStack(new ItemStack(AssemblyContent.SHADOW_METAL, 3 + random.nextInt(2)), 0.5f);
        }
    }

    /** A follower leaves: a farewell, a big explosion of smoke, a jump into the sky, gone. */
    private void startLeave(ServerWorld w) {
        cancelAction();
        leaving = false;
        setAction(ACT_LEAVE, 0);
        say(w, "leave");
    }

    private void tickLeave(ServerWorld w) {
        getNavigation().stop();
        PlayerEntity o = owner(w);
        if (o != null && actionTicks < 26) {
            faceTowards(o, 20);
        }
        if (actionTicks == 21) {
            brushSound(0.85f);
        }
        if (actionTicks == 26) {
            fx(SogiitaEffects.LEAVE, getPos(), UP);
            sound(SogiitaSounds.GROUND, 3, 1);
            sound(SogiitaSounds.JUMP, 2, 0.85f);
            setVelocity(0, 2.2, 0);
            velocityDirty = true;
        }
        if (actionTicks >= LEAVE_LEN) {
            SogiitaEffects.send(this, SogiitaEffects.GONE, nextColor(), getPos(), UP);
            sound(SogiitaSounds.PUFF, 3, 0.8f);   // up there
            discard();   // his place frees (remove)
        }
    }

    // ---- Damage: he can't be killed (except by the void or a command)

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (getWorld().isClient) {
            return false;
        }
        boolean bypass = source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypass) {
            byte a = getAction();
            if (a == ACT_PHASE || a == ACT_KNEEL || a == ACT_LEAVE || isVanished()) {
                return false;
            }
            Entity att = source.getAttacker();
            PlayerEntity p = att instanceof PlayerEntity pl ? pl : null;
            byte m = getMode();
            if (m == MODE_FOLLOW) {
                if (att != null && att.getUuid().equals(ownerId)) {
                    return false;  // his friend's blows
                }
                if (att instanceof LivingEntity l && getWorld() instanceof ServerWorld w && canFollowerAttack(l, owner(w))) {
                    setTarget(l);
                }
            } else if (m == MODE_DUEL) {
                if (p == null) {
                    amount *= 0.25f;   // the mobs barely scratch him
                }
            } else {
                if (p != null && m == MODE_ROAM && challengeable(p) && getWorld().getDifficulty() != Difficulty.PEACEFUL) {
                    startGreet(p);  // a player hits him: he greets him
                }
                amount *= p != null ? 0.5f : 0.25f;
            }
            if (p != null && m != MODE_FOLLOW) {
                lastPlayerHit = p.getUuid();
            }
        }
        allowDeath = bypass;
        try {
            return super.damage(source, amount);
        } finally {
            allowDeath = false;
        }
    }

    @Override
    public void setHealth(float health) {
        // at the end of his strength the boss doesn't die: a duel goes to phase 2, or ends (he follows his winner); a
        // follower can die (but his regeneration leaves only one enormous blow able to do it)
        if (health <= 0 && !allowDeath && getWorld() != null && !getWorld().isClient && getMode() != MODE_FOLLOW) {
            health = 1;
            knockedOut = true;
        }
        super.setHealth(health);
    }

    @Override
    public void onDeath(DamageSource source) {
        if (getMode() == MODE_FOLLOW && getWorld() instanceof ServerWorld w) {
            say(w, "death");
        }
        super.onDeath(source);
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        if (fallDistance > 2 && getAction() != ACT_DIVE && getAction() != ACT_LAND) {
            fx(SogiitaEffects.TOUCH, getPos(), UP);
        }
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if ((reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED) && getWorld() instanceof ServerWorld w) {
            UniqueState.get(w.getServer(), "sogiita").release(getUuid());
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
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    // ---- Saving (a duel isn't saved: he roams again)

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putByte("Mode", getMode() == MODE_FOLLOW ? MODE_FOLLOW : MODE_ROAM);
        if (ownerId != null) {
            nbt.putUuid("Owner", ownerId);
        }
        nbt.putInt("FollowTicks", followTicks);
        nbt.putInt("NextLeaveCheck", nextLeaveCheck);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        ownerId = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
        setMode(nbt.getByte("Mode") == MODE_FOLLOW && ownerId != null ? MODE_FOLLOW : MODE_ROAM);
        followTicks = nbt.getInt("FollowTicks");
        nextLeaveCheck = nbt.contains("NextLeaveCheck") ? nbt.getInt("NextLeaveCheck") : FOLLOW_MIN;
        setNoGravity(false);
        resetPhase();
        if (hasCustomName()) {
            bossBar.setName(getDisplayName());
        }
    }

}
