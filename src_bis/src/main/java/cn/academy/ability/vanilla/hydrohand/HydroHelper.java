package cn.academy.ability.vanilla.hydrohand;

import cn.academy.ability.AbilityContext;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

/**
 * Shared helpers of the Hydro Hand skills (not part of the original mod).
 */
public final class HydroHelper {

    private HydroHelper() {}

    public static final String LANG = "ac.ability.hydrohand.";

    // ---- Messages (action bar; PlayerEntity#sendMessage(Text, true) works on both sides)

    public static void fail(PlayerEntity player, String key, Object... args) {
        player.sendMessage(Text.translatable(LANG + key, args).formatted(Formatting.RED), true);
    }

    public static void info(PlayerEntity player, String key, Object... args) {
        player.sendMessage(Text.translatable(LANG + key, args).formatted(Formatting.AQUA), true);
    }

    /** Fails with the right message if the player hasn't n available serpents. */
    public static boolean checkSerpents(PlayerEntity player, int n) {
        HydroData data = HydroData.get(player);
        if (data.available() >= n) {
            return true;
        }
        if (!data.active) {
            fail(player, "no_serpents");
        } else if (n <= 1) {
            fail(player, "no_available");
        } else {
            fail(player, "need_serpents", n, data.available());
        }
        return false;
    }

    // ---- Items

    /** The hand holding the given item (the main hand first), or null. */
    @Nullable
    public static Hand handHolding(PlayerEntity player, Item item) {
        if (player.getMainHandStack().isOf(item)) {
            return Hand.MAIN_HAND;
        }
        return player.getOffHandStack().isOf(item) ? Hand.OFF_HAND : null;
    }

    // ---- Aiming

    /** The living entity aimed at within the range, or null. */
    @Nullable
    public static LivingEntity aimedLiving(PlayerEntity player, double range) {
        RayTraceResult trace = Raytrace.traceLiving(player, range,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && e != player);
        if (trace != null && trace.typeOfHit == RayTraceResult.Type.ENTITY && trace.entityHit instanceof LivingEntity le) {
            return le;
        }
        return null;
    }

    /** The aimed point: the block hit within the range, else the end of the range (its block side if any). */
    public static Vec3d aimedPoint(PlayerEntity player, double range) {
        Vec3d eye = player.getEyePos(), end = eye.add(player.getRotationVec(1).multiply(range));
        HitResult hit = player.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getPos();
    }

    /** Whether it rains on the player (the sky above him is open, and the biome has rain). */
    public static boolean rainsOn(PlayerEntity player) {
        return player.getWorld().hasRain(player.getBlockPos().up()) || player.getWorld().hasRain(player.getBlockPos());
    }

    // ---- Damage

    /** A skill attack that ignores the target's hurt cooldown (several hits in a row: Hydra Rush, Rain Barrage). */
    public static void attackRapid(AbilityContext ctx, Entity target, float damage) {
        if (target instanceof LivingEntity living) {
            living.timeUntilRegen = 0;
        }
        ctx.attack(target, damage);
    }

    /**
     * Pushes the entity away from (x, z) horizontally. Not a player whose Vector Reflection is on: it absorbs the
     * attack, the push with it.
     */
    public static void knockback(Entity target, double fromX, double fromZ, double strength, double up) {
        double dx = target.getX() - fromX, dz = target.getZ() - fromZ, d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1e-3 || cn.academy.ability.vanilla.vecmanip.skill.VecReflection.reflects(target)) {
            return;
        }
        target.addVelocity(dx / d * strength, up, dz / d * strength);
        target.velocityModified = true;
    }

    // ---- Sounds (the visual effects are in HydroEffects)

    public static void play(Entity at, SoundEvent sound, float volume, float pitch) {
        at.getWorld().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
    }

    public static void play(Entity in, Vec3d at, SoundEvent sound, float volume, float pitch) {
        in.getWorld().playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
    }

}
