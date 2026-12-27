package cn.academy.ability.vanilla.darkmatter.entity;

import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A ball of antimatter shot by the horn of a white beetle: it flies straight and hurts what it hits. It spares the
 * beetle's owner.
 */
public class EntityAntimatterBall extends ThrownEntity implements IRenderPass, IVecReflectable {

    public static final float DAMAGE = 6;
    private static final int MAX_LIFE = 60;

    public EntityAntimatterBall(EntityType<? extends EntityAntimatterBall> type, World world) {
        super(type, world);
    }

    public EntityAntimatterBall(World world, LivingEntity shooter, Vec3d from, Vec3d velocity) {
        super(ACEntities.ANTIMATTER_BALL, world);
        setOwner(shooter);
        setPosition(from);
        setVelocity(velocity);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected double getGravity() {
        return 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && !isRemoved() && age > MAX_LIFE) {
            pop(getPos());
        }
    }

    @Override
    protected boolean canHit(Entity entity) {
        if (!super.canHit(entity)) {
            return false;
        }
        if (getOwner() instanceof EntityWhiteBeetle beetle) {
            return entity != beetle.getOwner() && !(entity instanceof EntityWhiteBeetle other &&
                    beetle.getOwnerUuid() != null && beetle.getOwnerUuid().equals(other.getOwnerUuid()));
        }
        return true;
    }

    /** Sent back by a Vector Reflection: it flies on as the reflecting player's (it can hit the beetle, its owner). */
    @Override
    public void onVecReflected(PlayerEntity by) {
        setOwner(by);
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (!getWorld().isClient) {
            Entity shooter = getOwner();
            hit.getEntity().damage(getDamageSources().mobProjectile(this,
                    shooter instanceof LivingEntity living ? living : null), DAMAGE);
            pop(getPos());
        }
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!getWorld().isClient) {
            pop(hit.getPos());
        }
    }

    private void pop(Vec3d at) {
        DMEffects.sparkle(this, at, 0.5f);
        getWorld().playSound(null, at.x, at.y, at.z, DMSounds.HIT, SoundCategory.NEUTRAL, 0.8f, 0.7f);
        discard();
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
