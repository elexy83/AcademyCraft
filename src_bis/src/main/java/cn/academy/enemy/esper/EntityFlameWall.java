package cn.academy.enemy.esper;

import cn.academy.ability.vanilla.vecmanip.skill.EntityAffection;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.enemy.sogiita.GunhaParticles;
import cn.academy.entity.ACEntities;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A wall of flames raised by a pyrokinetic gang leader (not part of the original mod), between him and his target. It
 * faces its yaw (from the leader to the target) and stretches across it; it rises, burns those who cross it (damage
 * every half second, set on fire, pushed out on their side) for a few seconds, then dies down. It never places fire
 * blocks and spares the rogue espers. Never saved. VecManip doesn't move it (not a projectile); a player whose Vector
 * Reflection is on crosses it (the burn is absorbed, he isn't pushed out).
 */
public class EntityFlameWall extends Entity implements EntityAffection.Unaffected {

    private static final TrackedData<Float> WIDTH = DataTracker.registerData(EntityFlameWall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> HEIGHT = DataTracker.registerData(EntityFlameWall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> LIFE = DataTracker.registerData(EntityFlameWall.class, TrackedDataHandlerRegistry.INTEGER);

    @Nullable
    private UUID owner;
    private float damage = 2, fireSeconds = 4;

    public EntityFlameWall(EntityType<? extends EntityFlameWall> type, World world) {
        super(type, world);
        noClip = true;
    }

    public EntityFlameWall(World world, @Nullable Entity owner, double x, double y, double z, float yaw, float width,
                           float height, int life, float damage, float fireSeconds) {
        this(ACEntities.FLAME_WALL, world);
        refreshPositionAndAngles(x, y, z, yaw, 0);
        this.owner = owner == null ? null : owner.getUuid();
        this.damage = damage;
        this.fireSeconds = fireSeconds;
        dataTracker.set(WIDTH, width);
        dataTracker.set(HEIGHT, height);
        dataTracker.set(LIFE, life);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(WIDTH, 5f);
        builder.add(HEIGHT, 2.5f);
        builder.add(LIFE, 100);
    }

    public float getWallWidth() {
        return dataTracker.get(WIDTH);
    }

    public float getWallHeight() {
        return dataTracker.get(HEIGHT);
    }

    public int getLife() {
        return dataTracker.get(LIFE);
    }

    /** Along the wall (unit, horizontal): across the direction it faces. */
    public Vec3d along() {
        float a = getYaw() * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(MathHelper.cos(a), 0, MathHelper.sin(a));
    }

    /** How high its flames are (0 to 1): they rise in a third of a second, and die down in the last 0.6 s. */
    public float rise(float tickDelta) {
        float t = age + tickDelta;
        return smooth(t / 6) * smooth((getLife() - t) / 12);
    }

    /** Water goes through it: it dies down now. */
    public void douse() {
        if (age + 12 < getLife()) {
            dataTracker.set(LIFE, age + 12);
            getWorld().playSound(null, getX(), getY() + 1, getZ(), SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, 1, 1.2f);
        }
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            clientTick();
            return;
        }
        if (age >= getLife()) {
            discard();
            return;
        }
        if (age % 10 == 0) {
            burn((ServerWorld) getWorld());
        }
        if (age % 16 == 0) {
            getWorld().playSound(null, getX(), getY() + 1, getZ(), SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.HOSTILE,
                    1.6f, 0.7f + random.nextFloat() * 0.4f);
        }
    }

    /** Those in the flames: damage, set on fire, pushed out on the side they came from. */
    private void burn(ServerWorld w) {
        float hw = getWallWidth() / 2, h = getWallHeight() * rise(0);
        if (h < 0.4f) {
            return;
        }
        Entity src = owner == null ? null : w.getEntity(owner);
        DamageSource ds = getDamageSources().create(PyrokinesisPower.DAMAGE, this, src);
        Vec3d a = along(), f = Vec3d.fromPolar(0, getYaw());
        for (LivingEntity le : w.getEntitiesByClass(LivingEntity.class, getWallBox(),
                x -> x.isAlive() && !(x instanceof EntityRogueEsper) && !x.isSpectator())) {
            Vec3d d = le.getPos().subtract(getPos());
            double al = d.dotProduct(a), ac = d.dotProduct(f), r = le.getWidth() / 2;
            if (Math.abs(al) > hw + r || Math.abs(ac) > 0.5 + r || le.getY() > getY() + h ||
                    le.getY() + le.getHeight() < getY() - 0.5) {
                continue;
            }
            if (le.damage(ds, damage) && !le.isFireImmune()) {
                le.setOnFireFor(fireSeconds);
            }
            if (VecReflection.reflects(le)) {
                continue;
            }
            double side = ac >= 0 ? 1 : -1;
            le.addVelocity(f.x * side * 0.45, 0.12, f.z * side * 0.45);
            le.velocityModified = true;
        }
    }

    public Box getWallBox() {
        double hw = getWallWidth() / 2 + 0.6;
        return new Box(getX() - hw, getY() - 0.5, getZ() - hw, getX() + hw, getY() + getWallHeight() + 0.5, getZ() + hw);
    }

    @Override
    public Box getVisibilityBoundingBox() {
        return getWallBox();
    }

    /** Client: flames and embers rising along it, smoke over it. */
    private void clientTick() {
        float rise = rise(0);
        if (rise < 0.05f) {
            return;
        }
        World w = getWorld();
        Random r = random;
        float hw = getWallWidth() / 2, h = getWallHeight() * rise;
        Vec3d a = along();
        for (int i = 0; i < 4; ++i) {
            double s = (r.nextDouble() * 2 - 1) * hw;
            double x = getX() + a.x * s + r.nextGaussian() * 0.08, z = getZ() + a.z * s + r.nextGaussian() * 0.08;
            w.addParticle(ParticleTypes.FLAME, x, getY() + r.nextDouble() * h * 0.7, z, 0, 0.03 + r.nextDouble() * 0.05, 0);
        }
        if (r.nextInt(2) == 0) {
            double s = (r.nextDouble() * 2 - 1) * hw;
            w.addParticle(GunhaParticles.spark(PyrokinesisPower.EMBER, 0.06f), getX() + a.x * s, getY() + h * 0.5,
                    getZ() + a.z * s, r.nextGaussian() * 0.02, 0.08 + r.nextDouble() * 0.06, r.nextGaussian() * 0.02);
        }
        if (r.nextInt(2) == 0) {
            double s = (r.nextDouble() * 2 - 1) * hw;
            w.addParticle(ParticleTypes.LARGE_SMOKE, getX() + a.x * s, getY() + h, getZ() + a.z * s, 0, 0.04, 0);
        }
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 128 * 128;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isImmuneToExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public PistonBehavior getPistonBehavior() {
        return PistonBehavior.IGNORE;
    }

    @Override
    public boolean doesRenderOnFire() {
        return false;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        owner = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
        damage = nbt.getFloat("Damage");
        fireSeconds = nbt.getFloat("Fire");
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        if (owner != null) {
            nbt.putUuid("Owner", owner);
        }
        nbt.putFloat("Damage", damage);
        nbt.putFloat("Fire", fireSeconds);
    }

}
