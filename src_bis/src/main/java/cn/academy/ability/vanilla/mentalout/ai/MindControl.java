package cn.academy.ability.vanilla.mentalout.ai;

import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MentalOutData;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.mixin.MobEntityAccessor;
import cn.lambdalib2.util.ForgeEntityData;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.Brain;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.village.TradeOffer;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.*;

/**
 * Server side core of Mental Out: target filtering, memory wipe, forced targets, freezing, mind control (followers and
 * guards) and the villager discount. Not part of the original mod.
 */
public final class MindControl {

    private MindControl() {}

    private static final String NBT_KEY = "ACMentalOut";
    private static final String DISCOUNT_KEY = "ACMentalOutDiscount";

    /** Mobs with a temporary effect (freeze, forced target, forget window), ticked every server tick. */
    private static final Set<MobEntity> active = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    /** Exterior: the mobs that its wave front hasn't reached yet (frozen as it passes them). */
    private static final List<PendingFreeze> pendingFreezes = new ArrayList<>();

    private record PendingFreeze(WeakReference<MobEntity> mob, long at, int duration) {}

    /** The players frozen by Mental Crash (slowed down to the extreme): { until, next star back } (world times). */
    private static final Map<PlayerEntity, long[]> frozenPlayers = new WeakHashMap<>();

    /** The last entity each player damaged (any damage source: melee, projectiles, skills), for the guards. */
    private static final Map<UUID, HitRecord> lastHits = new HashMap<>();
    private static int hitSerial;

    /** Guards that died while their owner was offline: removed from his guard list when he casts Queen's Guard. */
    private static final Map<UUID, Set<UUID>> deadGuards = new HashMap<>();

    /** Mobs to release at the end of the tick (out of their goal selector's iteration). */
    private static final Set<MobEntity> pendingRelease = Collections.newSetFromMap(new WeakHashMap<>());

    public record HitRecord(WeakReference<LivingEntity> target, long time, int serial) {}

