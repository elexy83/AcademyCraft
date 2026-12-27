package cn.academy.ability.vanilla.liquidshadow.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.skill.LiquidRecall;
import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A thrown weapon of liquid metal (javelin, disc): it lies where it lands until its thrower comes within his recovery
 * range (LSHelper#recoveryRange): then it flies back to him as the capsule it was made of. Lost after 10 minutes.
 * Never saved (the capsule is lost when the world is closed with it on the ground).
 */
public abstract class EntityLiquidThrown extends ThrownEntity implements IRenderPass, IVecReflectable {

    private static final TrackedData<Boolean> GROUNDED =
            DataTracker.registerData(EntityLiquidThrown.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final int LIFETIME = 12000;

    protected float damage;
    protected int punch;
    /** Sent back by a Vector Reflection: it no longer spares its thrower and his side. */
    protected boolean reflected;

    protected EntityLiquidThrown(EntityType<? extends EntityLiquidThrown> type, World world) {
        super(type, world);
    }

    protected EntityLiquidThrown(EntityType<? extends EntityLiquidThrown> type, World world, LivingEntity owner) {
        super(type, owner, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(GROUNDED, false);
    }

    /** Whether it lies on the ground, waiting for its thrower. */
    public boolean grounded() {
        return dataTracker.get(GROUNDED);
    }

    /** Stops where it is (it keeps its direction). */
    protected void land(Vec3d at) {
        setPosition(at);
        setVelocity(Vec3d.ZERO);
        setNoGravity(true);
        dataTracker.set(GROUNDED, true);
    }

    @Override
    protected void updateRotation() {
        if (!grounded()) {
            super.updateRotation();
        }
    }

    /** Only the thrower's foes, and nothing once it lies on the ground. */
    @Override
    protected boolean canHit(Entity entity) {
        if (grounded() || !super.canHit(entity)) {
            return false;
        }
        return !(getOwner() instanceof PlayerEntity owner) || strikes(owner, entity);
    }

    /** Whether it hurts what it hits: the thrower's foes, anything alive once sent back by a Vector Reflection. */
    protected boolean strikes(PlayerEntity owner, Entity e) {
        return reflected ? e instanceof LivingEntity && e.isAlive() && !e.isSpectator() : LSHelper.isFoe(owner, e);
    }

    @Override
    public void onVecReflected(PlayerEntity by) {
        reflected = true;
    }

    /** Lands on both sides (the client doesn't wait for the server to stop it). */
    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!grounded()) {
            Vec3d v = getVelocity();
            land(hit.getPos().subtract(v.lengthSquared() < 1e-6 ? Vec3d.ZERO : v.normalize().multiply(0.15)));
        }
    }

    /** The context of the thrower's skill, null if he is gone. */
    protected AbilityContext ownerContext(cn.academy.ability.Skill skill) {
        return getOwner() instanceof PlayerEntity p ? AbilityContext.of(p, skill) : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            return;
        }
        if (age > LIFETIME) {
            discard();
            return;
        }
        if (grounded() && recoverable() && getOwner() instanceof PlayerEntity owner && owner.isAlive() &&
                owner.getWorld() == getWorld()) {
            double range = LSHelper.recoveryRange(owner);
            double d2 = squaredDistanceTo(owner);
            if (d2 <= range * range) {
                LSHelper.give(owner, 1);
                LSEffects.travel(this, getPos(), owner);
                LSHelper.play(owner, LSSounds.RECOVER, 1.0f, 1.0f);
                if (d2 > LSHelper.BASE_RECOVERY * LSHelper.BASE_RECOVERY &&
                        AbilityData.get(owner).isSkillLearned(LiquidRecall.INSTANCE)) {
                    AbilityContext.of(owner, LiquidRecall.INSTANCE).addSkillExp(0.003f);
                }
                discard();
            }
        }
    }

    /** Whether its thrower gets its capsule back when he comes near it on the ground. */
    protected boolean recoverable() {
        return true;
    }

    @Override
    public boolean shouldSave() {
        return false;
    }

    /** Rendered with the opaque things (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

}
