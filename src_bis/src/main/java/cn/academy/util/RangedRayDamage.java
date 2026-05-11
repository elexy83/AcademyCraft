package cn.academy.util;

import cn.academy.ability.AbilityContext;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Fires a volumetric ray from the player's position that destroys blocks and damages entities.
 * Range controls the cross-sectional radius; maxIncrement controls depth.
 *
 * Port notes:
 * - VecUtils replaced with plain Vec3d arithmetic.
 * - WorldUtils.getEntities replaced with World.getOtherEntities.
 * - BlockSelectors replaced with a simple non-air predicate.
 * - MinecraftForge.EVENT_BUS.post(BlockDestroyEvent) replaced with a TODO stub.
 * - Plotter replaced with a simple step iterator.
 * Original: cn.academy.util.RangedRayDamage.java (Forge 1.12.2)
 */
public class RangedRayDamage {

    static final double STEP = 0.9;

    public final AbilityContext ctx;
    public final PlayerEntity player;
    public final World world;

    public double range;
    public float totalEnergy;
    public int maxIncrement = 50;
    public float dropProb = 0.05f;
    public float startDamage = 10.0f;

    private Vec3d pos;
    private Vec3d dir;

    public RangedRayDamage(AbilityContext ctx, double range, float energy) {
        this.ctx   = ctx;
        this.range  = range;
        this.totalEnergy = energy;
        this.player = ctx.player;
        this.world  = player.getWorld();
        this.pos    = player.getPos();
        this.dir    = player.getRotationVec(1.0f).normalize();
    }

    /** Fire the ray — damages entities, destroys blocks. */
    public void perform() {
        Set<long[]> processed = new HashSet<>();

        float yaw   = (float)(-Math.PI * 0.5 - Math.atan2(dir.z, dir.x));
        float pitch = (float)(-Math.asin(dir.y));

        // Build the two perpendicular vectors for the cross-section plane
        Vec3d vp0 = rotate(new Vec3d(0, 0, 1), pitch, yaw);
        Vec3d vp1 = rotate(new Vec3d(0, 1, 0), pitch, yaw);

        double maxDistanceSq = Double.MAX_VALUE;

        // -- Entity damage --
        {
            // Build a rough bounding box covering the whole ray volume
            Vec3d end = pos.add(dir.multiply(maxIncrement));
            double margin = range + 1;
            Box aabb = new Box(
                    Math.min(pos.x, end.x) - margin, Math.min(pos.y, end.y) - margin, Math.min(pos.z, end.z) - margin,
                    Math.max(pos.x, end.x) + margin, Math.max(pos.y, end.y) + margin, Math.max(pos.z, end.z) + margin
            );
            List<Entity> targets = world.getOtherEntities(player, aabb, e -> !e.equals(player));

            // Filter: must be within cross-section radius
            targets = targets.stream().filter(e -> {
                Vec3d dv = new Vec3d(e.getX(), e.getY(), e.getZ()).subtract(pos);
                Vec3d cross = dv.crossProduct(dir);
                return cross.length() < range * 1.2;
            }).sorted((a, b) -> {
                double d1 = player.squaredDistanceTo(a);
                double d2 = player.squaredDistanceTo(b);
                return Double.compare(d1, d2);
            }).collect(java.util.stream.Collectors.toList());

            for (Entity e : targets) {
                if (!attackEntity(e)) {
                    maxDistanceSq = player.squaredDistanceTo(e);
                    break;
                }
            }
        }

        // -- Block destruction --
        if (ctx.canBreakBlock(world)) {
            for (double s = -range; s <= range; s += STEP) {
                for (double t = -range; t <= range; t += STEP) {
                    if (s * s + t * t > range * range * (0.9 + Math.random() * 0.2))
                        continue;
                    Vec3d blockPos = pos.add(vp0.multiply(s)).add(vp1.multiply(t));
                    long[] key = { (long)Math.floor(blockPos.x), (long)Math.floor(blockPos.y), (long)Math.floor(blockPos.z) };
                    processed.add(key);
                }
            }
            float perLine = processed.isEmpty() ? 0 : totalEnergy / processed.size();
            for (long[] coords : processed) {
                processLine((int)coords[0], (int)coords[1], (int)coords[2],
                        perLine * (0.95f + (float)Math.random() * 0.1f), maxDistanceSq);
            }
        }
    }

