package cn.academy.enemy.baba;

import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.entity.ACEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import org.jetbrains.annotations.Nullable;

/**
 * A missile of the Type: Mantis (not part of the original mod): out of a port of the pod on its back, it rises, then
 * homes in on its target and bursts (hurting what stands around it, without breaking blocks). On a target up high (on a pile of containers, on the
 * crane) it falls from above, and finds its way between the beams.
 */
public class EntityMantisMissile extends ThrownEntity implements IVecReflectable {

    private static final double SPEED = 0.85;

    @Nullable
    private LivingEntity target;
    /** Sent back by a Vector Reflection: it no longer spares the Mantis' side. */
    private boolean reflected;
    /** From how far above it falls on its target (0: straight at it, its target is not up high). */
    private double fall;

    public EntityMantisMissile(EntityType<? extends EntityMantisMissile> type, World world) {
        super(type, world);
    }

    public EntityMantisMissile(World world, LivingEntity owner, LivingEntity target) {
        super(ACEntities.MANTIS_MISSILE, owner, world);
        this.target = target;
        if (target.getY() - owner.getY() > EntityMantis.STRIKE_HIGH) {
            Vec3d head = target.getEyePos();
            fall = Math.max(1, world.raycast(new RaycastContext(head, head.add(0, 7, 0), RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, target)).getPos().y - head.y - 1);
        }
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected double getGravity() {
        return age < 8 ? 0.04 : 0;
    }

    @Override
    protected boolean canHit(Entity entity) {
        return super.canHit(entity) && !(entity instanceof EntityMantisMissile || !reflected && EntityMantis.isAlly(entity) &&
                !cn.academy.ability.vanilla.mentalout.MentalOutHelper.turnedAgainst(entity, getOwner()));
    }

    /** Sent back by a Vector Reflection: it stops homing in, and flies on as the reflecting player's. */
    @Override
    public void onVecReflected(PlayerEntity by) {
        target = null;
        reflected = true;
        setOwner(by);
    }

    @Override
    public void onVecStopped(PlayerEntity by) {
        target = null;
    }

    @Override
    public void tick() {
        if (!getWorld().isClient && age >= 8 && target != null && target.isAlive()) {
            Vec3d want = target.getPos().add(0, target.getHeight() * 0.5, 0).subtract(getPos());
            if (fall > 0) {
                want = open(want.add(0, Math.min(fall, want.horizontalLength()), 0));
            }
            if (want.lengthSquared() > 1e-4) {
                Vec3d v = getVelocity().lerp(want.normalize().multiply(SPEED), 0.2);
                setVelocity(v.lengthSquared() > 1e-6 ? v.normalize().multiply(SPEED) : v);
                velocityDirty = true;
            }
        }
        super.tick();
        if (getWorld().isClient) {
            getWorld().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            getWorld().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
        } else if (age > 110) {
            burst();
        }
    }

    /** The way nearest to the wanted one where nothing stands in the next blocks. */
    private Vec3d open(Vec3d want) {
        double l = Math.min(7, want.length());
        Vec3d w = want.normalize(), side = Math.abs(w.y) > 0.99 ? new Vec3d(1, 0, 0) : new Vec3d(-w.z, 0, w.x).normalize(), up = side.crossProduct(w);
        for (int i = 0; i <= 24; ++i) {   // straight, then 25, 50 and 75 degrees aside, all around
            double a = (i + 7) / 8 * 0.44, b = i * Math.PI / 4;
            Vec3d v = w.multiply(Math.cos(a)).add(up.multiply(Math.cos(b) * Math.sin(a))).add(side.multiply(Math.sin(b) * Math.sin(a)));
            if (open(0, v.multiply(l)) && (l < 3 || open(0.5, v.multiply(l)) && open(-0.5, v.multiply(l)))) {
                return v;
            }
        }
        return want;
    }

    private boolean open(double up, Vec3d v) {
        Vec3d p = getPos().add(0, up, 0);
        return getWorld().raycast(new RaycastContext(p, p.add(v), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this)).getType() ==
                HitResult.Type.MISS;
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (!getWorld().isClient) {
            burst();
        }
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!getWorld().isClient) {
            burst();
        }
    }

    /** The burst: it hurts and throws back what stands within 2.5 blocks (not the Mantis' side). */
    private void burst() {
        if (getWorld() instanceof ServerWorld world) {
            LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
            for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(2.5),
                    e -> e.isAlive() && canHit(e))) {
                double d = e.distanceTo(this);
                if (d > 2.8 || Explosion.getExposure(getPos(), e) == 0) {
                    continue;   // (too far, or behind a wall)
                }
                if (e.damage(getDamageSources().explosion(this, owner), (float) (7 * (1 - d / 3.5)) + 1)) {
                    Vec3d push = e.getPos().subtract(getPos());
                    if (push.lengthSquared() > 1e-4) {
                        push = push.normalize();
                        e.addVelocity(push.x * 0.6, 0.35, push.z * 0.6);
                        e.velocityModified = true;
                    }
                }
            }
            world.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE,
                    0.9f, 1.4f);
        }
        discard();
    }

}
