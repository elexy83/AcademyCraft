package cn.academy.ability.vanilla.liquidshadow.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.datapart.AbilityData;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.skill.ShadowClone;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.AttackWithOwnerGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.TrackOwnerAttackerGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.EnumSet;

/**
 * A clone of liquid metal made by Shadow Clone (not part of the original mod): it follows its creator like a tamed
 * wolf and fights what attacks him and what he attacks. Each blow is one attack of its own (CloneMoves, approved
 * 2026-12-23), drawn at random among those it has: the whip (its arm turned liquid, 5 blocks, from the side or over
 * the head at random), the hammer once Shadow Clone is mastered at 30 %, the javelin once it is at 60 %; then it takes
 * the distance that attack needs (2.5 to 4 blocks for the whip, contact for the hammer, beyond 4.5 blocks for the
 * javelin: it backs off). First chosen by the distance alone, it only ever whipped (tested 2026-12-24: it stopped at 4
 * blocks, too far for the hammer, too near for the javelin). Its feet stay planted while it strikes. 20 health. It
 * lives until it is killed: its liquid is lost.
 */
public class EntityLiquidClone extends TameableEntity {

    /**
     * The whip: its reach, the distance the clone keeps for it; the hammer: its reach (its head comes down 2 blocks in
     * front), how near it comes for it; the javelin: from how far, up to how far (the clips: the target 3.45 blocks
     * away for the whip, 5 for the javelin).
     */
    private static final double REACH = 5, KEEP_MIN = 2.5, KEEP_MAX = 4, HAMMER_REACH = 2.8, HAMMER_IN = 2.2,
            JAVELIN_MIN = 4.5, JAVELIN_RANGE = 16;
    /** How long it tries to get where its attack needs it (ticks): then the whip if it reaches, or another draw. */
    private static final int PLAN_TICKS = 60;
    /** The mastery of Shadow Clone the hammer, the javelin need. */
    public static final float HAMMER_AT = 0.3f, JAVELIN_AT = 0.6f;
    /** The hammer and the javelin hurt more than the whip (the hammer: the player's, weaker). */
    private static final float HAMMER_DAMAGE = 2.0f, JAVELIN_DAMAGE = 1.5f;

    private float damage = 4, mastery;
    private int sharpness;

    /** The world time it was made at (synced: the clients show it rising from its puddle only when it was just made). */
    private static final TrackedData<Long> BORN = DataTracker.registerData(EntityLiquidClone.class,
            TrackedDataHandlerRegistry.LONG);

    /**
     * Client: the attack under way (LSEffectsClient#cloneAttack): when it began (client time, s), its kind
     * (CloneMoves), its target, the yaw the clone faces meanwhile; the lash solved for its target; the figure drawn.
     */
    public double attackAt = -10;
    public int attackKind;
    public Entity attackTarget;
    public float attackYaw;
    public CloneMoves.Sling sling;
    public final CloneMoves.Figure figure = new CloneMoves.Figure();

