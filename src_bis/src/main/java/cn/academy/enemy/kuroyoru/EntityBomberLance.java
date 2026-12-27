package cn.academy.enemy.kuroyoru;

import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.enemy.sogiita.GunhaParticles;
import cn.academy.entity.ACEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A lance of compressed nitrogen fired by a palm of Kuroyoru Umidori, or by the cyborg arm of a player (not part of the
 * original mod). It flies straight, and hurts what it runs into, never the blocks. The great one (pierce) goes through
 * everybody on its way and bursts against the first wall. Vector Manipulation sends it back. Never saved.
 */
public class EntityBomberLance extends ProjectileEntity implements IVecReflectable {

    public static final RegistryKey<DamageType> DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, AcademyCraft.id("bomber_lance"));
    /** White, a little blue: the color of her nitrogen. */
    public static final int WHITE = 0xF4F9FF, PALE = 0xCFE6FF;
    /** Its length for a radius of 1, where the entity is along it (from its tail). */
    public static final float LENGTH = 13, MIDDLE = 0.7f;

    /** How thick it is: its radius (blocks). */
    private static final TrackedData<Float> SIZE = DataTracker.registerData(EntityBomberLance.class, TrackedDataHandlerRegistry.FLOAT);

    private float damage = 6, splashRadius, splashDamage;
    private int life = 46;
    private boolean pierce, relentless;
    private final Set<Integer> pierced = new HashSet<>();
    /** Where its tail was when it was fired: what stands between there and its middle is hit too. */
    @Nullable
    private Vec3d tail;

    public EntityBomberLance(EntityType<? extends EntityBomberLance> type, World world) {
        super(type, world);
    }

    public EntityBomberLance(World world, LivingEntity owner, float size, float damage) {
        this(ACEntities.BOMBER_LANCE, world);
        setOwner(owner);
        this.damage = damage;
        dataTracker.set(SIZE, size);
    }

    /** It bursts where it lands: what is around is hurt too (less and less up to radius blocks). */
    public EntityBomberLance splash(float radius, float damage) {
        splashRadius = radius;
        splashDamage = damage;
        return this;
    }

    /** It goes through what it hits. */
    public EntityBomberLance pierce() {
        pierce = true;
        return this;
    }

    /** It hurts even right after another blow (the cyborg arm of a player strikes with him). */
    public EntityBomberLance relentless() {
        relentless = true;
        return this;
    }

    /** How long it flies (ticks). */
    public EntityBomberLance life(int ticks) {
        life = ticks;
        return this;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(SIZE, 0.1f);
    }

    public float getSize() {
        return dataTracker.get(SIZE);
    }

    private boolean isGreat() {
        return getSize() > 0.3f;
    }

    /**
     * Fires it: its tail at a point, flying along a direction (a unit vector) at speed blocks a tick. If there is a wall in
     * between, it starts against the wall.
     */
    public void launch(Vec3d tail, Vec3d dir, double speed) {
        Vec3d at = tail.add(dir.multiply(getSize() * LENGTH * MIDDLE));
        BlockHitResult wall = getWorld().raycast(new RaycastContext(tail, at, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, this));
        if (wall.getType() != HitResult.Type.MISS) {
            at = wall.getPos().subtract(dir.multiply(0.05));
        }
        setPosition(at.x, at.y - getHeight() / 2, at.z);
        setVelocity(dir.multiply(speed));
        ProjectileUtil.setRotationFromVelocity(this, 1);
        this.tail = tail;
    }

    private Vec3d middle() {
        return getPos().add(0, getHeight() / 2, 0);
    }

    @Override
    public void tick() {
        super.tick();
        World w = getWorld();
        if (!w.isClient && age > life) {
            fade();
            return;
        }
        Vec3d from = middle(), to = from.add(getVelocity());
        if (tail != null) {
            from = tail;
            tail = null;
        }
        BlockHitResult wall = w.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, this));
        if (wall.getType() != HitResult.Type.MISS) {
            to = wall.getPos();
        }
        for (EntityHitResult hit : hits(from, to)) {
            if (pierce) {
                if (!w.isClient && pierced.add(hit.getEntity().getId())) {
                    hurt(hit.getEntity(), damage);
                }
            } else {
                hitOrDeflect(hit);
                if (isRemoved()) {
                    return;
                }
            }
        }
        if (wall.getType() != HitResult.Type.MISS) {
            hitOrDeflect(wall);
            if (isRemoved()) {
                return;
            }
        }
        Vec3d v = getVelocity();
        setPosition(getX() + v.x, getY() + v.y, getZ() + v.z);
        ProjectileUtil.setRotationFromVelocity(this, 0.5f);
        if (w.isClient) {
            trail();
        }
    }

    /** What is on its way, the nearest first. */
    private List<EntityHitResult> hits(Vec3d from, Vec3d to) {
        double margin = Math.max(0.25, getSize() * 1.3);
        List<EntityHitResult> out = new ArrayList<>();
        for (Entity e : getWorld().getOtherEntities(this, new Box(from, to).expand(margin + 0.5), this::canHit)) {
            Box b = e.getBoundingBox().expand(margin);
            Vec3d at = b.contains(from) ? from : b.raycast(from, to).orElse(null);
            if (at != null) {
                out.add(new EntityHitResult(e, at));
            }
        }
        out.sort(Comparator.comparingDouble(h -> h.getPos().squaredDistanceTo(from)));
        return out;
    }

    @Override
    protected boolean canHit(Entity e) {
        return super.canHit(e) && !e.noClip && !(e instanceof EntityBomberLance) && e != getOwner() &&
                !(getOwner() instanceof EntityKuroyoru k && e instanceof LivingEntity l && !k.canHurt(l));
    }

    private boolean hurt(Entity e, float amount) {
        DamageSource src = getDamageSources().create(DAMAGE, this, getOwner());
        if (isGreat() && e instanceof PlayerEntity p && p.isBlocking()) {   // too much for a shield
            p.disableShield();
            amount *= 0.5f;
        }
        if (relentless) {
            e.timeUntilRegen = 0;
        }
        return e.damage(src, amount);
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (!getWorld().isClient) {
            hurt(hit.getEntity(), damage);
            pierced.add(hit.getEntity().getId());
            burst(hit.getPos());
        }
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!getWorld().isClient) {
            burst(hit.getPos());
        }
    }

    /** The nitrogen bursts out. */
    private void burst(Vec3d p) {
        if (getWorld() instanceof ServerWorld w) {
            float s = getSize();
            if (splashRadius > 0) {
                splash(w, p);
            }
            if (isGreat()) {
                GunhaParticles.explosion(w, p, 1.7f, 12, 1.5, WHITE);
                GunhaParticles.explosion(w, p, 1.1f, 8, 2.2, PALE);
                GunhaParticles.sparks(w, p, 34, 0.9, WHITE);
                w.spawnParticles(ParticleTypes.GUST_EMITTER_LARGE, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                w.playSound(null, p.x, p.y, p.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 3, 0.8f);
                w.playSound(null, p.x, p.y, p.z, SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), SoundCategory.HOSTILE, 3, 0.6f);
            } else {
                w.spawnParticles(GunhaParticles.burst(WHITE, s * 4.5f), p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0);
                w.spawnParticles(GunhaParticles.spark(PALE, 0.09f), p.x, p.y, p.z, 8, 0.08, 0.08, 0.08, 0.18);
                w.playSound(null, p.x, p.y, p.z, SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), SoundCategory.HOSTILE, 0.5f,
                        1.5f + random.nextFloat() * 0.3f);
            }
        }
        discard();
    }

    private void splash(ServerWorld w, Vec3d p) {
        Box around = new Box(p, p).expand(splashRadius);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, around, this::canHit)) {
            Vec3d to = e.getPos().add(0, e.getHeight() / 2, 0).subtract(p);
            double k = 1 - to.length() / (splashRadius + e.getWidth() / 2);
            if (k <= 0 || pierced.contains(e.getId())) {
                continue;
            }
            if (hurt(e, (float) (splashDamage * Math.min(1, 0.35 + k))) && !VecReflection.reflects(e)) {
                double res = 1 - MathHelper.clamp(e.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE), 0, 1);
                Vec3d push = to.lengthSquared() < 1e-4 ? Vec3d.ZERO : to.normalize().multiply(0.35 * splashRadius * k * res);
                e.setVelocity(e.getVelocity().multiply(0.4).add(push.x, Math.max(push.y, 0.25 * res), push.z));
                e.velocityModified = true;
            }
        }
    }

    /** It ends in the air: the nitrogen scatters. */
    private void fade() {
        if (getWorld() instanceof ServerWorld w) {
            Vec3d p = middle();
            w.spawnParticles(GunhaParticles.smoke(WHITE, getSize() * 2.5f), p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.02);
        }
        discard();
    }

    /** Client: a trail of white vapor. */
    private void trail() {
        float s = getSize();
        Vec3d p = middle(), v = getVelocity();
        int n = isGreat() ? 5 : 1;
        for (int i = 0; i < n; ++i) {
            double f = random.nextDouble();
            getWorld().addParticle(GunhaParticles.smoke(random.nextInt(3) == 0 ? PALE : WHITE, s * (1.6f + random.nextFloat())),
                    p.x - v.x * f + random.nextGaussian() * s * 0.6, p.y - v.y * f + random.nextGaussian() * s * 0.6,
                    p.z - v.z * f + random.nextGaussian() * s * 0.6, v.x * 0.04, v.y * 0.04, v.z * 0.04);
        }
    }

    /** Sent back by a Vector Reflection: it is the reflecting player's now (it can hit the one who fired it). */
    @Override
    public void onVecReflected(PlayerEntity by) {
        setOwner(by);
        pierced.clear();
        life = Math.max(life, age + 40);
    }

    @Override
    public void onSpawnPacket(EntitySpawnS2CPacket packet) {
        super.onSpawnPacket(packet);
        setVelocity(packet.getVelocityX(), packet.getVelocityY(), packet.getVelocityZ());
        ProjectileUtil.setRotationFromVelocity(this, 1);
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 160 * 160;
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
        nbt.putFloat("Size", getSize());
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Damage")) {
            damage = nbt.getFloat("Damage");
        }
        if (nbt.contains("Size")) {
            dataTracker.set(SIZE, nbt.getFloat("Size"));
        }
    }

}
