package cn.academy.ability.vanilla.liquidshadow.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.skill.LiquidJavelin;
import cn.academy.ability.vanilla.liquidshadow.skill.ShadowClone;
import cn.academy.entity.ACEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The javelin of Liquid Javelin: thrown like a trident, it goes through the foes it meets (each hurt once, Minecraft's
 * trident hit as it passes) and sticks in the first block (6C), where it stays planted (EntityLiquidThrown). Punch
 * (Enchanted Alloy) pushes the targets further. A clone of Shadow Clone throws it too (ofClone): it hurts through that
 * skill then, and melts a moment after it is planted (it was the clone's own liquid, no capsule); as in its clip, a
 * white streak trails it (ThrownRender) and white streaks burst out where it goes through a foe and into a block.
 */
public class EntityLiquidJavelin extends EntityLiquidThrown {

    /** The foes it went through: each is hurt once (server). */
    private final IntOpenHashSet pierced = new IntOpenHashSet();
    /** Thrown by a clone (seen by the clients: its trail); how long it has been planted (server). */
    private static final TrackedData<Boolean> BY_CLONE =
            DataTracker.registerData(EntityLiquidJavelin.class, TrackedDataHandlerRegistry.BOOLEAN);
    private int planted;

    public EntityLiquidJavelin(EntityType<? extends EntityLiquidJavelin> type, World world) {
        super(type, world);
    }

    public EntityLiquidJavelin(World world, PlayerEntity owner, float damage, int punch) {
        super(ACEntities.LIQUID_JAVELIN, world, owner);
        this.damage = damage;
        this.punch = punch;
        Vec3d look = owner.getRotationVec(1);
        setPosition(owner.getEyePos().add(look.multiply(0.6)).add(0, -0.15, 0));
        setVelocity(owner, owner.getPitch(), owner.getYaw(), 0, 2.6f, 0.4f);
    }

    /** Thrown by a clone of the owner from a point at another (its fall made up for), as fast as the player's. */
    public static EntityLiquidJavelin ofClone(World world, PlayerEntity owner, Vec3d from, Vec3d at, float damage) {
        EntityLiquidJavelin j = new EntityLiquidJavelin(ACEntities.LIQUID_JAVELIN, world);
        j.setOwner(owner);
        j.damage = damage;
        j.dataTracker.set(BY_CLONE, true);
        j.setPosition(from);
        Vec3d d = at.subtract(from);
        double ticks = d.length() / 2.6;
        j.setVelocity(d.x, d.y + 0.5 * 0.05 * ticks * ticks, d.z, 2.6f, 0.4f);
        return j;
    }

    @Override
    protected boolean recoverable() {
        return !byClone();
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(BY_CLONE, false);
    }

    /** Thrown by a clone of Shadow Clone. */
    public boolean byClone() {
        return dataTracker.get(BY_CLONE);
    }

    @Override
    public void tick() {
        super.tick();
        if (byClone() && !getWorld().isClient && grounded() && ++planted > 30 && !isRemoved()) {
            LSEffects.splash(this, getPos(), 0.5f);
            discard();
        }
    }

    @Override
    protected double getGravity() {
        return 0.05;
    }

    /** Not twice the same foe: past it, it finds what is behind (the next foe or the block). */
    @Override
    protected boolean canHit(Entity entity) {
        return super.canHit(entity) && !pierced.contains(entity.getId());
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        Entity target = hit.getEntity();
        if (getWorld().isClient || grounded() || !(getOwner() instanceof PlayerEntity owner) ||
                !strikes(owner, target) || !pierced.add(target.getId())) {
            return;
        }
        AbilityContext.of(owner, byClone() ? ShadowClone.INSTANCE : LiquidJavelin.INSTANCE).attack(target, damage);
        Vec3d v = getVelocity();
        if (punch > 0 && v.lengthSquared() > 1e-6) {
            LSHelper.push(target, v.normalize(), 0.6 * punch, 0.1);
        }
        LSEffects.splash(this, getPos(), 0.6f);
        if (byClone()) { // its clip: a burst going through
            LSEffects.burst(this, target.getPos().add(0, target.getHeight() * 0.6, 0), 6, 0.10f, 0.24f, 0.012f);
        }
        LSHelper.play(this, LSSounds.HIT, 1.0f, 1.0f);
        setVelocity(v.multiply(0.9)); // goes on through, a little slowed
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        boolean flying = !grounded();
        super.onBlockHit(hit);
        if (flying && !getWorld().isClient) {
            LSHelper.play(this, LSSounds.STICK, 1.0f, 1.0f);
            if (byClone()) { // its clip: a burst going in
                LSEffects.burst(this, hit.getPos(), 6, 0.08f, 0.20f, 0.012f);
            }
        }
    }

}
