package cn.academy.ability.vanilla.hydrohand.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.AbilityPipelineAccess;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.academy.ability.vanilla.hydrohand.skill.Typhoon;
import cn.academy.ability.vanilla.vecmanip.skill.EntityAffection;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The typhoon of Typhoon (Hydro Hand): for 30 seconds it pulls the living entities inside it toward its axis, lifts
 * them slowly and hurts them every second. Its caster is spared. Never saved.
 */
public class EntityTyphoon extends Entity implements IRenderPass, EntityAffection.Unaffected {

    private static final TrackedData<Float> RADIUS =
            DataTracker.registerData(EntityTyphoon.class, TrackedDataHandlerRegistry.FLOAT);
    /** Ticks before the spout starts (the currents flying there). */
    private static final TrackedData<Integer> DELAY =
            DataTracker.registerData(EntityTyphoon.class, TrackedDataHandlerRegistry.INTEGER);

    /** 30 seconds (the user's choice). */
    public static final int DURATION = 600;

    @Nullable
    private UUID owner;
    private float damage;

    public EntityTyphoon(EntityType<? extends EntityTyphoon> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityTyphoon(World world, PlayerEntity owner, Vec3d at, float radius, float damage, int delay) {
        this(ACEntities.TYPHOON, world);
        setPosition(at);
        this.owner = owner.getUuid();
        this.damage = damage;
        dataTracker.set(RADIUS, radius);
        dataTracker.set(DELAY, delay);
    }

    /** Ticks before the spout starts. */
    public int delay() {
        return dataTracker.get(DELAY);
    }

    public float radius() {
        return dataTracker.get(RADIUS);
    }

    public float height() {
        return radius() * 2.5f;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(RADIUS, 3f);
        builder.add(DELAY, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            return;
        }
        int live = age - delay();
        if (live >= DURATION) {
            discard();
            return;
        }
        if (live < 0) {
            return;
        }
        float r = radius(), h = height();
        PlayerEntity caster = owner == null ? null : getWorld().getPlayerByUuid(owner);
        AbilityContext ctx = caster == null ? null : AbilityContext.of(caster, Typhoon.INSTANCE);
        boolean hurt = live % 20 == 10;
        Box box = new Box(getX() - r, getY() - 0.5, getZ() - r, getX() + r, getY() + h, getZ() + r);
        for (Entity e : getWorld().getOtherEntities(this, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
            if (e == caster || (e instanceof PlayerEntity p && (p.isCreative() || !AbilityPipelineAccess.canAttackPlayer()))) {
                continue;
            }
            double dx = getX() - e.getX(), dz = getZ() - e.getZ(), d = Math.sqrt(dx * dx + dz * dz);
            if (d > r) {
                continue;
            }
            // A Vector Reflection: the winds don't carry him (its damage is absorbed and sent back)
            if (!VecReflection.reflects(e)) {
                double inv = d < 1e-3 ? 0 : 1 / d;
                double pull = 0.05 + 0.05 * (d / r), swirl = 0.07;
                Vec3d v = e.getVelocity();
                double vx = v.x * 0.7 + (dx * pull - dz * swirl) * inv;
                double vz = v.z * 0.7 + (dz * pull + dx * swirl) * inv;
                double vy = e.getY() > getY() + h * 0.75 ? Math.min(v.y, 0.02) : Math.min(0.2, v.y + 0.1);
                e.setVelocity(vx, vy, vz);
                e.velocityModified = true;
                e.fallDistance = 0;
            }
            if (hurt && ctx != null) {
                ctx.attack(e, damage);
                ctx.addSkillExp(0.0004f);
            }
        }
        if (live % 40 == 0) {
            getWorld().playSound(null, getX(), getY() + h * 0.3, getZ(), HydroSounds.WHIRL_FAR, SoundCategory.PLAYERS,
                    1.6f, 0.75f);
        }
    }

    @Override
    public boolean shouldSave() {
        return false;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    @Override
    public boolean shouldRender(double distance) {
        return distance < 160 * 160;
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
