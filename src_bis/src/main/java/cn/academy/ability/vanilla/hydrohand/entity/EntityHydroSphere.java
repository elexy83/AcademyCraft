package cn.academy.ability.vanilla.hydrohand.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.academy.ability.vanilla.hydrohand.skill.HydroSphere;
import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * The sphere of Hydro Sphere, thrown by the player: it bursts on what it hits (the entity hit takes the full damage,
 * the ones around a part of it), then the serpents fly back to the player but one is lost.
 */
public class EntityHydroSphere extends ThrownEntity implements IRenderPass, IVecReflectable {

    private static final TrackedData<Integer> SERPENTS =
            DataTracker.registerData(EntityHydroSphere.class, TrackedDataHandlerRegistry.INTEGER);

    /** Ticks before the sphere bursts by itself. */
    private static final int MAX_LIFE = 60;

    private int gen = -1;
    private float damage, radius;
    private boolean burst;
    /** Sent back by a Vector Reflection: it no longer spares its thrower. */
    private boolean reflected;

    public EntityHydroSphere(EntityType<? extends EntityHydroSphere> type, World world) {
        super(type, world);
    }

    public EntityHydroSphere(World world, PlayerEntity owner, int serpents, int gen, float damage, float radius) {
        super(ACEntities.HYDRO_SPHERE, owner, world);
        this.gen = gen;
        this.damage = damage;
        this.radius = radius;
        dataTracker.set(SERPENTS, serpents);
        setPosition(heldAt(owner, 1).subtract(0, getHeight() / 2, 0));   // it flies from where it was formed
        setVelocity(owner, owner.getPitch(), owner.getYaw(), 0, 1.6f, 0.4f);
    }

    /** Where the ball is held while it forms, as the player looks (blocks: to the right, below the eyes, in front). */
    public static final double HELD_RIGHT = 0.25, HELD_DOWN = 0.17, HELD_FWD = 1.30;

    /**
     * The centre of the ball while it forms (drawn by the client) and where it is thrown from: in front of the eyes a
     * little low and to the right, turning with the look, up and down too (it stays in the same place on screen).
     */
    public static Vec3d heldAt(PlayerEntity owner, float pt) {
        Vec3d look = owner.getRotationVec(pt), eye = owner.getCameraPosVec(pt);
        Vec3d right = new Vec3d(-look.z, 0, look.x);
        if (right.lengthSquared() < 1e-6) {          // looking straight up or down: the right from the yaw
            double yaw = Math.toRadians(owner.getYaw(pt));
            right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        }
        right = right.normalize();
        Vec3d up = right.crossProduct(look);
        return eye.add(right.multiply(HELD_RIGHT)).add(up.multiply(-HELD_DOWN)).add(look.multiply(HELD_FWD));
    }

    /** The visual radius of a ball of the given currents (also while it forms): its water, 0.46 for four (3D). */
    public static float sizeFor(int serpents) {
        return (float) (0.46 * Math.cbrt(Math.max(1, serpents) / 4.0));
    }

    public int serpents() {
        return dataTracker.get(SERPENTS);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(SERPENTS, 1);
    }

    @Override
    protected double getGravity() {
        return 0.03;
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && !isRemoved() && age > MAX_LIFE) {
            burst(getPos(), null);
        }
    }

    @Override
    public void onVecReflected(PlayerEntity by) {
        reflected = true;
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        burst(getPos(), hit.getEntity());
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        burst(hit.getPos(), null);
    }

    private void burst(Vec3d at, @Nullable Entity direct) {
        if (burst || getWorld().isClient) {
            return;
        }
        burst = true;
        if (getOwner() instanceof PlayerEntity owner) {
            AbilityContext ctx = AbilityContext.of(owner, HydroSphere.INSTANCE);
            Vec3d v = getVelocity();
            if (direct != null && (direct != owner || reflected)) {
                ctx.attack(direct, damage);
                HydroHelper.knockback(direct, at.x - v.x * 4, at.z - v.z * 4, 0.6, 0.25);
            }
            for (Entity e : getWorld().getOtherEntities(this, new Box(at, at).expand(radius),
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && (e != owner || reflected) &&
                            e != direct)) {
                double d = e.getPos().add(0, e.getHeight() / 2, 0).distanceTo(at);
                if (d > radius) {
                    continue;
                }
                float f = (float) (1 - d / radius);
                ctx.attack(e, damage * 0.6f * f);
                HydroHelper.knockback(e, at.x, at.z, 0.5 * f, 0.2 * f);
            }
            // The serpents come back, but one is lost
            HydroData data = HydroData.get(owner);
            int back = serpents() - 1;
            data.lose(1, true, gen);
            if (back > 0) {
                data.releaseLaterAway(back, 20, gen);
                HydroEffects.returnFrom(owner, at, back, 20);
            }
        }
        Vec3d v = getVelocity();
        HydroEffects.ballBurst(this, at, v.lengthSquared() > 1e-6 ? v.normalize() : new Vec3d(0, -1, 0));
        getWorld().playSound(null, at.x, at.y, at.z, HydroSounds.SPLASH_BIG, SoundCategory.PLAYERS, 1.0f, 0.8f);
        discard();
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
