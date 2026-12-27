package cn.academy.enemy.esper;

import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.enemy.sogiita.GunhaParticles;
import cn.academy.entity.ACEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * A homing fireball of a pyrokinetic rogue esper (not part of the original mod). It flies at a constant speed and turns
 * toward its target a few degrees a tick until it has gone past it, then flies straight on. It burns what it hits
 * (never the blocks), goes out in water, and a hit (a punch, an arrow) puts it out. Never saved.
 */
public class EntityEsperFireball extends ProjectileEntity implements IVecReflectable {

    private static final TrackedData<Float> SIZE = DataTracker.registerData(EntityEsperFireball.class, TrackedDataHandlerRegistry.FLOAT);

    private float damage = 4, fireSeconds = 3, turnDeg = 3;
    private double speed = 0.5;
    private int life = 70;
    private boolean homing;
    @Nullable
    private LivingEntity target;

    public EntityEsperFireball(EntityType<? extends EntityEsperFireball> type, World world) {
        super(type, world);
    }

    /**
     * A fireball of owner chasing target (null: straight), with its damage, the seconds it sets on fire, how much it
     * turns (degrees a tick), its speed (blocks a tick) and its size (the radius drawn, blocks).
     */
    public EntityEsperFireball(World world, LivingEntity owner, @Nullable LivingEntity target, float damage,
                               float fireSeconds, float turnDeg, double speed, float size) {
        this(ACEntities.ESPER_FIREBALL, world);
        setOwner(owner);
        this.target = target;
        this.homing = target != null;
        this.damage = damage;
        this.fireSeconds = fireSeconds;
        this.turnDeg = turnDeg;
        this.speed = speed;
        dataTracker.set(SIZE, size);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(SIZE, 0.34f);
    }

    public float getSize() {
        return dataTracker.get(SIZE);
    }

    /** Puts it at a point (its center) flying along a direction. */
    public void launch(Vec3d from, Vec3d dir) {
        setPosition(from.x, from.y - getHeight() / 2, from.z);
        setVelocity(dir.normalize().multiply(speed));
        ProjectileUtil.setRotationFromVelocity(this, 1);
    }

    @Override
    public void tick() {
        super.tick();
        World w = getWorld();
        if (!w.isClient) {
            if (age > life) {
                burst(false);
                return;
            }
            if (isTouchingWater()) {
                fizzle();
                return;
            }
            steer();
        }
        HitResult hit = ProjectileUtil.getCollision(this, this::canHit);
        if (hit.getType() != HitResult.Type.MISS) {
            hitOrDeflect(hit);
            if (isRemoved()) {
                return;
            }
        }
        Vec3d v = getVelocity();
        setPosition(getX() + v.x, getY() + v.y, getZ() + v.z);
        ProjectileUtil.setRotationFromVelocity(this, 0.2f);
        if (w.isClient) {
            trail();
        }
    }

    /** Sent back by a Vector Reflection: it flies straight on, as the reflecting player's (it can hit the gang). */
    @Override
    public void onVecReflected(PlayerEntity by) {
        homing = false;
        target = null;
        setOwner(by);
    }

    @Override
    public void onVecStopped(PlayerEntity by) {
        homing = false;
        target = null;
    }

    /** Turns toward the target, until it has gone past it. */
    private void steer() {
        if (!homing) {
            return;
        }
        LivingEntity t = target;
        if (t == null || !t.isAlive() || t.getWorld() != getWorld()) {
            homing = false;
            return;
        }
        Vec3d to = t.getPos().add(0, t.getHeight() * 0.55, 0).subtract(getPos().add(0, getHeight() / 2, 0));
        Vec3d v = getVelocity();
        if (to.lengthSquared() < 1e-4 || v.lengthSquared() < 1e-8) {
            return;
        }
        Vec3d d = v.normalize(), want = to.normalize();
        if (d.dotProduct(want) < 0) {   // gone past: it flies straight on
            homing = false;
            return;
        }
        setVelocity(turn(d, want, turnDeg).multiply(speed));
        velocityDirty = true;
    }

    /** The unit vector a turned toward the unit vector b, by at most maxDeg degrees. */
    public static Vec3d turn(Vec3d a, Vec3d b, double maxDeg) {
        double ang = Math.acos(MathHelper.clamp(a.dotProduct(b), -1, 1)), max = Math.toRadians(maxDeg);
        if (ang <= max) {
            return b;
        }
        double s = Math.sin(ang);
        if (s < 1e-6) {
            return a;
        }
        double k = max / ang;
        return a.multiply(Math.sin((1 - k) * ang) / s).add(b.multiply(Math.sin(k * ang) / s)).normalize();
    }

    @Override
    protected boolean canHit(Entity entity) {
        return super.canHit(entity) && !entity.noClip && !(entity instanceof EntityEsperFireball) &&
                !EntityRogueEsper.allies(getOwner(), entity);
    }

    /** It can be struck (the crosshair finds it). */
    @Override
    public boolean canHit() {
        return true;
    }

    @Override
    public float getTargetingMargin() {
        return 0.6f;
    }