    /** Guards found missing from their loaded chunk, and how many checks in a row (dropped at the third). */
    private static final Map<UUID, Integer> missingGuards = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        // the guard lists are kept up to date: every second, and at once for a guard removed without dying
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 == 0) {
                for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                    refreshGuards(p);
                }
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity.getRemovalReason() == Entity.RemovalReason.DISCARDED && entity instanceof LivingEntity le) {
                onDeath(le);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (source.getAttacker() instanceof PlayerEntity player && entity != player) {
                lastHits.put(player.getUuid(), new HitRecord(new WeakReference<>(entity), entity.getWorld().getTime(),
                        ++hitSerial));
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> onDeath(entity));
        ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, keepEquipment) ->
                onConversion(previous, converted));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            active.clear();
            lastHits.clear();
            deadGuards.clear();
            pendingRelease.clear();
            missingGuards.clear();
            pendingFreezes.clear();
            frozenPlayers.clear();
        });
    }

    // ---- State

    @Nullable
    public static MindState state(Entity e) {
        return e instanceof IMindControlled mc ? mc.ac$getMindState() : null;
    }

    static MindState getOrCreate(MobEntity mob) {
        return ((IMindControlled) mob).ac$getOrCreateMindState();
    }

    /** The target Mental Out makes it attack (Mind Scramble, Common Enemy), while it lasts. */
    @Nullable
    public static LivingEntity forcedTarget(Entity e) {
        MindState s = state(e);
        if (s == null || s.forcedTarget == null || s.forcedUntil <= e.getWorld().getTime()) {
            return null;
        }
        return s.forcedTarget;
    }

    /** A mind scrambled by Mind Scramble: it attacks anyone, and anyone may fight it. */
    public static boolean isScrambled(Entity e) {
        MindState s = state(e);
        return s != null && s.forcedTarget != null && s.forcedKind == MindState.FORCED_SCRAMBLE &&
                s.forcedUntil > e.getWorld().getTime();
    }

    // ---- Target filter (MobEntityMixin, MobEntity#setTarget)

    /**
     * @return whether the mob may change its target to the given one
     */
    public static boolean allowTarget(MobEntity mob, @Nullable LivingEntity target) {
        MindState s = state(mob);
        if (s == null || s.bypass || mob.getWorld().isClient || target == mob.getTarget()) {
            return true;
        }
        long now = mob.getWorld().getTime();
        if (s.frozenUntil > now) {
            return target == null;
        }
        if (s.forcedTarget != null && s.forcedUntil > now && isValidTarget(s.forcedTarget, mob)) {
            return target == s.forcedTarget;
        }
        if (target == null) {
            return true;
        }
        if (s.forgetCaster != null && s.forgetUntil > now && s.forgetCaster.equals(target.getUuid())) {
            return false;
        }
        if (s.mode != MindState.MODE_NONE && s.owner != null) {
            if (s.owner.equals(target.getUuid()) || MentalOutHelper.isControlledBy(target, s.owner) ||
                    (target instanceof TameableEntity t && t.isTamed() && s.owner.equals(t.getOwnerUuid()))) {
                return false;
            }
            if (s.mode == MindState.MODE_GUARD) {
                // A guard only picks targets for its owner (GuardTargetGoal) or to defend itself
                return target == mob.getAttacker();
            }
        }
        return true;
    }

    /** MobEntityMixin, once a target change was allowed: brain driven controlled mobs read their target in the brain. */
    public static void afterTargetAllowed(MobEntity mob, @Nullable LivingEntity target) {
        MindState s = state(mob);
        if (s != null && s.mode != MindState.MODE_NONE && s.brainDriven) {
            syncBrainTarget(mob, target);
        }
    }

    /** Sets the target of a mob for Mental Out (bypasses the filter, also writes the brain memory and the anger). */
    public static void setTarget(MobEntity mob, @Nullable LivingEntity target) {
        MindState s = getOrCreate(mob);
        boolean old = s.bypass;
        s.bypass = true;
        try {
            mob.setTarget(target);
            syncBrainTarget(mob, target);
            if (target != null && mob instanceof Angerable a) {
                a.setAngryAt(target.getUuid());
                a.chooseRandomAngerTime();
            }
        } finally {
            s.bypass = old;
        }
    }

    private static void syncBrainTarget(MobEntity mob, @Nullable LivingEntity target) {
        Brain<?> brain = mob.getBrain();
        if (brain.hasMemoryModule(MemoryModuleType.ATTACK_TARGET)) {
            if (target == null) {
                brain.forget(MemoryModuleType.ATTACK_TARGET);
            } else {
                brain.remember(MemoryModuleType.ATTACK_TARGET, target);
            }
        }
    }

    private static void forget(Brain<?> brain, MemoryModuleType<?> type) {
        if (brain.hasMemoryModule(type)) {
            brain.forget(type);
        }
    }

    static boolean isValidTarget(LivingEntity target, Entity by) {
        if (!target.isAlive() || target.isRemoved() || target.getWorld() != by.getWorld()) {
            return false;
        }
        return !(target instanceof PlayerEntity p) || MentalOutHelper.canAffectPlayer(p);
    }

    // ---- Memory Wipe

    public static void wipe(MobEntity mob, PlayerEntity caster, int duration) {
        MindState s = getOrCreate(mob);
        s.forcedTarget = null;
        s.forcedTargetId = null;
        if (mob instanceof Angerable a) {
            a.stopAnger();
        }
        setTarget(mob, null);
        Brain<?> brain = mob.getBrain();
        forget(brain, MemoryModuleType.ANGRY_AT);
        forget(brain, MemoryModuleType.UNIVERSAL_ANGER);
        forget(brain, MemoryModuleType.HURT_BY);
        forget(brain, MemoryModuleType.HURT_BY_ENTITY);
        mob.setAttacker(null);
        mob.setAttacking(false);
        mob.getNavigation().stop();
        s.forgetCaster = caster.getUuid();
        s.forgetUntil = mob.getWorld().getTime() + duration;
        active.add(mob);
    }

    // ---- Freeze (Mental Crash, Exterior)

    public static void freeze(MobEntity mob, int duration) {
        MindState s = getOrCreate(mob);
        long now = mob.getWorld().getTime();
        s.frozenUntil = Math.max(s.frozenUntil, now + duration);
        s.nextBack = now + MOEffects.BACK_EVERY; // the star lit by the signal, then back every 4 s (the tick)
        holdFrozen(mob);
        active.add(mob);
        MOEffects.freeze(mob, (int) (s.frozenUntil - now)); // it keeps its pose
    }

    /** Players can't be stopped from the server: they are slowed down and weakened to the extreme instead. */
    public static void freezePlayer(PlayerEntity target, PlayerEntity caster, int duration) {
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, duration, 6, false, false, true), caster);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, duration, 4, false, false, true), caster);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, duration, 4, false, false, true), caster);
        long now = target.getWorld().getTime();
        synchronized (frozenPlayers) {
            long[] f = frozenPlayers.computeIfAbsent(target, p -> new long[2]);
            f[0] = Math.max(f[0], now + duration);
            f[1] = now + MOEffects.BACK_EVERY;
            MOEffects.freeze(target, (int) (f[0] - now));
        }
    }

    public static boolean isFrozen(MobEntity mob) {
        MindState s = state(mob);
        return s != null && s.isFrozen(mob.getWorld().getTime());
    }

    /** Every tick of a frozen mob, instead of its AI (MobEntityMixin, MobEntity#tickNewAi). */
    public static void holdFrozen(MobEntity mob) {
        mob.getNavigation().stop();
        mob.setForwardSpeed(0);
        mob.setSidewaysSpeed(0);
        mob.setUpwardSpeed(0);
        mob.setJumping(false);
        if (mob instanceof CreeperEntity creeper && !creeper.isIgnited()) {
            creeper.setFuseSpeed(-1);
        }
    }

    // ---- Forced targets (Mind Scramble, Common Enemy)

    public static void force(MobEntity mob, LivingEntity target, int duration, int kind, PlayerEntity caster, double radius) {
        MindState s = getOrCreate(mob);
        s.forcedTarget = target;
        s.forcedTargetId = target.getUuid();
        s.forcedUntil = mob.getWorld().getTime() + duration;
        s.forcedKind = kind;
        s.forcedBy = caster.getUuid();
        s.forcedRadius = radius;
        s.nextBack = mob.getWorld().getTime() + MOEffects.BACK_EVERY;
        setTarget(mob, target);
        active.add(mob);
    }

    private static void endForced(MobEntity mob, MindState s) {
        LivingEntity old = s.forcedTarget;
        s.forcedTarget = null;
        s.forcedTargetId = null;
        if (old != null && mob.getTarget() == old) {
            setTarget(mob, null);
        }
    }

    /**
     * Mind Scramble's victim: the closest other aggressive mob, else the closest NPC (villager, wandering trader), else
     * the closest other player (if the config allows it).
     */
    @Nullable
    public static LivingEntity pickScrambleVictim(MobEntity mob, UUID caster, double radius) {
        World world = mob.getWorld();
        Box box = mob.getBoundingBox().expand(radius);
        PlayerEntity casterPlayer = world.getPlayerByUuid(caster);
        LivingEntity best = closest(mob, radius, world.getEntitiesByClass(MobEntity.class, box, m -> m != mob &&
                m.isAlive() && MentalOutHelper.isAggressive(m) && !MentalOutHelper.isImmune(m) &&
                (casterPlayer == null || !MentalOutHelper.isAllyOf(m, casterPlayer)) && canAttackAnySide(mob, m)));
        if (best == null) {
            best = closest(mob, radius, world.getEntitiesByClass(MerchantEntity.class, box,
                    m -> m.isAlive() && canAttackAnySide(mob, m)));
        }
        if (best == null) {
            best = closest(mob, radius, world.getEntitiesByClass(PlayerEntity.class, box, p -> p.isAlive() &&
                    !p.getUuid().equals(caster) && MentalOutHelper.canAffectPlayer(p) && canAttackAnySide(mob, p)));
        }
        return best;
    }

    /**
     * Whether the mob may be made to attack the target whatever its usual side (its squad, its pack): Mental Out
     * overrides it (not the scoreboard teams, nor what can't be hurt).
     */
    private static boolean canAttackAnySide(MobEntity mob, LivingEntity target) {
        return target.canTakeDamage() && mob.canTarget(target.getType()) && !mob.isTeammate(target) &&
                !(target instanceof PlayerEntity && mob.getWorld().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL);
    }

    private static boolean canAttack(MobEntity mob, LivingEntity target) {
        return mob.canTarget(target) && mob.canTarget(target.getType()) && !mob.isTeammate(target);
    }

    @Nullable
    private static <T extends LivingEntity> T closest(Entity center, double radius, List<T> list) {
        T best = null;
        double bestDist = radius * radius;
        for (T e : list) {
            double d = e.squaredDistanceTo(center);
            if (d <= bestDist) {
                best = e;
                bestDist = d;
            }
        }
        return best;
    }

    /** Common Enemy: every mob able to attack in the zone around the caster targets the enemy. */
    public static int commonEnemy(PlayerEntity caster, LivingEntity enemy, double radius, int duration) {
        int count = 0;
        for (MobEntity m : caster.getWorld().getEntitiesByClass(MobEntity.class, caster.getBoundingBox().expand(radius),
                m -> m != enemy && m.isAlive() && !MentalOutHelper.isImmune(m) && MentalOutHelper.canAttack(m) &&
                        m.squaredDistanceTo(caster) <= radius * radius && canAttackAnySide(m, enemy))) {
            force(m, enemy, duration, MindState.FORCED_COMMON_ENEMY, caster, radius);
            MOEffects.star(m, MOEffects.WHITE); // the minds turned against it, all at once; nothing on the enemy
            ++count;
        }
        return count;
    }

    /**
     * Exterior: freezes every hostile mob around the caster (his own controlled mobs excepted), each as the wave front
     * reaches it (POWER_DESIGN.md § 11, 3A: the front reaches the edge of the zone in MOEffects.exteriorGrowTicks,
     * fast then slowing down; a mob at d blocks from the caster's feet is reached at grow (1 - sqrt(1 - d / radius))).
     */
    public static int exterior(PlayerEntity caster, double radius, int duration) {
        int count = 0;
        long now = caster.getWorld().getTime();
        int grow = MOEffects.exteriorGrowTicks(radius);
        for (MobEntity m : caster.getWorld().getEntitiesByClass(MobEntity.class, caster.getBoundingBox().expand(radius),
                m -> m.isAlive() && !MentalOutHelper.isImmune(m) && MentalOutHelper.isHostileTo(m, caster) &&
                        !MentalOutHelper.isAllyOf(m, caster) && m.squaredDistanceTo(caster) <= radius * radius)) {
            double d = Math.sqrt(m.squaredDistanceTo(caster));
            int delay = (int) Math.round(grow * (1 - Math.sqrt(Math.max(0, 1 - d / radius))));
            if (delay <= 0) {
                exteriorReached(m, duration);
            } else {
                pendingFreezes.add(new PendingFreeze(new WeakReference<>(m), now + delay, duration));
            }
            ++count;
        }
        return count;
    }

    /** The wave front of Exterior reaches a mob: it stops, the star in its eyes. */
    private static void exteriorReached(MobEntity m, int duration) {
        if (m.isAlive() && !m.isRemoved()) {
            freeze(m, duration);
            MOEffects.star(m, MOEffects.WHITE);
        }
    }

    // ---- Mind control (Mind Leash: followers, Queen's Guard: guards)

    public static void control(MobEntity mob, PlayerEntity owner, int mode) {
        MindState s = getOrCreate(mob);
        s.forcedTarget = null;
        s.forcedTargetId = null;
        s.forgetCaster = null;
        if (mob instanceof Angerable a) {
            a.stopAnger();
        }
        applyControl(mob, s, owner.getUuid(), mode);
        setTarget(mob, null);
        mob.setAttacker(null);
        mob.setPersistent();
        if (mob instanceof WanderingTraderEntity trader) {
            trader.setDespawnDelay(0); // 0 = never leaves
        }
        if (mob.isSleeping()) {
            mob.wakeUp();
        }
    }

    private static void applyControl(MobEntity mob, MindState s, UUID owner, int mode) {
        detachGoals(mob, s);
        s.owner = owner;
        s.mode = mode;
        // Brain driven mobs (villagers, piglins, axolotls...) have their brain suspended while controlled
        s.brainDriven = !mob.getBrain().getMemories().isEmpty();

        GoalSelector goals = ((MobEntityAccessor) mob).ac$getGoalSelector();
        s.followGoal = new FollowControllerGoal(mob, s);
        goals.add(1, s.followGoal);
        if (mode == MindState.MODE_GUARD) {
            s.guardTargetGoal = new GuardTargetGoal(mob, s);
            ((MobEntityAccessor) mob).ac$getTargetSelector().add(0, s.guardTargetGoal);
            if (s.brainDriven && mob instanceof PathAwareEntity pae && MentalOutHelper.hasMeleeDamage(mob)) {
                s.guardAttackGoal = new MeleeAttackGoal(pae, 1.2, true);
                goals.add(2, s.guardAttackGoal);
            }
        }
    }

    private static void detachGoals(MobEntity mob, MindState s) {
        MobEntityAccessor acc = (MobEntityAccessor) mob;
        if (s.followGoal != null) {
            acc.ac$getGoalSelector().remove(s.followGoal);
        }
        if (s.guardAttackGoal != null) {
            acc.ac$getGoalSelector().remove(s.guardAttackGoal);
        }
        if (s.guardTargetGoal != null) {
            acc.ac$getTargetSelector().remove(s.guardTargetGoal);
        }
        s.followGoal = s.guardTargetGoal = s.guardAttackGoal = null;
    }

    public static void release(MobEntity mob) {
        MindState s = state(mob);
        if (s == null || s.mode == MindState.MODE_NONE) {
            return;
        }
        detachGoals(mob, s);
        s.owner = null;
        s.mode = MindState.MODE_NONE;
        s.brainDriven = false;
        mob.getNavigation().stop();
        setTarget(mob, null);
    }

    /** Releases the mob at the end of the server tick (for callers inside the mob's AI). */
    static void scheduleRelease(MobEntity mob) {
        pendingRelease.add(mob);
    }

    public static boolean isBrainSuspended(LivingEntity e) {
        MindState s = state(e);
        return s != null && s.mode != MindState.MODE_NONE && s.brainDriven;
    }

    /** The owner of a controlled mob, if he is in the same world. */
    @Nullable
    public static PlayerEntity findOwner(MobEntity mob, MindState s) {
        if (s.owner == null) {
            return null;
        }
        PlayerEntity p = mob.getWorld().getPlayerByUuid(s.owner);
        return p != null && p.isAlive() && !p.isSpectator() ? p : null;
    }

    /** Releases every follower of the player around him. */
    public static int releaseFollowers(PlayerEntity owner, double radius) {
        int count = 0;
        for (MobEntity m : owner.getWorld().getEntitiesByClass(MobEntity.class, owner.getBoundingBox().expand(radius),
                m -> {
                    MindState s = state(m);
                    return s != null && s.mode == MindState.MODE_FOLLOW && owner.getUuid().equals(s.owner);
                })) {
            release(m);
            ++count;
        }
        return count;
    }

    // ---- Guards bookkeeping

    @Nullable
    public static HitRecord lastHit(UUID player) {
        return lastHits.get(player);
    }

    @Nullable
    private static Entity findEntity(MinecraftServer server, UUID id) {
        for (ServerWorld w : server.getWorlds()) {
            Entity e = w.getEntity(id);
            if (e != null) {
                return e;
            }
        }
        return null;
    }

    private static boolean isGuardOf(Entity e, UUID owner) {
        MindState s = state(e);
        return s != null && s.mode == MindState.MODE_GUARD && owner.equals(s.owner);
    }

    /** Drops the guards that died or are no longer guards from the player's guard list. */
    public static void validateGuards(ServerPlayerEntity owner) {
        refreshGuards(owner);
    }

    /**
     * Keeps the player's guard list up to date: the guards that died (even while he was offline), that are no longer
     * his guards, or that are missing from their chunk although it is loaded with its entities (three checks in a row:
     * removed without dying) are dropped; the loaded ones have their place noted (a guard in an unloaded chunk still
     * counts).
     */
    public static void refreshGuards(ServerPlayerEntity owner) {
        MinecraftServer server = owner.getServer();
        if (server == null) {
            return;
        }
        MentalOutData data = MentalOutData.get(owner);
        Set<UUID> guards = data.guards();
        Set<UUID> dead = deadGuards.remove(owner.getUuid());
        if (dead != null) {
            guards.removeAll(dead);
        }
        guards.removeIf(id -> {
            Entity e = findEntity(server, id);
            if (e != null) {
                missingGuards.remove(id);
                if (!e.isAlive() || !isGuardOf(e, owner.getUuid())) {
                    return true;
                }
                if (MentalOutHelper.isImmune(e)) { // a robot controlled before robots were immune
                    if (e instanceof MobEntity m) {
                        scheduleRelease(m);
                    }
                    return true;
                }
                data.setSpot(id, e.getWorld(), e.getChunkPos().toLong());
                return false;
            }
            MentalOutData.Spot spot = data.spot(id);
            if (spot == null) { // its place was never noted: dropped after three checks (released if found later)
                int n = missingGuards.merge(id, 1, Integer::sum);
                if (n >= 3) {
                    missingGuards.remove(id);
                    return true;
                }
                return false;
            }
            ServerWorld w = server.getWorld(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.WORLD, spot.world()));
            net.minecraft.util.math.ChunkPos cp = new net.minecraft.util.math.ChunkPos(spot.chunk());
            if (w == null || !w.shouldTickEntity(cp.getCenterAtY(w.getSeaLevel()))) {
                missingGuards.remove(id);
                return false;
            }
            int n = missingGuards.merge(id, 1, Integer::sum);
            if (n >= 3) {
                missingGuards.remove(id);
                return true;
            }
            return false;
        });
        data.pruneSpots();
    }

    public static void addGuard(ServerPlayerEntity owner, MobEntity mob) {
        control(mob, owner, MindState.MODE_GUARD);
        MentalOutData.get(owner).guards().add(mob.getUuid());
        MentalOutData.get(owner).setSpot(mob.getUuid(), mob.getWorld(), mob.getChunkPos().toLong());
    }

    public static void releaseGuard(ServerPlayerEntity owner, MobEntity mob) {
        release(mob);
        MentalOutData.get(owner).guards().remove(mob.getUuid());
    }

    /** Releases all the guards of the player (those not loaded are released when they are loaded again). */
    public static int releaseAllGuards(ServerPlayerEntity owner) {
        Set<UUID> guards = MentalOutData.get(owner).guards();
        int count = 0;
        for (UUID id : new ArrayList<>(guards)) {
            if (findEntity(owner.getServer(), id) instanceof MobEntity m && isGuardOf(m, owner.getUuid())) {
                release(m);
                ++count;
            }
        }
        guards.clear();
        return count;
    }

    /** A loaded guard whose owner is online but no longer lists it (e.g. released while unloaded) is released. */
    static boolean isStillListedGuard(MobEntity mob, MindState s) {
        if (s.mode != MindState.MODE_GUARD || s.owner == null || mob.getServer() == null) {
            return true;
        }
        ServerPlayerEntity owner = mob.getServer().getPlayerManager().getPlayer(s.owner);
        return owner == null || MentalOutData.get(owner).guards().contains(mob.getUuid());
    }

    private static void onDeath(LivingEntity e) {
        MindState s = state(e);
        if (s == null || s.mode != MindState.MODE_GUARD || s.owner == null || e.getServer() == null) {
            return;
        }
        ServerPlayerEntity owner = e.getServer().getPlayerManager().getPlayer(s.owner);
        if (owner != null) {
            MentalOutData.get(owner).guards().remove(e.getUuid());
        } else {
            deadGuards.computeIfAbsent(s.owner, k -> new HashSet<>()).add(e.getUuid());
        }
    }

    /** A controlled mob that converts (zombie villager cured, piglin zombified...) stays controlled. */
    private static void onConversion(MobEntity previous, MobEntity converted) {
        MindState s = state(previous);
        if (s == null || s.mode == MindState.MODE_NONE || s.owner == null) {
            return;
        }
        UUID owner = s.owner;
        int mode = s.mode;
        if (mode == MindState.MODE_GUARD && !MentalOutHelper.canAttack(converted)) {
            mode = MindState.MODE_FOLLOW;
        }
        applyControl(converted, getOrCreate(converted), owner, mode);
        converted.setPersistent();
        if (s.mode == MindState.MODE_GUARD && previous.getServer() != null) {
            ServerPlayerEntity player = previous.getServer().getPlayerManager().getPlayer(owner);
            if (player != null) {
                Set<UUID> guards = MentalOutData.get(player).guards();
                guards.remove(previous.getUuid());
                if (mode == MindState.MODE_GUARD) {
                    guards.add(converted.getUuid());
                }
            } else {
                deadGuards.computeIfAbsent(owner, k -> new HashSet<>()).add(previous.getUuid());
            }
        }
    }

    // ---- Saving (MobEntityMixin, MobEntity#writeCustomDataToNbt / readCustomDataFromNbt)

    public static void writeNbt(MobEntity mob, NbtCompound nbt) {
        MindState s = state(mob);
        if (s == null || mob.getWorld() == null) {
            return;
        }
        long now = mob.getWorld().getTime();
        NbtCompound tag = new NbtCompound();
        if (s.mode != MindState.MODE_NONE && s.owner != null) {
            tag.putUuid("Owner", s.owner);
            tag.putString("Mode", s.mode == MindState.MODE_GUARD ? "guard" : "follow");
        }
        // The temporary effects last up to 10 minutes: they are saved too (world times)
        if (s.frozenUntil > now) {
            tag.putLong("FrozenUntil", s.frozenUntil);
        }
        if (s.forgetCaster != null && s.forgetUntil > now) {
            tag.putUuid("ForgetCaster", s.forgetCaster);
            tag.putLong("ForgetUntil", s.forgetUntil);
        }
        if (s.forcedTargetId != null && s.forcedUntil > now) {
            tag.putUuid("ForcedTarget", s.forcedTargetId);
            tag.putLong("ForcedUntil", s.forcedUntil);
            tag.putInt("ForcedKind", s.forcedKind);
            if (s.forcedBy != null) {
                tag.putUuid("ForcedBy", s.forcedBy);
            }
            tag.putDouble("ForcedRadius", s.forcedRadius);
        }
        if (!tag.isEmpty()) {
            nbt.put(NBT_KEY, tag);
        }
    }

    public static void readNbt(MobEntity mob, NbtCompound nbt) {
        if (mob.getWorld() == null || mob.getWorld().isClient || !nbt.contains(NBT_KEY, NbtElement.COMPOUND_TYPE) ||
                MentalOutHelper.isImmune(mob)) { // a robot affected before robots were immune is freed
            return;
        }
        NbtCompound tag = nbt.getCompound(NBT_KEY);
        MindState s = getOrCreate(mob);
        long now = mob.getWorld().getTime();
        boolean temporary = false;
        if (tag.getLong("FrozenUntil") > now) {
            s.frozenUntil = tag.getLong("FrozenUntil");
            s.nextBack = 0;
            temporary = true;
        }
        if (tag.containsUuid("ForgetCaster") && tag.getLong("ForgetUntil") > now) {
            s.forgetCaster = tag.getUuid("ForgetCaster");
            s.forgetUntil = tag.getLong("ForgetUntil");
            temporary = true;
        }
        if (tag.containsUuid("ForcedTarget") && tag.getLong("ForcedUntil") > now) {
            // The target entity is found again by the tick, once loaded
            s.forcedTargetId = tag.getUuid("ForcedTarget");
            s.forcedUntil = tag.getLong("ForcedUntil");
            s.forcedKind = tag.getInt("ForcedKind");
            s.forcedBy = tag.containsUuid("ForcedBy") ? tag.getUuid("ForcedBy") : null;
            s.forcedRadius = tag.getDouble("ForcedRadius");
            temporary = true;
        }
        if (temporary) {
            active.add(mob);
        }
        if (!tag.containsUuid("Owner")) {
            return;
        }
        UUID owner = tag.getUuid("Owner");
        int mode = "guard".equals(tag.getString("Mode")) ? MindState.MODE_GUARD : MindState.MODE_FOLLOW;
        if (s.mode == mode && owner.equals(s.owner) && s.followGoal != null) {
            return;
        }
        applyControl(mob, s, owner, mode);
    }

    // ---- Villager discount (Affection Implant, VillagerEntityMixin)

    public static void setDiscount(VillagerEntity villager, PlayerEntity player, float fraction, int duration) {
        NbtCompound root = ForgeEntityData.get(villager);
        NbtCompound all = root.getCompound(DISCOUNT_KEY);
        NbtCompound entry = new NbtCompound();
        entry.putFloat("Fraction", fraction);
        entry.putLong("Until", villager.getWorld().getTime() + duration);
        all.put(player.getUuidAsString(), entry);
        root.put(DISCOUNT_KEY, all);
    }

    /** Applied after the vanilla reputation / Hero of the Village discounts, like the latter. */
    public static void applyDiscount(VillagerEntity villager, PlayerEntity player) {
        NbtCompound root = ForgeEntityData.get(villager);
        if (!root.contains(DISCOUNT_KEY, NbtElement.COMPOUND_TYPE)) {
            return;
        }
        NbtCompound all = root.getCompound(DISCOUNT_KEY);
        String key = player.getUuidAsString();
        if (!all.contains(key, NbtElement.COMPOUND_TYPE)) {
            return;
        }
        NbtCompound entry = all.getCompound(key);
        if (entry.getLong("Until") <= villager.getWorld().getTime()) {
            all.remove(key);
            return;
        }
        float fraction = entry.getFloat("Fraction");
        for (TradeOffer offer : villager.getOffers()) {
            int k = (int) Math.floor(fraction * offer.getOriginalFirstBuyItem().getCount());
            offer.increaseSpecialPrice(-Math.max(k, 1));
        }
    }

    // ---- Tick

    private static void tick() {
        if (!pendingRelease.isEmpty()) {
            for (MobEntity mob : new ArrayList<>(pendingRelease)) {
                release(mob);
            }
            pendingRelease.clear();
        }
        if (!pendingFreezes.isEmpty()) {
            for (PendingFreeze f : new ArrayList<>(pendingFreezes)) {
                MobEntity m = f.mob().get();
                if (m == null || m.isRemoved()) {
                    pendingFreezes.remove(f);
                } else if (m.getWorld().getTime() >= f.at()) {
                    pendingFreezes.remove(f);
                    exteriorReached(m, f.duration());
                }
            }
        }
        tickFrozenPlayers();
        List<MobEntity> mobs;
        synchronized (active) {
            if (active.isEmpty()) {
                return;
            }
            mobs = new ArrayList<>(active);
        }
        for (MobEntity mob : mobs) {
            MindState s = state(mob);
            if (s == null || mob.isRemoved() || !mob.isAlive()) {
                active.remove(mob);
                continue;
            }
            long now = mob.getWorld().getTime();

            boolean frozen = s.frozenUntil > now;
            if (!frozen) {
                s.frozenUntil = 0;
            }
            // a mind held: its star comes back a second every 4 s (6B; a frozen one's stays lit, turning, § 11.8); the
            // freeze told again to the players come since
            if ((frozen || s.forcedTarget != null) && now >= s.nextBack) {
                s.nextBack = now + MOEffects.BACK_EVERY;
                MOEffects.back(mob);
                if (frozen) {
                    MOEffects.freeze(mob, (int) (s.frozenUntil - now));
                }
            }

            // A forced target saved with the mob: found again once both are loaded
            if (s.forcedTarget == null && s.forcedTargetId != null) {
                if (s.forcedUntil <= now) {
                    s.forcedTargetId = null;
                } else if (mob.getWorld() instanceof ServerWorld sw && sw.getEntity(s.forcedTargetId) instanceof LivingEntity t &&
                        isValidTarget(t, mob)) {
                    s.forcedTarget = t;
                    setTarget(mob, t);
                }
            }

            if (s.forcedTarget != null) {
                if (s.forcedUntil <= now) {
                    endForced(mob, s);
                } else if (!isValidTarget(s.forcedTarget, mob)) {
                    LivingEntity next = s.forcedKind == MindState.FORCED_SCRAMBLE && s.forcedBy != null ?
                            pickScrambleVictim(mob, s.forcedBy, s.forcedRadius) : null;
                    if (next != null) {
                        s.forcedTarget = next;
                        s.forcedTargetId = next.getUuid();
                        setTarget(mob, next);
                    } else {
                        endForced(mob, s);
                    }
                } else if (mob.getTarget() != s.forcedTarget) {
                    setTarget(mob, s.forcedTarget);
                }
            }

            if (s.forgetCaster != null) {
                if (s.forgetUntil <= now) {
                    s.forgetCaster = null;
                } else {
                    // Brain driven mobs choose their targets in their brain, out of MobEntity#setTarget
                    LivingEntity t = mob.getTarget();
                    if (t != null && s.forgetCaster.equals(t.getUuid())) {
                        setTarget(mob, null);
                    }
                    if (mob instanceof Angerable a && s.forgetCaster.equals(a.getAngryAt())) {
                        a.stopAnger();
                    }
                }
            }

            if (!s.hasTemporaryEffect(now)) {
                active.remove(mob);
            }
        }
    }

    /** The players frozen by Mental Crash: their star back every 4 s, their freeze told again to the players come since. */
    private static void tickFrozenPlayers() {
        synchronized (frozenPlayers) {
            if (frozenPlayers.isEmpty()) {
                return;
            }
            Iterator<Map.Entry<PlayerEntity, long[]>> it = frozenPlayers.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<PlayerEntity, long[]> e = it.next();
                PlayerEntity p = e.getKey();
                long[] f = e.getValue();
                long now = p.getWorld().getTime(), left = f[0] - now;
                if (p.isRemoved() || !p.isAlive() || left <= 0 || !p.hasStatusEffect(StatusEffects.SLOWNESS)) {
                    it.remove();
                    if (!p.isRemoved() && left > 0) {
                        MOEffects.freeze(p, 0); // milk, death: it moves again
                    }
                } else if (now >= f[1]) {
                    f[1] = now + MOEffects.BACK_EVERY;
                    MOEffects.back(p);
                    MOEffects.freeze(p, (int) left);
                }
            }
        }
    }

}