    private void processLine(int x0, int y0, int z0, float energy, double maxDistSq) {
        double dx = dir.x, dy = dir.y, dz = dir.z;
        double cx = x0, cy = y0, cz = z0;
        for (int i = 0; i <= maxIncrement && energy > 0; i++) {
            cx += dx; cy += dy; cz += dz;
            BlockPos bp = new BlockPos((int)Math.floor(cx), (int)Math.floor(cy), (int)Math.floor(cz));
            int ox = x0 - (int)Math.floor(cx), oy = y0 - (int)Math.floor(cy), oz = z0 - (int)Math.floor(cz);
            if ((double)(ox*ox + oy*oy + oz*oz) > maxDistSq) break;
            energy = destroyBlock(energy, bp, i < 20);
            if (Math.random() < 0.05) {
                net.minecraft.util.math.Direction dir2 = net.minecraft.util.math.Direction.values()[
                        (int)(Math.random() * 6)];
                energy = destroyBlock(energy, bp.offset(dir2), i < 20);
            }
        }
    }

    private float destroyBlock(float energy, BlockPos pos, boolean playSound) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir()) return energy;
        float hardness = state.getHardness(world, pos);
        if (hardness < 0) hardness = 233333;
        
        // Fire BlockDestroyEvent via Fabric event system
        if (new cn.academy.event.BlockDestroyEvent(player, pos).dispatch()) {
            return energy; // Destruction canceled
        }

        if (energy >= hardness) {
            state.getBlock().dropStacks(state, (ServerWorld) world, pos, null, player, player.getMainHandStack());
            if (playSound && Math.random() < 0.1) {
                var soundGroup = state.getSoundGroup();
                world.playSound(null,
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        soundGroup.getBreakSound(), SoundCategory.BLOCKS,
                        (soundGroup.getVolume() + 1.0f) / 2.0f, soundGroup.getPitch(), 0L);
            }
            world.removeBlock(pos, false);
            return energy - hardness;
        }
        return 0;
    }

    protected boolean attackEntity(Entity target) {
        Vec3d dv = new Vec3d(target.getX(), target.getY(), target.getZ()).subtract(pos);
        float dist = (float) Math.min(maxIncrement, dv.crossProduct(dir).length());
        float realDmg = startDamage * lerp(1.0f, 0.2f, dist / maxIncrement);
        return applyAttack(target, realDmg);
    }

    protected boolean applyAttack(Entity target, float damage) {
        ctx.attack(target, damage);
        return true;
    }

    // ---- Reflectible variant ----

    public static class Reflectible extends RangedRayDamage {
        public final Consumer<Entity> reflectCallback;

        public Reflectible(AbilityContext ctx, double range, float energy, Consumer<Entity> reflectCallback) {
            super(ctx, range, energy);
            this.reflectCallback = reflectCallback;
        }

        @Override
        protected boolean applyAttack(Entity target, float damage) {
            if (new cn.academy.event.ability.ReflectEvent(target).dispatch()) {
                if (reflectCallback != null) reflectCallback.accept(target);
            } else {
                ctx.attack(target, damage);
            }
            return true;
        }
    }

    // ---- Utilities ----

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * Math.max(0, Math.min(1, t));
    }

    /** Rotate vec around Z then Y axes (approximate equivalent of LambdaLib2 rotate). */
    private static Vec3d rotate(Vec3d v, float pitch, float yaw) {
        double x = v.x, y = v.y, z = v.z;
        // pitch around X
        double cosP = Math.cos(pitch), sinP = Math.sin(pitch);
        double y2 = y * cosP - z * sinP;
        double z2 = y * sinP + z * cosP;
        // yaw around Y
        double cosY = Math.cos(yaw), sinY = Math.sin(yaw);
        double x3 = x * cosY + z2 * sinY;
        double z3 = -x * sinY + z2 * cosY;
        return new Vec3d(x3, y2, z3);
    }
}