    public EntityLiquidClone(EntityType<? extends EntityLiquidClone> type, World world) {
        super(type, world);
        experiencePoints = 0;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.32)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32);
    }

    /**
     * Made by the player: tamed by him, persistent; its whip's damage, Sharpness (Enchanted Alloy) and the mastery of
     * Shadow Clone then (its attacks; read again from its owner while he is there).
     */
    public void setCreator(PlayerEntity player, float damage, int sharpness, float mastery) {
        dataTracker.set(BORN, getWorld().getTime());
        setTamed(true, true);
        setOwnerUuid(player.getUuid());
        setPersistent();
        this.damage = damage;
        this.sharpness = sharpness;
        this.mastery = mastery;
    }

    /** The mastery of Shadow Clone of its owner (as it was when he was last there). */
    float mastery() {
        if (getOwner() instanceof PlayerEntity owner) {
            mastery = ShadowClone.INSTANCE.getSkillExp(AbilityData.get(owner));
        }
        return mastery;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(BORN, 0L);
    }

    /** The world time it was made at (0: unknown, made before it was saved). */
    public long born() {
        return dataTracker.get(BORN);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(2, new AttackGoal(this));
        goalSelector.add(3, new FollowOwnerGoal(this, 1.1, 8f, 2.5f));
        goalSelector.add(4, new WanderAroundFarGoal(this, 0.8));
        goalSelector.add(5, new LookAtEntityGoal(this, PlayerEntity.class, 8f));
        goalSelector.add(6, new LookAroundGoal(this));
        targetSelector.add(1, new TrackOwnerAttackerGoal(this));
        targetSelector.add(2, new AttackWithOwnerGoal(this));
        targetSelector.add(3, new RevengeGoal(this));
    }

    /** The arm lashes like a whip: a longer reach. */
    @Override
    public boolean isInAttackRange(LivingEntity entity) {
        return squaredDistanceTo(entity) <= REACH * REACH;
    }

    /** The damage of its whip (Sharpness of Enchanted Alloy added). */
    private float whipDamage() {
        return damage + (sharpness > 0 ? 0.5f * sharpness + 0.5f : 0);
    }

    /** Hurts a target through its owner's Shadow Clone (its own blow if he is gone); the target fights back the clone. */
    private void strike(Entity target, float dmg) {
        if (getOwner() instanceof PlayerEntity owner) {
            AbilityContext.of(owner, ShadowClone.INSTANCE).attack(target, dmg);
            if (target instanceof LivingEntity living && living.isAlive()) {
                living.setAttacker(this);
            }
        } else {
            target.damage(getDamageSources().mobAttack(this), dmg);
        }
    }

    /** Whether it may hurt e (its owner's foes; with him gone, anything but itself and his other clones). */
    private boolean foe(Entity e) {
        if (getOwner() instanceof PlayerEntity owner) {
            return LSHelper.isFoe(owner, e);
        }
        return e instanceof LivingEntity && e != this && e.isAlive() &&
                !(e instanceof EntityLiquidClone c && getOwnerUuid() != null && getOwnerUuid().equals(c.getOwnerUuid()));
    }

    @Override
    public boolean tryAttack(Entity target) {
        strike(target, whipDamage());
        return true;
    }

    /** A point of its figure (CloneMoves: x its left, y its back, z up, from the feet) in the world, facing yaw. */
    Vec3d toWorld(double[] p, float yaw) {
        double yr = Math.toRadians(yaw);
        double fx = -Math.sin(yr), fz = Math.cos(yr), lx = Math.cos(yr), lz = Math.sin(yr);
        return new Vec3d(getX() + p[0] * lx - p[1] * fx, getY() + p[2], getZ() + p[0] * lz - p[1] * fz);
    }

    @Override
    public boolean canAttackWithOwner(LivingEntity target, LivingEntity owner) {
        return !(target instanceof TameableEntity t && t.isTamed() && owner.getUuid().equals(t.getOwnerUuid()));
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!getWorld().isClient) {
            // it melts into a puddle (its death animation, then the puddle: LSEffects#melt)
            LSEffects.melt(this, getPos());
            playSound(LSSounds.SPLASH, 1.0f, 1.0f);
        }
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return false;
    }

    @Override
    public PassiveEntity createChild(ServerWorld world, PassiveEntity entity) {
        return null;
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        return ActionResult.PASS;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat("WhipDamage", damage);
        nbt.putInt("Sharpness", sharpness);
        nbt.putFloat("Mastery", mastery);
        nbt.putLong("Born", born());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        damage = nbt.contains("WhipDamage") ? nbt.getFloat("WhipDamage") : 4;
        sharpness = nbt.getInt("Sharpness");
        mastery = nbt.getFloat("Mastery");
        dataTracker.set(BORN, nbt.getLong("Born"));
    }

    /**
     * Fights its target: draws its next attack (see the class), gets where that attack needs it, and strikes; then
     * plays it through (CloneMoves: its sounds and its blow on their beats), its feet planted, facing where it began.
     */
    static class AttackGoal extends Goal {

        /** The whip as a plan: from the side or over the head, drawn when it begins. */
        private static final int WHIP = CloneMoves.SIDE;

        private final EntityLiquidClone clone;
        private int cooldown, repath;
        /** The attack it is getting into place for (-1: not drawn yet), how long it has been at it (ticks). */
        private int plan = -1, planTicks;
        /** The attack under way (-1: none), its ticks, its target, the yaw it faces. */
        private int kind = -1, at;
        private LivingEntity victim;
        private float yaw;

        AttackGoal(EntityLiquidClone clone) {
            this.clone = clone;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        private LivingEntity target() {
            LivingEntity t = clone.getTarget();
            return t != null && t.isAlive() && !(t instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) ? t : null;
        }

        @Override
        public boolean canStart() {
            return target() != null;
        }

        @Override
        public boolean shouldContinue() {
            if (kind >= 0) {
                return clone.isAlive();
            }
            LivingEntity t = target();
            return t != null && clone.squaredDistanceTo(t) < 32 * 32;
        }

        @Override
        public void start() {
            repath = 0;
            plan = -1;
        }

        @Override
        public void stop() {
            kind = -1;
            plan = -1;
            clone.getNavigation().stop();
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (kind >= 0) {
                play();
                return;
            }
            LivingEntity t = target();
            if (t == null) {
                return;
            }
            clone.getLookControl().lookAt(t, 30, 30);
            double d = Math.sqrt(clone.squaredDistanceTo(t));
            boolean sees = clone.getVisibilityCache().canSee(t);
            if (plan < 0) {
                plan = draw();
                planTicks = 0;
            }
            ++planTicks;
            move(t, d, sees);
            if (cooldown > 0) {
                --cooldown;
                return;
            }
            if (sees && ready(plan, d)) {
                begin(plan, t);
            } else if (planTicks > PLAN_TICKS) { // it can't get there (a wall behind it, a foe that keeps coming)
                if (sees && d <= REACH) {
                    begin(WHIP, t);
                } else {
                    plan = -1;
                }
            }
        }

        /** Its next attack, at random among those it has: the whip; the hammer, the javelin by its mastery. */
        private int draw() {
            float mastery = clone.mastery();
            boolean hammer = mastery >= HAMMER_AT, javelin = mastery >= JAVELIN_AT && clone.getOwner() instanceof PlayerEntity;
            int r = clone.random.nextInt(1 + (hammer ? 1 : 0) + (javelin ? 1 : 0));
            return r == 0 ? WHIP : r == 1 && hammer ? CloneMoves.HAMMER : CloneMoves.JAVELIN;
        }

        /** Whether it is where the attack k needs it, d blocks from its target. */
        private static boolean ready(int k, double d) {
            return switch (k) {
                case CloneMoves.HAMMER -> d <= HAMMER_REACH;
                case CloneMoves.JAVELIN -> d >= JAVELIN_MIN && d <= JAVELIN_RANGE;
                default -> d <= REACH;
            };
        }

        /**
         * Goes where its next attack needs it, d blocks from its target: 2.5 to 4 blocks for the whip, in contact for the
         * hammer, beyond 4.5 for the javelin (it backs off, quicker); towards its target while it doesn't see it.
         */
        private void move(LivingEntity t, double d, boolean sees) {
            double near = plan == CloneMoves.HAMMER ? 0 : plan == CloneMoves.JAVELIN ? JAVELIN_MIN : KEEP_MIN;
            double far = plan == CloneMoves.HAMMER ? HAMMER_IN : plan == CloneMoves.JAVELIN ? JAVELIN_RANGE - 2 : KEEP_MAX;
            if (repath > 0) {
                --repath;
            }
            if (d > far || !sees) {
                if (repath <= 0) {
                    repath = 8;
                    clone.getNavigation().startMovingTo(t, 1.2);
                }
            } else if (d < near) {
                if (repath <= 0) {
                    repath = 8;
                    boolean javelin = plan == CloneMoves.JAVELIN;
                    Vec3d away = clone.getPos().subtract(t.getPos()).multiply(1, 0, 1);
                    away = away.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : away.normalize();
                    Vec3d to = clone.getPos().add(away.multiply(javelin ? 3.5 : 2.5));
                    clone.getNavigation().startMovingTo(to.x, to.y, to.z, javelin ? 1.3 : 1.1);
                }
            } else if (!clone.getNavigation().isIdle()) {
                clone.getNavigation().stop();
            }
        }

        private void begin(int k, LivingEntity t) {
            if (k == WHIP) {
                k = clone.random.nextBoolean() ? CloneMoves.SIDE : CloneMoves.OVER;
            }
            plan = -1;
            kind = k;
            at = 0;
            victim = t;
            yaw = (float) (Math.toDegrees(Math.atan2(t.getZ() - clone.getZ(), t.getX() - clone.getX())) - 90);
            face();
            clone.getNavigation().stop();
            LSEffects.cloneAttack(clone, t, k, yaw);
            if (k == CloneMoves.HAMMER) { // 15F: its tung when the head sets behind (CloneMoves.SET)
                clone.playSound(LSSounds.CHARGE, 1.0f, 1.0f);
            }
        }

        private void face() {
            clone.setYaw(yaw);
            clone.setBodyYaw(yaw);
            clone.setHeadYaw(yaw);
        }

        /** A tick of the attack under way: its sounds and its blow on their beats. */
        private void play() {
            ++at;
            clone.getNavigation().stop();
            clone.setBodyYaw(yaw);
            clone.setYaw(yaw);
            LivingEntity t = victim != null && victim.isAlive() ? victim : null;
            if (t != null) {
                clone.getLookControl().lookAt(t, 30, 30);
            }
            switch (kind) {
                case CloneMoves.SIDE, CloneMoves.OVER -> {
                    boolean side = kind == CloneMoves.SIDE;
                    if (at == ticks(side ? CloneMoves.WHIP_SOUND_SIDE : CloneMoves.WHIP_SOUND_OVER)) {
                        clone.playSound(side ? LSSounds.WHIP_SIDE : LSSounds.WHIP_OVER, 1.0f, 1.0f);
                    }
                    if (at == ticks(CloneMoves.T1) && t != null && clone.squaredDistanceTo(t) <= (REACH + 1) * (REACH + 1) &&
                            clone.getVisibilityCache().canSee(t)) {
                        clone.strike(t, clone.whipDamage());
                        LSEffects.splash(clone, t.getPos().add(0, t.getHeight() * (side ? 0.5 : 0.9), 0), 0.5f);
                    }
                }
                case CloneMoves.HAMMER -> {
                    if (at == ticks(CloneMoves.HIT)) {
                        slam();
                    } else if (at == ticks(CloneMoves.MELT)) {
                        clone.playSound(LSSounds.MELT, 1.0f, 1.0f); // 19 / 2C: the hammer melts back
                    }
                }
                default -> {
                    if (at == ticks(CloneMoves.TFJ)) {
                        clone.playSound(LSSounds.FORM, 1.0f, 1.0f);
                    } else if (at == ticks(CloneMoves.TR)) {
                        throwJavelin(t);
                    }
                }
            }
            if (at >= ticks(CloneMoves.duration(kind))) {
                kind = -1;
                cooldown = 6;
            }
        }

        private static int ticks(double s) {
            return (int) Math.round(s * 20);
        }

        /** The hammer's head on the ground in front: the foes round it hurt and thrown back, its crown, its sound. */
        private void slam() {
            Vec3d impact = clone.toWorld(CloneMoves.IMPACT, yaw);
            Vec3d fwd = new Vec3d(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
            float dmg = clone.whipDamage() * HAMMER_DAMAGE;
            for (LivingEntity e : clone.getWorld().getEntitiesByClass(LivingEntity.class,
                    new Box(impact, impact).expand(1.8, 2, 1.8), clone::foe)) {
                clone.strike(e, dmg);
                Vec3d out = new Vec3d(e.getX() - impact.x, 0, e.getZ() - impact.z);
                out = out.lengthSquared() < 1e-6 ? fwd : out.add(fwd).normalize();
                LSHelper.push(e, out, 0.35, 0.45);
            }
            LSEffects.cloneSlam(clone, impact, 1.6f);
            LSHelper.play(clone, impact, LSSounds.SLAM, 1.0f, 1.0f);
        }

        /** The javelin leaves the sling, at its target (through the foes, like the player's), its sound. */
        private void throwJavelin(LivingEntity t) {
            if (!(clone.getOwner() instanceof PlayerEntity owner)) {
                return;
            }
            Vec3d from = clone.toWorld(new CloneMoves.Sling(CloneMoves.JAVELIN).end(CloneMoves.TR), yaw);
            Vec3d to = t != null ? t.getPos().add(0, t.getHeight() * 0.6, 0) :
                    clone.toWorld(new double[] { 0, -8, 1 }, yaw);
            clone.getWorld().spawnEntity(EntityLiquidJavelin.ofClone(clone.getWorld(), owner, from, to,
                    clone.whipDamage() * JAVELIN_DAMAGE));
            clone.playSound(LSSounds.THROW, 1.0f, 1.0f);
        }

    }

}
