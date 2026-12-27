package cn.academy.ability.vanilla.darkmatter;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.SkillDamageSource;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle;
import cn.academy.ability.vanilla.darkmatter.skill.SunlightPrism;
import cn.academy.ability.vanilla.darkmatter.skill.UnknownMatter;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Shared helpers of the Dark Matter skills (not part of the original mod).
 */
public final class DarkMatterHelper {

    private DarkMatterHelper() {}

    public static final String LANG = "ac.ability.darkmatter.";

    public static void fail(PlayerEntity player, String key, Object... args) {
        player.sendMessage(Text.translatable(LANG + key, args).formatted(Formatting.RED), true);
    }

    public static void info(PlayerEntity player, String key, Object... args) {
        player.sendMessage(Text.translatable(LANG + key, args).formatted(Formatting.WHITE), true);
    }

    /** Fails with a message if the player's wings aren't out. */
    public static boolean checkWings(PlayerEntity player) {
        if (DarkMatterData.get(player).wings) {
            return true;
        }
        fail(player, "no_wings");
        return false;
    }

    // ---- Targets

    /** Entities a skill of the player may hit: living, not him, not his beetle nor his tamed pets. */
    public static boolean isFoe(PlayerEntity player, Entity e) {
        if (!(e instanceof LivingEntity) || e == player || !e.isAlive() || e.isSpectator()) {
            return false;
        }
        if (e instanceof TameableEntity t && t.isTamed() && player.getUuid().equals(t.getOwnerUuid())) {
            return false;
        }
        return !(e instanceof EntityWhiteBeetle b && player.getUuid().equals(b.getOwnerUuid()));
    }

    /** The foes in a cone in front of the player (from his eyes, along his look). */
    public static List<LivingEntity> inCone(PlayerEntity player, double range, double halfAngleDeg) {
        Vec3d eye = player.getEyePos(), look = player.getRotationVec(1);
        double cos = Math.cos(Math.toRadians(halfAngleDeg));
        return player.getWorld().getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(range), e -> {
            if (!isFoe(player, e)) {
                return false;
            }
            Vec3d to = e.getPos().add(0, e.getHeight() * 0.5, 0).subtract(eye);
            double d = to.length();
            return d <= range + e.getWidth() / 2 && (d < 0.8 || to.dotProduct(look) / d >= cos);
        });
    }

    /** The foes along a line from the player's eyes (radius around it), up to the first block. */
    public static List<LivingEntity> onLine(PlayerEntity player, double range, double radius) {
        Vec3d eye = player.getEyePos(), look = player.getRotationVec(1);
        double length = blockDistance(player, range);
        Vec3d end = eye.add(look.multiply(length));
        return player.getWorld().getEntitiesByClass(LivingEntity.class, new Box(eye, end).expand(radius + 1), e -> {
            if (!isFoe(player, e)) {
                return false;
            }
            Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
            double t = MathUtils.clampd(0, length, c.subtract(eye).dotProduct(look));
            return c.distanceTo(eye.add(look.multiply(t))) <= radius + e.getWidth() / 2;
        });
    }

    /** The distance from the player's eyes to the first block along his look (or the range). */
    public static double blockDistance(PlayerEntity player, double range) {
        Vec3d eye = player.getEyePos(), end = eye.add(player.getRotationVec(1).multiply(range));
        HitResult hit = player.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? range : hit.getPos().distanceTo(eye);
    }

    // ---- Damage

    /**
     * An attack of a Dark Matter skill: with Unknown Matter learned, it ignores a part of the armor (20 % to 100 %)
     * and goes through the shields (see pierces). Returns whether it reaches the target: not when his Vector Reflection
     * stops it (the reflection absorbs the damage and sends it back), then what comes with the attack (a push, fire)
     * must not touch him either.
     */
    public static boolean attack(AbilityContext ctx, Entity target, float damage) {
        boolean reflected = VecReflection.reflects(target) && !(ctx.skill != SunlightPrism.INSTANCE &&
                ctx.aData.isSkillLearned(UnknownMatter.INSTANCE));
        attackRaw(ctx, target, damage);
        return !reflected;
    }

    private static void attackRaw(AbilityContext ctx, Entity target, float damage) {
        AbilityData aData = ctx.aData;
        if (target instanceof LivingEntity living && aData.isSkillLearned(UnknownMatter.INSTANCE)) {
            float ignore = MathUtils.lerpf(0.2f, 1.0f, aData.getSkillExp(UnknownMatter.INSTANCE));
            float reduced = DamageUtil.getDamageLeft(living, damage, new SkillDamageSource(ctx.player, ctx.skill),
                    living.getArmor(), (float) living.getAttributeValue(EntityAttributes.GENERIC_ARMOR_TOUGHNESS));
            ctx.attackIgnoreArmor(target, reduced + ignore * (damage - reduced));
            AbilityContext.of(ctx.player, UnknownMatter.INSTANCE).addSkillExp(0.0008f);
        } else {
            ctx.attack(target, damage);
        }
    }

    /**
     * Whether a damage goes through the shields (Meltdowner's Light Shield, VecManip's Vector Reflection and Vector
     * Deviation): the damage of a Dark Matter skill whose attacker learned Unknown Matter.
     */
    public static boolean pierces(DamageSource source) {
        return source instanceof SkillDamageSource s && s.skill != null &&
                s.skill.getCategory() == VanillaCategories.darkMatter && s.getAttacker() instanceof PlayerEntity p &&
                AbilityData.get(p).isSkillLearned(UnknownMatter.INSTANCE);
    }

    /**
     * Whether a damage goes through Vector Reflection: as pierces, except the light of Sunlight Prism, which VecManip
     * reflects (user's choice after the multiplayer tests, 2026-12-13; the Matter Sphere goes through).
     */
    public static boolean piercesReflection(DamageSource source) {
        return pierces(source) && ((SkillDamageSource) source).skill != SunlightPrism.INSTANCE;
    }

    /** Pushes the entity along a direction. */
    public static void push(Entity target, Vec3d dir, double strength, double up) {
        target.addVelocity(dir.x * strength, up, dir.z * strength);
        target.velocityModified = true;
    }

    public static void play(Entity at, SoundEvent sound, float volume, float pitch) {
        at.getWorld().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
    }

    public static void play(Entity in, Vec3d at, SoundEvent sound, float volume, float pitch) {
        in.getWorld().playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
    }

}
