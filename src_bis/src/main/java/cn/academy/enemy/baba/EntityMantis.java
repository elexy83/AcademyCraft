package cn.academy.enemy.baba;

import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.assembly.AssemblyContent;
import cn.academy.assembly.PlanLoot;
import cn.academy.cyborg.CyborgPart;
import cn.academy.enemy.Gestures;
import cn.academy.entity.ACEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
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
import net.minecraft.entity.ai.control.MoveControl;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Type: Mantis (T:MT), Baba Yoshio's largest robot (not part of the original mod): the boss guarding the truck of his
 * hideout. A dark praying mantis a few meters tall: 500 health, a boss bar, attack patterns:
 * <ul>
 *     <li>combos of its white blades (three slashes in front of it; they don't go through walls)</li>
 *     <li>a grab: its forelegs close on its target, hold it, then throw it</li>
 *     <li>a slide charge on its flat padded feet, which leaves it stunned if it hits a wall</li>
 *     <li>volleys of homing missiles from the four ports of the pod on its back</li>
 *     <li>below half its health, a roar: it grows faster and Great Danes come out of the truck</li>
 * </ul>
 * It walks around what stands between it and its target, to a place from where its blades reach it (see MantisNavigation), or, if its target is up too
 * high for them, from where it sees it: its missiles follow one another faster then.
 * When it is destroyed, the rear door of the truck opens and Baba Yoshio appears inside (he is only spawned then, so
 * nothing can kill him before the Mantis is beaten).
 */
public class EntityMantis extends HostileEntity {

    public static final byte ACT_NONE = 0, ACT_SLASH = 1, ACT_GRAB = 2, ACT_HOLD = 3, ACT_THROW = 4, ACT_SLIDE_WINDUP = 5,
            ACT_SLIDE = 6, ACT_STUN = 7, ACT_VOLLEY = 8, ACT_ROAR = 9;
    /** Action lengths (ticks). */
    public static final int SLASH_LEN = 14, SLASH_HIT = 8, GRAB_LEN = 14, GRAB_HIT = 12, HOLD_LEN = 40, THROW_LEN = 10,
            WINDUP_LEN = 16, SLIDE_LEN = 30, STUN_LEN = 34, VOLLEY_START = 6, VOLLEY_STEP = 4, ROAR_LEN = 30;

    /** The current action in the low byte, a counter above (the screens see each slash of a combo start). */
    private static final TrackedData<Integer> ACTION =
            DataTracker.registerData(EntityMantis.class, TrackedDataHandlerRegistry.INTEGER);
    /** The blade of the current slash: 0 its right one, 1 its left one, 2 both. */
    private static final TrackedData<Byte> SIDE = DataTracker.registerData(EntityMantis.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Boolean> PHASE2 =
            DataTracker.registerData(EntityMantis.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final Identifier PHASE2_SPEED_ID = AcademyCraft.id("mantis_phase2");
    private static final EntityAttributeModifier PHASE2_SPEED =
            new EntityAttributeModifier(PHASE2_SPEED_ID, 0.3, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);

    private final ServerBossBar bossBar = (ServerBossBar) new ServerBossBar(Text.translatable("entity.academy.type_mantis"),
            BossBar.Color.RED, BossBar.Style.NOTCHED_10).setDarkenSky(false);

    /**
     * Its blades: how close it comes to strike, from how far it strikes (at most, when something keeps it from coming closer), how high. No one is beside
     * them under its body.
     */
    static final double CLOSE = 4.4, STRIKE = 4.8, STRIKE_FAR = 5.9, STRIKE_HIGH = 3.5, UNDER = 1.6;
    /** How far its missiles go, and the pause between its volleys (ticks; shorter when its target is up where its blades don't reach). */
    private static final int VOLLEY_FAR = 32, VOLLEY_PAUSE = 150, VOLLEY_PAUSE_HIGH = 70;

    private int actionTicks, actionSeq, slashCount, globalCooldown, grabCooldown, slideCooldown, volleyCooldown, repath, idleTicks;
    /** Nothing stands between it and its target; its missiles can rise from where it is, on a target up high. */
    private boolean direct, open;
    /** Where its target was when it chose a way around what stands between them, the place where this way leads (null: as near as it can). */
    @Nullable
    private Vec3d around, place;
    private Vec3d slideDir = Vec3d.ZERO, slideFrom = Vec3d.ZERO;
    private final Set<UUID> slideHits = new HashSet<>();
    @Nullable
    private LivingEntity grabbed;
    /**
     * The center of its yard (it goes back there), the rear door of the truck (opened at its death), where Baba Yoshio
     * appears in the truck when it is destroyed (not before: nothing can kill him before the Mantis is beaten).
     */
    @Nullable
    private BlockPos home, truckDoor, babaSpot;

    // Client animation (see MantisRender): the pose's parameters, eased toward the current action's every tick
    public static final int A_RAISE_R = 0, A_RAISE_L = 1, A_SWING_R = 2, A_SWING_L = 3, A_GRAB = 4, A_SLIDE = 5, A_POD = 6,
            A_LIFT = 7, A_SHAKE = 8, A_COUNT = 9;
    private static final float[] EASE = { 0.55f, 0.55f, 0.6f, 0.6f, 0.5f, 0.25f, 0.3f, 0.25f, 0.3f };
    public final float[] anim = new float[A_COUNT], prevAnim = new float[A_COUNT];
    private final float[] goal = new float[A_COUNT];
    public byte clientAction;
    public int clientActionTicks;
    private int clientActionId;

    public EntityMantis(EntityType<? extends EntityMantis> type, World world) {
        super(type, world);
        experiencePoints = 200;
        // a heavy body: it turns slowly when it walks, in wide arcs
        moveControl = new MoveControl(this) {
            @Override
            protected float wrapDegrees(float from, float to, float max) {
                return super.wrapDegrees(from, to, Math.min(max, isPhase2() ? 10 : 7));
            }
        };
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 500)
                .add(EntityAttributes.GENERIC_ARMOR, 12)
                .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 6)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.26)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 9)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.5);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ACTION, (int) ACT_NONE);
        builder.add(SIDE, (byte) 0);
        builder.add(PHASE2, false);
    }

    @Override
    protected void initGoals() {
        // its allies (the wild Great Danes, Baba) can't hurt it (see damage): it fights back against anything else
        targetSelector.add(1, new RevengeGoal(this));
        // (Baba has cameras: it still looks for them 20 seconds after they hid)
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 5, true, false,
                e -> getWorld().getDifficulty() != Difficulty.PEACEFUL && nearHome(e, 36)).setMaxTimeWithoutVisibility(400));
        // the players' Great Danes, security robots and other pets, and the mobs they control
        targetSelector.add(3, new ActiveTargetGoal<>(this, net.minecraft.entity.mob.MobEntity.class, 5, true, false,
                e -> (e instanceof TameableEntity t && t.isTamed() ||
                        cn.academy.ability.vanilla.mentalout.MentalOutHelper.controller(e) != null) && nearHome(e, 36)));
    }

    @Override
    protected EntityNavigation createNavigation(World world) {
        return new MantisNavigation(this, world);
    }

    /** Sets where it guards (by the hideout's structure): its yard, the truck's door, Baba's place in the truck. */
    public void setHome(BlockPos home, BlockPos truckDoor, BlockPos babaSpot) {
        this.home = home.toImmutable();
        this.truckDoor = truckDoor.toImmutable();
        this.babaSpot = babaSpot.toImmutable();
    }

    private boolean nearHome(Entity e, double r) {
        return home == null || e.squaredDistanceTo(Vec3d.ofBottomCenter(home)) <= r * r;
    }

    public byte getAction() {
        return (byte) (dataTracker.get(ACTION) & 0xFF);
    }

    public byte getSide() {
        return dataTracker.get(SIDE);
    }

    public boolean isPhase2() {
        return dataTracker.get(PHASE2);
    }

    private void setAction(byte action) {
        actionSeq = (actionSeq + 1) & 0xFFFFFF;
        dataTracker.set(ACTION, actionSeq << 8 | (action & 0xFF));
        actionTicks = 0;
    }

    /**
     * What it begins on its feet is told at once (Gestures): its blades are where they are heard. Its slide and what ends it
     * wait: the screens show its body a little behind where it is.
     */
    private void tellAction() {
        byte a = getAction();
        if (a != ACT_NONE && a != ACT_SLIDE && a != ACT_STUN) {
            Gestures.tell(this, ACTION, SIDE);
        }
    }

    private float cooldownScale() {
        return isPhase2() ? 0.65f : 1f;
    }

    private Vec3d forward() {
        return Vec3d.fromPolar(0, getBodyYaw());
    }

    /** Turns its whole body toward a point, at most maxDeg degrees this tick. */
    private void turnTo(Vec3d p, float maxDeg) {
        double dx = p.x - getX(), dz = p.z - getZ();
        if (dx * dx + dz * dz < 1e-4) {
            return;
        }
        float want = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90;
        float yaw = getBodyYaw() + MathHelper.clamp(MathHelper.wrapDegrees(want - getBodyYaw()), -maxDeg, maxDeg);
        setBodyYaw(yaw);
        setYaw(yaw);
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
        poseGoal(clientAction, clientActionTicks + 1, getSide());
        for (int i = 0; i < A_COUNT; ++i) {
            prevAnim[i] = anim[i];
            anim[i] += (goal[i] - anim[i]) * EASE[i];
        }
        if (clientAction == ACT_SLIDE && age % 2 == 0) {
            Vec3d f = forward();
            for (int s = -1; s <= 1; s += 2) {
                Vec3d p = getPos().add(f.z * 1.5 * s, 0.1, -f.x * 1.5 * s);
                getWorld().addParticle(ParticleTypes.CRIT, p.x, p.y, p.z, 0, 0.1, 0);
            }
        }
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /**
     * The pose the current action wants, t ticks into it (a tick ahead: the easing lags): a slash winds up (the blade
     * raised and drawn back), strikes fast with an overshoot, then recovers slowly; a grab reaches with both forelegs
     * then closes them; a throw flings them up; the slide lowers the body; the volley aims the pod; the roar raises
     * the forelegs and the body.
     */
    private void poseGoal(byte a, float t, byte side) {
        java.util.Arrays.fill(goal, 0);
        switch (a) {
            case ACT_SLASH -> {
                float raise = smooth(t / 6) * (1 - smooth((t - 7) / 2)) + 0.15f * smooth((t - 8) / 2) * (1 - smooth((t - 11) / 3));
                float swing = smooth((t - 6.5f) / 2) * (1 + 0.15f * (1 - smooth((t - 9) / 2))) * (1 - smooth((t - 10) / 4));
                if (side == 0 || side == 2) {
                    goal[A_RAISE_R] = raise;
                    goal[A_SWING_R] = swing;
                }
                if (side == 1 || side == 2) {
                    goal[A_RAISE_L] = raise;
                    goal[A_SWING_L] = swing;
                }
                goal[A_LIFT] = 0.25f * raise - 0.2f * swing;
            }
            case ACT_GRAB -> {
                float reach = smooth(t / 9) * 0.75f;
                goal[A_GRAB] = smooth((t - 9) / 3);
                goal[A_RAISE_R] = goal[A_RAISE_L] = reach * (1 - goal[A_GRAB]);
                goal[A_LIFT] = -0.3f * reach;
            }
            case ACT_HOLD -> {
                goal[A_GRAB] = 1;
                goal[A_RAISE_R] = goal[A_RAISE_L] = 0.3f + 0.06f * MathHelper.sin(t * 0.5f);
                goal[A_LIFT] = 0.2f;
            }
            case ACT_THROW -> {
                goal[A_GRAB] = 1 - smooth((t - 1) / 2);
                goal[A_RAISE_R] = goal[A_RAISE_L] = smooth(t / 2.5f) * (1 - smooth((t - 5) / 5));
                goal[A_LIFT] = 0.5f * goal[A_RAISE_R];
            }
            case ACT_SLIDE_WINDUP -> {
                goal[A_SLIDE] = smooth(t / WINDUP_LEN);
                goal[A_SHAKE] = 0.4f * goal[A_SLIDE];
            }
            case ACT_SLIDE -> goal[A_SLIDE] = 1;
            case ACT_STUN -> {
                goal[A_SLIDE] = 0.6f * (1 - smooth(t / STUN_LEN));
                goal[A_SHAKE] = Math.max(0, 1 - t / STUN_LEN);
            }
            case ACT_VOLLEY -> {
                float u = Math.max(0, t - VOLLEY_START);
                goal[A_POD] = -0.45f * smooth(t / VOLLEY_START) - 0.12f * Math.max(0, 1 - (u % VOLLEY_STEP) / 2);
                goal[A_LIFT] = 0.15f;
            }
            case ACT_ROAR -> {
                float k = smooth(t / 6) * (1 - smooth((t - ROAR_LEN + 6) / 6));
                goal[A_RAISE_R] = goal[A_RAISE_L] = k;
                goal[A_LIFT] = k;
                goal[A_SHAKE] = 0.5f * k;
            }
            default -> {
            }
        }
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        bossBar.setPercent(getHealth() / getMaxHealth());
        if (globalCooldown > 0) {
            --globalCooldown;
        }
        if (grabCooldown > 0) {
            --grabCooldown;
        }
        if (slideCooldown > 0) {
            --slideCooldown;
        }
        if (volleyCooldown > 0) {
            --volleyCooldown;
        }
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || t instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()) ||
                !nearHome(t, 40))) {
            setTarget(null);
            t = null;
        }
        int doing = actionSeq;
        // phase 2: below half its health, once
        if (!isPhase2() && getHealth() <= getMaxHealth() / 2 && getAction() == ACT_NONE) {
            startRoar();
        }
        // its head follows its target (synced: the renderer turns its neck and head)
        if (t != null && getAction() != ACT_HOLD) {
            getLookControl().lookAt(t, 8, 8);
        }
        if (actionSeq == doing) {   // (a roar just begun counts from the next tick on, like its other actions)
            ++actionTicks;
            tickAction(t);
        }
        if (actionSeq != doing) {
            tellAction();
        }
    }

    private void tickAction(@Nullable LivingEntity t) {
        switch (getAction()) {
            case ACT_SLASH -> tickSlash(t);
            case ACT_GRAB -> tickGrab(t);
            case ACT_HOLD -> tickHold();
            case ACT_THROW -> tickThrow();
            case ACT_SLIDE_WINDUP -> tickWindup(t);
            case ACT_SLIDE -> tickSlide();
            case ACT_STUN -> {
                if (actionTicks >= STUN_LEN) {
                    endAction(20);
                }
            }
            case ACT_VOLLEY -> tickVolley(t);
            case ACT_ROAR -> tickRoar(t);
            default -> tickIdle(t);
        }
    }

    private void endAction(int pause) {
        setAction(ACT_NONE);
        globalCooldown = Math.round(pause * cooldownScale());
        repath = 0;
    }

    /** No action: it approaches its target (or goes back to its yard), turns toward it and picks an attack. */
    private void tickIdle(@Nullable LivingEntity t) {
        if (t == null) {
            ++idleTicks;
            if (idleTicks > 200 && age % 20 == 0 && getHealth() < getMaxHealth()) {
                heal(2);
            }
            if (home != null && squaredDistanceTo(Vec3d.ofBottomCenter(home)) > 8 * 8 && --repath <= 0) {
                repath = 20;
                getNavigation().startMovingTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.9);
            }
            return;
        }
        idleTicks = 0;
        double d = distanceTo(t);
        Vec3d to = t.getPos().subtract(getPos());
        boolean sees = getVisibilityCache().canSee(t), high = to.y > STRIKE_HIGH, think = --repath <= 0;
        if (think) {
            repath = 10;
            direct = sees && canGoStraight(t.getPos(), CLOSE);
            open = high && sees && canLaunch(getPos(), t);
        }
        // as near as it can be: it strikes from further
        boolean there = !direct && getNavigation().isIdle() && around != null && t.squaredDistanceTo(around) < 1 && (place == null || squaredDistanceTo(place) < 1);
        boolean near = sees && !high && d <= (there ? STRIKE_FAR : STRIKE);
        if (near && (d <= CLOSE || !direct) || high && open && sees && d < VOLLEY_FAR - 4) {
            getNavigation().stop();
        } else if (think && direct) {
            getNavigation().startMovingTo(t, 1.0);
        } else if (think) {
            goAround(t, sees);
        }
        if (direct || getNavigation().isIdle()) {   // (else it looks where it goes)
            turnTo(t.getPos(), isPhase2() ? 9 : 6);
        }
        if (globalCooldown > 0 || !sees) {
            return;
        }
        double facing = (to.x * forward().x + to.z * forward().z) / Math.max(1e-3, to.horizontalLength());
        if (near && (facing > 0.6 || to.horizontalLength() < UNDER)) {
            if (d <= 4.6 && grabCooldown <= 0 && random.nextInt(3) == 0) {
                startGrab();
            } else {
                startSlash();
            }
        } else if (!high && d >= 7 && d <= 24 && slideCooldown <= 0 && random.nextInt(2) == 0 && facing > 0.85) {
            startWindup();
        } else if (!near && (high ? open || getNavigation().isIdle() : d >= 6 || !direct) && d <= VOLLEY_FAR &&
                volleyCooldown <= (high ? (VOLLEY_PAUSE - VOLLEY_PAUSE_HIGH) * cooldownScale() : 0)) {
            startVolley();
        }
    }

    // ---- Among the containers

    /** It also bends down to look: under the trailer, into the open container. */
    @Override
    public boolean canSee(Entity e) {
        return super.canSee(e) || e.getWorld() == getWorld() && seesFrom(getPos(), 1.3, e);
    }

    private boolean seesFrom(Vec3d feet, double high, Entity e) {
        return nothingBetween(feet.add(0, high, 0), e.getPos().add(0, e.getHeight() * 0.6, 0));
    }

    /** Whether its missiles can rise from a place: nothing over it, nor behind it when it faces its target. */
    private boolean canLaunch(Vec3d feet, Entity e) {
        Vec3d pod = feet.add(0, 2.7, 0), back = feet.subtract(e.getPos()).multiply(1, 0, 1).normalize().multiply(3);
        return nothingBetween(pod, pod.add(0, 6, 0)) && nothingBetween(pod, pod.add(back.x, 5, back.z));
    }

    private boolean nothingBetween(Vec3d a, Vec3d b) {
        return getWorld().raycast(new RaycastContext(a, b, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Whether its whole body can go straight to so many blocks before a point: nothing in the way but what it steps on, no water or lava. */
    boolean canGoStraight(Vec3d to, double before) {
        Vec3d d = to.subtract(getPos());
        double l = d.horizontalLength();
        if (l > 24 || Math.abs(d.y) > 1.5) {
            return false;
        }
        Box body = getBoundingBox().withMinY(getY() + 1.55), feet = getBoundingBox().withMinY(getY() - 1).withMaxY(getY() + 1);
        int n = MathHelper.ceil(l - before);
        for (int i = 1; i <= n; ++i) {
            double k = (l - before) * i / n / l;
            Vec3d v = new Vec3d(d.x * k, 0, d.z * k);
            if (!getWorld().isSpaceEmpty(this, body.offset(v)) || getWorld().containsFluid(feet.offset(v))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Something stands between it and its target: it goes to a place near it from where its blades reach its target (around a corner, at an end of the
     * open container), or only its missiles (it is up on a pile), or as near as it can.
     */
    private void goAround(LivingEntity t, boolean sees) {
        if (around != null && t.squaredDistanceTo(around) < 1 && !getNavigation().isIdle()) {
            return;   // on its way
        }
        around = t.getPos();
        place = null;
        boolean high = t.getY() - getY() > STRIKE_HIGH;
        double far = high ? 20 : STRIKE_FAR - 0.3;
        List<Vec3d> places = new ArrayList<>();
        for (int x = MathHelper.ceil(t.getX() - far); x <= t.getX() + far; x += high ? 2 : 1) {
            for (int z = MathHelper.ceil(t.getZ() - far); z <= t.getZ() + far; z += high ? 2 : 1) {
                Vec3d p = new Vec3d(x, getY(), z);
                double d = p.subtract(t.getPos()).horizontalLength();
                if (d > (high ? 5 : 2) && d < far && (sees || squaredDistanceTo(p) > 1)) {   // (not where it is, if it sees nothing from there)
                    places.add(p);
                }
            }
        }
        places.sort(Comparator.comparingDouble(p -> p.distanceTo(getPos()) + (high ? 0 : 2 * Math.max(0, p.distanceTo(t.getPos()) - CLOSE))));
        int ways = 0;
        for (Vec3d p : places) {
            if (getWorld().isSpaceEmpty(this, getBoundingBox().offset(p.subtract(getPos()))) && (seesFrom(p, 1.3, t) || seesFrom(p, getStandingEyeHeight(), t)) &&
                    (!high || canLaunch(p, t))) {
                Path way = getNavigation().findPathTo(MantisNavigation.corner(p), 0);
                if (way != null && way.reachesTarget()) {
                    getNavigation().startMovingAlong(way, 1.0);
                    place = p;
                    return;
                }
                if (++ways == 3) {
                    break;
                }
            }
        }
        repath = 20;
        getNavigation().startMovingTo(t, 1.0);
    }

    // ---- Slashes

    private void startSlash() {
        slashCount = 0;
        dataTracker.set(SIDE, (byte) 0);
        setAction(ACT_SLASH);
        getNavigation().stop();
    }

    private void tickSlash(@Nullable LivingEntity t) {
        if (t != null) {
            turnTo(t.getPos(), 3);
        }
        if (actionTicks == SLASH_HIT) {
            boolean both = getSide() == 2;
            hitInFront(5.6, 0.55, both ? 12 : 9, both ? 1.1 : 0.8);
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f, 0.6f);
            playSound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.2f, 0.6f);
        }
        if (actionTicks >= SLASH_LEN) {
            ++slashCount;
            if (slashCount < 3 && t != null && distanceTo(t) < 6.5) {
                dataTracker.set(SIDE, (byte) (slashCount == 2 ? 2 : 1 - getSide()));
                setAction(ACT_SLASH);
            } else {
                endAction(25);
            }
        }
    }

    /** Hurts what stands in front of it: within reach, in a cone (cosine of its half angle). */
    private void hitInFront(double reach, double cos, float damage, double knock) {
        Vec3d f = forward();
        for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(reach),
                e -> e != this && e.isAlive() && !spares(e))) {
            Vec3d to = e.getPos().subtract(getPos());
            double h = Math.sqrt(to.x * to.x + to.z * to.z);
            if (h - e.getWidth() / 2 > reach || h > UNDER && (to.x * f.x + to.z * f.z) / h < cos || to.y > 4 || !getVisibilityCache().canSee(e)) {
                continue;   // (too far, beside it, or behind a wall)
            }
            if (e.damage(getDamageSources().mobAttack(this), damage)) {
                e.takeKnockback(knock, getX() - e.getX(), getZ() - e.getZ());
            }
        }
    }

    /** Whether its blows spare it: its allies, unless Mental Out turned them against it (Common Enemy). */
    private boolean spares(Entity e) {
        return isAlly(e) && !cn.academy.ability.vanilla.mentalout.MentalOutHelper.turnedAgainst(e, this);
    }

    /** Its allies: Baba and his wild Great Danes (not those a player controls with Mental Out). */
    static boolean isAlly(Entity e) {
        return cn.academy.ability.vanilla.mentalout.MentalOutHelper.controller(e) == null &&
                (e instanceof EntityMantis || e instanceof EntityBaba || e instanceof EntityGreatDane d && !d.isTamed());
    }

    // ---- Grab and throw

    private void startGrab() {
        setAction(ACT_GRAB);
        grabCooldown = Math.round(220 * cooldownScale());
        getNavigation().stop();
        playSound(SoundEvents.BLOCK_PISTON_EXTEND, 1.2f, 0.5f);
    }

    private Vec3d clawPoint() {
        return getPos().add(forward().multiply(3.0)).add(0, 1.5, 0);
    }

    private void tickGrab(@Nullable LivingEntity t) {
        if (actionTicks == GRAB_HIT && t != null) {
            Vec3d to = t.getPos().subtract(getPos());
            double h = Math.sqrt(to.x * to.x + to.z * to.z);
            Vec3d f = forward();
            if (h <= 4.6 + t.getWidth() / 2 && (h < 0.5 || (to.x * f.x + to.z * f.z) / h > 0.6) && to.y < 3.5 && getVisibilityCache().canSee(t) &&
                    getWorld().isSpaceEmpty(t, t.getBoundingBox().offset(clawPoint().subtract(t.getPos())))) {   // (there is room to lift it)
                grabbed = t;
                setAction(ACT_HOLD);
                playSound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.4f, 0.5f);
                return;
            }
        }
        if (actionTicks >= GRAB_LEN) {
            endAction(25);
        }
    }

    private void tickHold() {
        LivingEntity g = grabbed;
        if (g == null || !g.isAlive() || g.squaredDistanceTo(clawPoint()) > 6 * 6) {
            grabbed = null;
            endAction(20);
            return;
        }
        Vec3d c = clawPoint();
        holdAt(g, c);
        if (actionTicks % 10 == 0) {
            g.damage(getDamageSources().mobAttack(this), 2);
        }
        if (actionTicks >= HOLD_LEN) {
            setAction(ACT_THROW);
        }
    }

    private static void holdAt(LivingEntity g, Vec3d c) {
        g.setVelocity(Vec3d.ZERO);
        g.fallDistance = 0;
        if (g instanceof ServerPlayerEntity p) {
            p.networkHandler.requestTeleport(c.x, c.y, c.z, p.getYaw(), p.getPitch());
        } else {
            g.refreshPositionAfterTeleport(c.x, c.y, c.z);
        }
    }

    private void tickThrow() {
        if (actionTicks == 3 && grabbed != null) {
            LivingEntity g = grabbed;
            grabbed = null;
            Vec3d f = forward();
            g.damage(getDamageSources().mobAttack(this), 7);
            g.setVelocity(f.x * 1.7, 0.75, f.z * 1.7);
            g.velocityModified = true;
            playSound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.4f, 0.7f);
        }
        if (actionTicks >= THROW_LEN) {
            endAction(30);
        }
    }

    // ---- Slide charge

    private void startWindup() {
        setAction(ACT_SLIDE_WINDUP);
        slideCooldown = Math.round(170 * cooldownScale());
        getNavigation().stop();
        playSound(SoundEvents.BLOCK_PISTON_EXTEND, 1.5f, 0.4f);
    }

    private void tickWindup(@Nullable LivingEntity t) {
        if (t != null) {
            turnTo(t.getPos(), 4);
        }
        if (actionTicks >= WINDUP_LEN) {
            Vec3d f = forward();
            slideDir = new Vec3d(f.x, 0, f.z).normalize();
            slideFrom = getPos();
            slideHits.clear();
            setAction(ACT_SLIDE);
            playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 1.2f, 1.4f);
        }
    }

    private void tickSlide() {
        double speed = isPhase2() ? 1.25 : 1.0;
        setVelocity(slideDir.x * speed, getVelocity().y, slideDir.z * speed);
        velocityDirty = true;
        for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(0.6),
                e -> e != this && e.isAlive() && !spares(e) && !slideHits.contains(e.getUuid()))) {
            slideHits.add(e.getUuid());
            if (e.damage(getDamageSources().mobAttack(this), 12)) {
                e.setVelocity(slideDir.x * 2.0, 0.55, slideDir.z * 2.0);
                e.velocityModified = true;
            }
        }
        // a wall stops it (not one that it only brushes past)
        boolean stopped = horizontalCollision && getPos().subtract(slideFrom).dotProduct(slideDir) < speed / 2;
        slideFrom = getPos();
        if (actionTicks > 3 && stopped) {
            setVelocity(Vec3d.ZERO);
            setAction(ACT_STUN);
            playSound(SoundEvents.BLOCK_ANVIL_LAND, 1.5f, 0.5f);
            if (getWorld() instanceof ServerWorld w) {
                w.spawnParticles(ParticleTypes.EXPLOSION, getX() + slideDir.x * 2, getY() + 1.5, getZ() + slideDir.z * 2, 2,
                        0.5, 0.5, 0.5, 0);
            }
            return;
        }
        if (actionTicks >= SLIDE_LEN) {
            setVelocity(getVelocity().multiply(0.2, 1, 0.2));
            endAction(25);
        }
    }

    // ---- Missile volleys

    private void startVolley() {
        setAction(ACT_VOLLEY);
        volleyCooldown = Math.round(VOLLEY_PAUSE * cooldownScale());
        getNavigation().stop();
    }

    private void tickVolley(@Nullable LivingEntity t) {
        if (t != null) {
            turnTo(t.getPos(), 3);
        }
        int count = isPhase2() ? 8 : 4;
        int k = actionTicks - VOLLEY_START;
        if (k >= 0 && k % VOLLEY_STEP == 0 && k / VOLLEY_STEP < count && t != null) {
            fireMissile(t, k / VOLLEY_STEP);
        }
        if (actionTicks >= VOLLEY_START + VOLLEY_STEP * count + 8) {
            endAction(30);
        }
    }

    /** A missile out of one of the four ports of the pod on its back (they face back and down). */
    private void fireMissile(LivingEntity t, int n) {
        float yaw = getBodyYaw() * MathHelper.RADIANS_PER_DEGREE;
        double c = MathHelper.cos(yaw), s = MathHelper.sin(yaw);
        double lx = (n % 2 == 0 ? -0.1 : 0.1), ly = 2.68 + ((n / 2) % 2 == 0 ? -0.07 : 0.07), lz = 0.05;
        // model space (+z forward, +x its left) to the world
        double wx = lx * c - lz * s, wz = lx * s + lz * c;
        Vec3d from = getPos().add(wx, ly, wz);
        Vec3d f = forward();
        EntityMantisMissile m = new EntityMantisMissile(getWorld(), this, t);
        m.setPosition(from);
        m.setVelocity(-f.x * 0.35 + (random.nextDouble() - 0.5) * 0.3, 0.75, -f.z * 0.35 + (random.nextDouble() - 0.5) * 0.3);
        getWorld().spawnEntity(m);
        playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.2f, 0.7f);
    }

    // ---- Phase 2

    private void startRoar() {
        setAction(ACT_ROAR);
        getNavigation().stop();
        if (grabbed != null) {
            grabbed = null;
        }
    }

    private void tickRoar(@Nullable LivingEntity t) {
        if (actionTicks == 5) {
            getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 2.5f, 0.6f);
            dataTracker.set(PHASE2, true);
            bossBar.setColor(BossBar.Color.PURPLE);
            EntityAttributeInstance speed = getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
            if (speed != null && !speed.hasModifier(PHASE2_SPEED_ID)) {
                speed.addPersistentModifier(PHASE2_SPEED);
            }
        }
        if (actionTicks == 15 && getWorld() instanceof ServerWorld w) {
            // Great Danes come out of the truck, by its rear door
            BlockPos at = truckDoor != null ? truckDoor : getBlockPos();
            Direction out = truckDoor == null || babaSpot == null ? Direction.WEST :
                    Direction.getFacing(truckDoor.getX() - babaSpot.getX(), 0, truckDoor.getZ() - babaSpot.getZ());
            Direction side = out.rotateYClockwise();
            for (int i = 0; i < 3; ++i) {
                EntityGreatDane dog = ACEntities.GREAT_DANE.create(w);
                if (dog == null) {
                    continue;
                }
                double far = 1.5 + i * 0.8, wide = (i - 1) * 1.2;
                double ox = truckDoor != null ? out.getOffsetX() * far + side.getOffsetX() * wide : (random.nextDouble() - 0.5) * 6;
                double oz = truckDoor != null ? out.getOffsetZ() * far + side.getOffsetZ() * wide : (random.nextDouble() - 0.5) * 6;
                dog.refreshPositionAndAngles(at.getX() + 0.5 + ox, at.getY(), at.getZ() + 0.5 + oz, random.nextFloat() * 360, 0);
                if (!w.isSpaceEmpty(dog)) {
                    dog.refreshPositionAndAngles(getX() + (random.nextDouble() - 0.5) * 4, getY(), getZ() + (random.nextDouble() - 0.5) * 4,
                            0, 0);
                }
                dog.initialize(w, w.getLocalDifficulty(dog.getBlockPos()), SpawnReason.MOB_SUMMONED, null);
                dog.setPersistent();
                if (t != null) {
                    dog.setTarget(t);
                }
                w.spawnEntity(dog);
                w.spawnParticles(ParticleTypes.CLOUD, dog.getX(), dog.getY() + 0.5, dog.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            }
        }
        if (actionTicks >= ROAR_LEN) {
            endAction(10);
        }
    }

    // ---- Damage, death

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.getAttacker() != null && spares(source.getAttacker())) {   // its allies, unless turned against it
            return false;
        }
        // stunned against a wall: an opening
        if (getAction() == ACT_STUN) {
            amount *= 1.5f;
        }
        return super.damage(source, amount);
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        grabbed = null;
        if (getWorld() instanceof ServerWorld w) {
            openTruck(w);
            if (babaSpot != null) {   // Baba Yoshio, in his command center
                EntityBaba baba = ACEntities.BABA.create(w);
                if (baba != null) {
                    baba.refreshPositionAndAngles(babaSpot.getX() + 0.5, babaSpot.getY(), babaSpot.getZ() + 0.5, random.nextFloat() * 360, 0);
                    baba.initialize(w, w.getLocalDifficulty(babaSpot), SpawnReason.EVENT, null);
                    baba.setPersistent();
                    w.spawnEntity(baba);
                }
                babaSpot = null;
            }
        }
    }

    /** Opens the rear door of the truck of the hideout. */
    private void openTruck(ServerWorld w) {
        BlockPos c = truckDoor != null ? truckDoor : home;
        if (c == null) {
            return;
        }
        boolean opened = false;
        for (BlockPos p : BlockPos.iterate(c.add(-3, -3, -3), c.add(3, 3, 3))) {
            BlockState s = w.getBlockState(p);
            if (s.isOf(BabaContent.TRUCK_DOOR)) {
                w.setBlockState(p, Blocks.AIR.getDefaultState(), 3);
                w.spawnParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.01);
                opened = true;
            }
        }
        if (opened) {
            w.playSound(null, c, SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.BLOCKS, 1.5f, 0.6f);
            w.playSound(null, c, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.5f, 0.7f);
            for (ServerPlayerEntity p : w.getPlayers(p -> p.squaredDistanceTo(Vec3d.ofCenter(c)) < 64 * 64)) {
                p.sendMessage(Text.translatable("ac.baba.truck_open").formatted(Formatting.GOLD), false);
            }
        }
    }

    @Override
    protected void dropLoot(DamageSource source, boolean causedByPlayer) {
        super.dropLoot(source, causedByPlayer);
        dropStack(new ItemStack(ACItems.reinforced_iron_plate, 6 + random.nextInt(5)));
        dropStack(new ItemStack(ACItems.calc_chip, 2 + random.nextInt(3)));
        dropStack(new ItemStack(ACItems.magnetic_coil, 2 + random.nextInt(2)));
        dropStack(new ItemStack(AssemblyContent.MANTIS_BLADE, 2));
        PlanLoot.drop(this, causedByPlayer ? attackingPlayer : null, 1, CyborgPart.ULTRASONIC_BLADE.item);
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
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_IRON_GOLEM_DEATH;
    }

    @Override
    public float getSoundPitch() {
        return 0.55f;
    }

    @Override
    protected float getSoundVolume() {
        return 2.0f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 0.8f, 0.6f);
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public boolean isDisallowedInPeaceful() {
        return false; // it guards the truck: it must not vanish
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void setCustomName(@Nullable Text name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    // ---- Saving

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("Phase2", isPhase2());
        if (home != null) {
            nbt.putIntArray("Home", new int[] { home.getX(), home.getY(), home.getZ() });
        }
        if (truckDoor != null) {
            nbt.putIntArray("TruckDoor", new int[] { truckDoor.getX(), truckDoor.getY(), truckDoor.getZ() });
        }
        if (babaSpot != null) {
            nbt.putIntArray("BabaSpot", new int[] { babaSpot.getX(), babaSpot.getY(), babaSpot.getZ() });
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(PHASE2, nbt.getBoolean("Phase2"));
        if (isPhase2()) {
            bossBar.setColor(BossBar.Color.PURPLE);
        }
        int[] h = nbt.getIntArray("Home");
        home = h.length == 3 ? new BlockPos(h[0], h[1], h[2]) : null;
        int[] d = nbt.getIntArray("TruckDoor");
        truckDoor = d.length == 3 ? new BlockPos(d[0], d[1], d[2]) : null;
        int[] b = nbt.getIntArray("BabaSpot");
        babaSpot = b.length == 3 ? new BlockPos(b[0], b[1], b[2]) : null;
        if (hasCustomName()) {
            bossBar.setName(getDisplayName());
        }
    }

}
