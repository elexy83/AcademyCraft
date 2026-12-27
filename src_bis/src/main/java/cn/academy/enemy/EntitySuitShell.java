package cn.academy.enemy;

import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A shell of the anti-barrier revolver shotgun (not part of the original mod), fired by a HsPS-15 or by a player: a
 * heavy fast slug that hits hard and throws back, bursting where it lands (without breaking blocks).
 */
public class EntitySuitShell extends ThrownEntity implements IRenderPass, IVecReflectable {

    private float damage = 10;

    public EntitySuitShell(EntityType<? extends EntitySuitShell> type, World world) {
        super(type, world);
    }

    public EntitySuitShell(World world, LivingEntity owner, float damage) {
        super(ACEntities.SUIT_SHELL, owner, world);
        this.damage = damage;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected double getGravity() {
        return 0.01;
    }

    @Override
    protected boolean canHit(Entity entity) {
        // the suits of a squad don't shoot each other
        return super.canHit(entity) && !(getOwner() instanceof EntityPoweredSuit && entity instanceof EntityPoweredSuit &&
                EntityPoweredSuit.sameSide(getOwner(), entity));
    }

    /** Sent back by a Vector Reflection: it flies on as the reflecting player's (it can hit the squad). */
    @Override
    public void onVecReflected(PlayerEntity by) {
        setOwner(by);
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (getWorld().isClient) {
            return;
        }
        Entity target = hit.getEntity();
        LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
        if (target.damage(getDamageSources().mobProjectile(this, owner), damage)) {
            Vec3d v = getVelocity();
            if (v.lengthSquared() > 1e-6) {
                Vec3d push = new Vec3d(v.x, 0, v.z).normalize();
                target.addVelocity(push.x * 0.9, 0.2, push.z * 0.9);
                target.velocityModified = true;
            }
        }
        burst();
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!getWorld().isClient) {
            burst();
        }
    }

    private void burst() {
        if (getWorld() instanceof ServerWorld world) {
            world.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            world.spawnParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 8, 0.2, 0.2, 0.2, 0.02);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.NEUTRAL,
                    0.5f, 1.9f);
        }
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            getWorld().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
        } else if (age > 60) {
            discard();
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat("Damage", damage);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        damage = nbt.getFloat("Damage");
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

}