    /** Struck (a punch, an arrow, lava): it goes out. */
    @Override
    public boolean damage(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) {
            return false;
        }
        if (!getWorld().isClient && !isRemoved()) {
            burst(true);
        }
        return true;
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (getWorld().isClient) {
            return;
        }
        Entity t = hit.getEntity();
        Entity owner = getOwner();
        DamageSource src = getDamageSources().create(owner == null ? DamageTypes.UNATTRIBUTED_FIREBALL : DamageTypes.FIREBALL,
                this, owner);
        if (t.damage(src, damage) && !t.isFireImmune()) {   // a shield stops the fire too
            t.setOnFireFor(fireSeconds);
        }
        burst(false);
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!getWorld().isClient) {
            burst(false);
        }
    }

    /** Bursts in flames (struck: just goes out in a puff of smoke). */
    private void burst(boolean struck) {
        if (getWorld() instanceof ServerWorld w) {
            double x = getX(), y = getY() + getHeight() / 2, z = getZ();
            float s = getSize();
            if (struck) {
                w.spawnParticles(ParticleTypes.SMOKE, x, y, z, 10, 0.15, 0.15, 0.15, 0.03);
                w.spawnParticles(GunhaParticles.spark(PyrokinesisPower.EMBER, 0.08f), x, y, z, 8, 0.1, 0.1, 0.1, 0.12);
                w.playSound(null, x, y, z, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, 0.6f, 1.8f);
            } else {
                w.spawnParticles(GunhaParticles.burst(PyrokinesisPower.FLAME, s * 1.7f), x, y, z, 4, 0.2, 0.2, 0.2, 0);
                w.spawnParticles(GunhaParticles.burst(PyrokinesisPower.EMBER, s * 1.1f), x, y, z, 3, 0.25, 0.25, 0.25, 0);
                w.spawnParticles(GunhaParticles.spark(PyrokinesisPower.EMBER, 0.1f), x, y, z, 14, 0.1, 0.1, 0.1, 0.2);
                w.spawnParticles(ParticleTypes.SMOKE, x, y, z, 8, 0.25, 0.25, 0.25, 0.02);
                w.playSound(null, x, y, z, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.HOSTILE, 0.9f, 1.25f);
                w.playSound(null, x, y, z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 0.35f, 1.8f);
            }
        }
        discard();
    }

    /** Goes out in water: steam, a hiss. */
    private void fizzle() {
        if (getWorld() instanceof ServerWorld w) {
            w.spawnParticles(ParticleTypes.CLOUD, getX(), getY() + getHeight() / 2, getZ(), 8, 0.2, 0.2, 0.2, 0.03);
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, 0.7f, 1.4f);
        }
        discard();
    }

    /** Client: puffs of flame left behind, smoke, embers. */
    private void trail() {
        World w = getWorld();
        Random r = random;
        float s = getSize();
        Vec3d v = getVelocity();
        double x = getX(), y = getY() + getHeight() / 2, z = getZ();
        w.addParticle(GunhaParticles.burst(r.nextBoolean() ? PyrokinesisPower.FLAME : PyrokinesisPower.EMBER,
                        s * (0.5f + r.nextFloat() * 0.3f)),
                x - v.x * 0.4 + r.nextGaussian() * 0.05, y - v.y * 0.4 + r.nextGaussian() * 0.05,
                z - v.z * 0.4 + r.nextGaussian() * 0.05, 0, 0, 0);
        if (r.nextInt(2) == 0) {
            w.addParticle(ParticleTypes.SMOKE, x - v.x * 0.8, y - v.y * 0.8, z - v.z * 0.8, 0, 0.01, 0);
        }
        if (r.nextInt(2) == 0) {
            w.addParticle(ParticleTypes.FLAME, x + r.nextGaussian() * 0.08, y + r.nextGaussian() * 0.08,
                    z + r.nextGaussian() * 0.08, -v.x * 0.1, -v.y * 0.1, -v.z * 0.1);
        }
        if (r.nextInt(3) == 0) {
            w.addParticle(GunhaParticles.spark(PyrokinesisPower.EMBER, 0.05f), x, y, z, r.nextGaussian() * 0.04,
                    r.nextGaussian() * 0.04, r.nextGaussian() * 0.04);
        }
    }

    @Override
    public void onSpawnPacket(EntitySpawnS2CPacket packet) {
        super.onSpawnPacket(packet);
        setVelocity(packet.getVelocityX(), packet.getVelocityY(), packet.getVelocityZ());
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 128 * 128;
    }

    @Override
    public float getBrightnessAtEyes() {
        return 1;
    }

    @Override
    public boolean doesRenderOnFire() {
        return false;
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat("Damage", damage);
        nbt.putFloat("Fire", fireSeconds);
        nbt.putFloat("Size", getSize());
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        damage = nbt.getFloat("Damage");
        fireSeconds = nbt.getFloat("Fire");
        if (nbt.contains("Size")) {
            dataTracker.set(SIZE, nbt.getFloat("Size"));
        }
    }

}
