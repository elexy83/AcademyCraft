package cn.academy.ability.vanilla.darkmatter.entity;

import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.Flutterer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.goal.AttackWithOwnerGoal;
import net.minecraft.entity.ai.goal.FlyGoal;
import net.minecraft.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.ProjectileAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.TrackOwnerAttackerGoal;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The white beetle created by a Dark Matter player with the matter fabricator (not part of the original mod): a flying
 * companion that follows its creator like a tamed wolf (it teleports near him when too far), and shoots balls of
 * antimatter with its horn at what attacks him and what he attacks. 20 health, regenerating 1 per second, no fall
 * damage, never despawns. One per player (DarkMatterData#beetle).
 */
public class EntityWhiteBeetle extends TameableEntity implements RangedAttackMob, Flutterer {

    public EntityWhiteBeetle(EntityType<? extends EntityWhiteBeetle> type, World world) {
        super(type, world);
        moveControl = new FlightMoveControl(this, 20, true);
        setNoGravity(true);
        experiencePoints = 0;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20)
                .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.7)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.35)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4);
    }

    /** Created by the player: tamed by him, persistent. */
    public void setCreator(PlayerEntity player) {
        setTamed(true, true);
        setOwnerUuid(player.getUuid());
        setPersistent();
    }

    @Override
    protected EntityNavigation createNavigation(World world) {
        BirdNavigation navigation = new BirdNavigation(this, world);
        navigation.setCanPathThroughDoors(false);
        navigation.setCanSwim(true);
        return navigation;
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new ProjectileAttackGoal(this, 1.1, 30, 16f));
        goalSelector.add(2, new FollowOwnerGoal(this, 1.2, 6f, 2.5f));
        goalSelector.add(3, new FlyGoal(this, 1.0));
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 8f));
        targetSelector.add(1, new TrackOwnerAttackerGoal(this));
        targetSelector.add(2, new AttackWithOwnerGoal(this));
        targetSelector.add(3, new RevengeGoal(this));
    }

    /**
     * Where the balls of antimatter come from: the black hexagonal hole in the plate at the end of the great horn
     * (tools/darkmatter/beetle.py; BeetleRender draws the model 0.8 times as big).
     */
    public Vec3d hornTip() {
        double yaw = Math.toRadians(bodyYaw);
        return getPos().add(-Math.sin(yaw) * 1.28, 1.07, Math.cos(yaw) * 1.28);
    }

    @Override
    public void shootAt(LivingEntity target, float pullProgress) {
        Vec3d from = hornTip();
        Vec3d to = target.getPos().add(0, target.getHeight() * 0.6, 0);
        Vec3d velocity = to.subtract(from).normalize().multiply(1.3);
        getWorld().spawnEntity(new EntityAntimatterBall(getWorld(), this, from, velocity));
        playSound(DMSounds.SHOOT, 0.9f, 1.3f);
    }

    @Override
    public boolean canAttackWithOwner(LivingEntity target, LivingEntity owner) {
        return !(target instanceof TameableEntity t && t.isTamed() && owner.getUuid().equals(t.getOwnerUuid()));
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            // client animation: standing on its legs or flying (elytra open, wings out)
            prevFlyAnim = flyAnim;
            float goal = isOnGround() ? 0 : 1;
            flyAnim += Math.max(-0.1f, Math.min(0.1f, goal - flyAnim));
            return;
        }
        if (age % 10 == 0 && getHealth() < getMaxHealth()) {
            heal(0.5f);
        }
    }

    /** Client animation: 0 standing on its legs, 1 flying. */
    public float flyAnim = 1, prevFlyAnim = 1;

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!getWorld().isClient && getOwner() instanceof PlayerEntity owner) {
            DarkMatterData data = DarkMatterData.get(owner);
            if (getUuid().equals(data.beetle())) {
                data.setBeetle(null);
            }
        }
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean isInAir() {
        return !isOnGround();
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
    protected SoundEvent getHurtSound(DamageSource source) {
        return DMSounds.BEETLE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DMSounds.BEETLE_DEATH;
    }

}
