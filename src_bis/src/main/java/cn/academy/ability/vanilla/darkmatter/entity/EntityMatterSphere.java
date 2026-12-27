package cn.academy.ability.vanilla.darkmatter.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterHelper;
import cn.academy.ability.vanilla.darkmatter.skill.MatterSphere;
import cn.academy.ability.vanilla.vecmanip.skill.EntityAffection;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The sphere of Matter Sphere, thrown by the player: a strong explosion where it lands. The entities around take the
 * skill's damage (decreasing with the distance) and are blown away; if the configuration of AC allows it, the blocks
 * around are destroyed (not the unbreakable or very hard ones, nor the blocks with a block entity). No vanilla
 * explosion: its particles are replaced by the white explosion of DMEffects.
 * <p>
 * VecManip can't send it back nor stop it (unknown matter, user's choice after the multiplayer tests, 2026-12-13):
 * it reaches a player whose Vector Reflection is on. Its damage goes through the reflection with Unknown Matter
 * (DarkMatterHelper#pierces); otherwise the reflection absorbs it and he isn't blown away.
 */
public class EntityMatterSphere extends ThrownEntity implements IRenderPass, EntityAffection.Unaffected {

    private static final int MAX_LIFE = 80;

    private float damage, radius, power;
    private boolean burst;

    public EntityMatterSphere(EntityType<? extends EntityMatterSphere> type, World world) {
        super(type, world);
    }

    public EntityMatterSphere(World world, PlayerEntity owner, float damage, float radius, float power) {
        super(ACEntities.MATTER_SPHERE, owner, world);
        this.damage = damage;
        this.radius = radius;
        this.power = power;
        Vec3d look = owner.getRotationVec(1);
        // its middle where the wings held it (WingsRender: 1.5 ahead of the eyes, 0.25 below them)
        setPosition(owner.getEyePos().add(look.multiply(1.5)).add(0, -0.25 - getHeight() / 2, 0));
        setVelocity(owner, owner.getPitch(), owner.getYaw(), 0, 1.5f, 0.3f);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected double getGravity() {
        return 0.02;
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && !isRemoved() && age > MAX_LIFE) {
            burst(middle(getPos()));
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        // where its path this tick meets what it hits (the game gives that thing's feet; ProjectileUtil's margin 0.3)
        Vec3d from = getPos();
        burst(middle(hit.getEntity().getBoundingBox().expand(0.3).raycast(from, from.add(getVelocity())).orElse(from)));
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        burst(middle(hit.getPos()));
    }

    /** The middle of the ball whose feet (its position) are at p: where it bursts (DMFxRender draws it there). */
    private Vec3d middle(Vec3d p) {
        return p.add(0, getHeight() / 2, 0);
    }

    private void burst(Vec3d at) {
        if (burst || getWorld().isClient) {
            return;
        }
        burst = true;
        World world = getWorld();
        if (getOwner() instanceof PlayerEntity owner) {
            AbilityContext ctx = AbilityContext.of(owner, MatterSphere.INSTANCE);
            for (Entity e : world.getOtherEntities(this, new Box(at, at).expand(radius),
                    e -> DarkMatterHelper.isFoe(owner, e))) {
                Vec3d c = e.getPos().add(0, e.getHeight() / 2, 0);
                double d = c.distanceTo(at);
                if (d > radius) {
                    continue;
                }
                float f = (float) (1 - d / radius);
                if (DarkMatterHelper.attack(ctx, e, damage * (0.4f + 0.6f * f))) {
                    Vec3d dir = d < 1e-3 ? new Vec3d(0, 1, 0) : c.subtract(at).multiply(1 / d);
                    DarkMatterHelper.push(e, dir, 1.4 * f + 0.3, 0.5 * f + 0.1);
                }
            }
            if (power > 0) {
                destroyBlocks(world, ctx, at);
            }
        }
        DMEffects.explosion(this, at, radius);
        world.playSound(null, at.x, at.y, at.z, DMSounds.EXPLODE, SoundCategory.PLAYERS, 2.0f, 1.2f);
        world.playSound(null, at.x, at.y, at.z, DMSounds.CHIME, SoundCategory.PLAYERS, 1.0f, 0.6f);
        discard();
    }

    private void destroyBlocks(World world, AbilityContext ctx, Vec3d at) {
        BlockPos center = BlockPos.ofFloored(at);
        int r = (int) Math.ceil(power);
        for (BlockPos p : BlockPos.iterate(center.add(-r, -r, -r), center.add(r, r, r))) {
            double d = Math.sqrt(p.getSquaredDistance(at));
            if (d > power) {
                continue;
            }
            BlockState state = world.getBlockState(p);
            if (state.isAir() || !state.getFluidState().isEmpty() || world.getBlockEntity(p) != null) {
                continue;
            }
            float hardness = state.getHardness(world, p);
            if (hardness < 0 || hardness > 20 || world.random.nextFloat() > 1.25 - d / power) {
                continue;
            }
            if (!ctx.canBreakBlock(world, p)) {
                continue;
            }
            BlockPos pos = p.toImmutable();
            if (world.random.nextFloat() < 0.3f) {
                Block.dropStacks(state, world, pos);
            }
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        }
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
