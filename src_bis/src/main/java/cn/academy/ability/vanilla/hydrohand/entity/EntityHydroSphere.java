package cn.academy.ability.vanilla.hydrohand.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.academy.ability.vanilla.hydrohand.skill.HydroSphere;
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
public class EntityHydroSphere extends ThrownEntity implements IRenderPass {

    private static final TrackedData<Integer> SERPENTS =
            DataTracker.registerData(EntityHydroSphere.class, TrackedDataHandlerRegistry.INTEGER);

    /** Ticks before the sphere bursts by itself. */
    private static final int MAX_LIFE = 60;

    private int gen = -1;
    private float damage, radius;
    private boolean burst;

    public EntityHydroSphere(EntityType<? extends EntityHydroSphere> type, World world) {
        super(type, world);
    }

    public EntityHydroSphere(World world, PlayerEntity owner, int serpents, int gen, float damage, float radius) {
        super(ACEntities.HYDRO_SPHERE, owner, world);
        this.gen = gen;
        this.damage = damage;
        this.radius = radius;
        dataTracker.set(SERPENTS, serpents);
        Vec3d look = owner.getRotationVec(1);
        setPosition(owner.getEyePos().add(look.multiply(1.4)).add(0, -0.3, 0));
        setVelocity(owner, owner.getPitch(), owner.getYaw(), 0, 1.6f, 0.4f);
    }

    /** The visual radius of a sphere of the given serpents (also used while it forms). */
    public static float sizeFor(int serpents) {
        return 0.28f + 0.09f * serpents;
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
            if (direct != null && direct != owner) {
                ctx.attack(direct, damage);
                HydroHelper.knockback(direct, at.x - v.x * 4, at.z - v.z * 4, 0.6, 0.25);
            }
            for (Entity e : getWorld().getOtherEntities(this, new Box(at, at).expand(radius),
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != owner && e != direct)) {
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
                data.releaseLater(back, 20, gen);
                HydroEffects.returnFrom(owner, at, back, 20);
            }
        }
        HydroEffects.splash(this, at, radius);
        getWorld().playSound(null, at.x, at.y, at.z, HydroSounds.SPLASH_BIG, SoundCategory.PLAYERS, 1.0f, 0.8f);
        discard();
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
