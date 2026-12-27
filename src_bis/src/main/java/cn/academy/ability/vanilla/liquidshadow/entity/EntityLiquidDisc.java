package cn.academy.ability.vanilla.liquidshadow.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.skill.RicochetDisc;
import cn.academy.entity.ACEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;

/**
 * The disc of Ricochet Disc: it flies straight; hitting a target, it ricochets to the nearest other target it can see
 * (12 blocks, a few times), slower, steering toward it (on both sides: the target is synced, so the client follows the
 * same path instead of overshooting); it stops on a block (EntityLiquidThrown). After 5 seconds without a block, it
 * falls.
 */
public class EntityLiquidDisc extends EntityLiquidThrown {

    private static final TrackedData<Integer> TARGET =
            DataTracker.registerData(EntityLiquidDisc.class, TrackedDataHandlerRegistry.INTEGER);

    /** The speed of the throw, and of a ricochet (blocks per tick). */
    private static final double SPEED = 1.5, RICOCHET_SPEED = 0.9, SEEK_RANGE = 12;

    private final Set<Integer> hit = new HashSet<>();
    private int bounces;

    public EntityLiquidDisc(EntityType<? extends EntityLiquidDisc> type, World world) {
        super(type, world);
    }

    public EntityLiquidDisc(World world, PlayerEntity owner, float damage, int bounces, int punch) {
        super(ACEntities.LIQUID_DISC, world, owner);
        this.damage = damage;
        this.bounces = bounces;
        this.punch = punch;
        Vec3d look = owner.getRotationVec(1);
        setPosition(owner.getEyePos().add(look.multiply(0.8)).add(0, -0.3, 0));
        setVelocity(look.multiply(SPEED));
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(TARGET, -1);
    }

    @Override
    protected double getGravity() {
        return age > 100 ? 0.05 : 0;
    }

    @Override
    public void tick() {
        steer();
        super.tick();
    }

    /** Sent back by a Vector Reflection: no more ricochets, it no longer heads for its target. */
    @Override
    public void onVecReflected(PlayerEntity by) {
        super.onVecReflected(by);
        bounces = 0;
        dataTracker.set(TARGET, -1); // on both sides: the client stops steering at once
    }

    @Override
    public void onVecStopped(PlayerEntity by) {
        bounces = 0;
        dataTracker.set(TARGET, -1);
    }

    /** After a ricochet: heads for the target while it lives. */
    private void steer() {
        int id = dataTracker.get(TARGET);
        if (id < 0 || grounded()) {
            return;
        }
        Entity target = getWorld().getEntityById(id);
        if (target == null || !target.isAlive()) {
            if (!getWorld().isClient) {
                dataTracker.set(TARGET, -1);
            }
            return;
        }
        Vec3d to = target.getPos().add(0, target.getHeight() * 0.5, 0).subtract(getPos());
        if (to.lengthSquared() > 1e-6) {
            setVelocity(to.normalize().multiply(RICOCHET_SPEED));
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult result) {
        super.onEntityHit(result);
        Entity target = result.getEntity();
        if (getWorld().isClient || grounded() || hit.contains(target.getId()) || !(getOwner() instanceof PlayerEntity owner) ||
                !strikes(owner, target)) {
            return;
        }
        hit.add(target.getId());
        AbilityContext.of(owner, RicochetDisc.INSTANCE).attack(target, damage);
        Vec3d v = getVelocity();
        if (punch > 0 && v.lengthSquared() > 1e-6) {
            LSHelper.push(target, v.normalize(), 0.6 * punch, 0.1);
        }
        LSEffects.splash(this, getPos(), 0.4f);
        LSHelper.play(this, LSSounds.RICOCHET, 1.0f, 1.0f);
        LivingEntity next = null;
        if (bounces > 0) {
            double best = SEEK_RANGE * SEEK_RANGE;
            for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(SEEK_RANGE),
                    e -> LSHelper.isFoe(owner, e) && !hit.contains(e.getId()))) {
                double d = squaredDistanceTo(e);
                if (d < best && e.canSee(this)) {
                    best = d;
                    next = e;
                }
            }
        }
        if (next != null) {
            --bounces;
            dataTracker.set(TARGET, next.getId());
            Vec3d to = next.getPos().add(0, next.getHeight() * 0.5, 0).subtract(getPos());
            setVelocity(to.normalize().multiply(RICOCHET_SPEED));
            velocityDirty = true;
            age = Math.min(age, 60); // a new flight before falling
        } else {
            // no other target: it goes on straight, at the speed of a ricochet
            dataTracker.set(TARGET, -1);
            if (v.lengthSquared() > RICOCHET_SPEED * RICOCHET_SPEED) {
                setVelocity(v.normalize().multiply(RICOCHET_SPEED));
                velocityDirty = true;
            }
        }
    }

}
