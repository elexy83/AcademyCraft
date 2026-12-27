package cn.academy.robot;

import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;

/**
 * The net fired by a security robot (not part of the original mod): it opens in flight; the living entity it catches
 * is held 3 seconds (wrapped in the net, see EntityNetWrap).
 */
public class EntityRobotNet extends ThrownEntity implements IRenderPass, IVecReflectable {

    /** How long the net holds its catch. */
    public static final int HOLD_TICKS = 60;

    public EntityRobotNet(EntityType<? extends EntityRobotNet> type, World world) {
        super(type, world);
    }

    public EntityRobotNet(World world, LivingEntity owner) {
        super(ACEntities.ROBOT_NET, owner, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected double getGravity() {
        return 0.03;
    }

    @Override
    protected boolean canHit(Entity entity) {
        return super.canHit(entity) && entity instanceof LivingEntity &&
                !(getOwner() instanceof EntitySecurityRobot robot && robot.isFriendly(entity));
    }

    /** Sent back by a Vector Reflection: it flies on as the reflecting player's (it can catch the robots). */
    @Override
    public void onVecReflected(PlayerEntity by) {
        setOwner(by);
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (getWorld().isClient || !(hit.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (VecReflection.reflects(target)) { // a Vector Reflection: it slides off
            discard();
            return;
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, HOLD_TICKS, 9, false, false),
                getOwner());
        target.setVelocity(0, Math.min(0, target.getVelocity().y), 0);
        target.velocityModified = true;
        RobotEffects.netWrap(target, HOLD_TICKS);
        getWorld().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ENTITY_FISHING_BOBBER_RETRIEVE,
                SoundCategory.NEUTRAL, 1.0f, 0.6f);
        discard();
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!getWorld().isClient) {
            discard();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && age > 60) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

}
