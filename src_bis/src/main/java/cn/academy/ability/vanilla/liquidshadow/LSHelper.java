package cn.academy.ability.vanilla.liquidshadow;

import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone;
import cn.academy.ability.vanilla.liquidshadow.item.LiquidItems;
import cn.academy.ability.vanilla.liquidshadow.skill.EnchantedAlloy;
import cn.academy.ability.vanilla.liquidshadow.skill.LiquidRecall;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Shared helpers of the Liquid Shadow skills (not part of the original mod): the capsules of liquid metal (anywhere in
 * the inventory), the recovery of thrown liquid, the enchantments of Enchanted Alloy.
 */
public final class LSHelper {

    private LSHelper() {}

    public static final String LANG = "ac.ability.liquidshadow.";

    /** Recovery range of the thrown liquid without Liquid Recall. */
    public static final double BASE_RECOVERY = 2.5;

    public static void fail(PlayerEntity player, String key, Object... args) {
        player.sendMessage(Text.translatable(LANG + key, args).formatted(Formatting.RED), true);
    }

    public static void info(PlayerEntity player, String key, Object... args) {
        player.sendMessage(Text.translatable(LANG + key, args).formatted(Formatting.GRAY), true);
    }

    // ---- Capsules

    /** The capsules in the player's inventory. */
    public static int capsules(PlayerEntity player) {
        PlayerInventory inv = player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.size(); ++i) {
            if (inv.getStack(i).isOf(LiquidItems.LIQUID_CAPSULE)) {
                n += inv.getStack(i).getCount();
            }
        }
        return n;
    }

    /** Takes n capsules from the inventory (none taken in creative); false, with a message, if there aren't enough. */
    public static boolean take(PlayerEntity player, int n) {
        if (player.isCreative()) {
            return true;
        }
        if (capsules(player) < n) {
            fail(player, "need_capsules", n);
            return false;
        }
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.size() && n > 0; ++i) {
            ItemStack stack = inv.getStack(i);
            if (stack.isOf(LiquidItems.LIQUID_CAPSULE)) {
                int k = Math.min(n, stack.getCount());
                stack.decrement(k);
                n -= k;
            }
        }
        return true;
    }

    /** Whether the player has n capsules (always in creative); a message if not. */
    public static boolean has(PlayerEntity player, int n) {
        if (player.isCreative() || capsules(player) >= n) {
            return true;
        }
        fail(player, "need_capsules", n);
        return false;
    }

    /** Gives n capsules back (dropped at his feet if his inventory is full; nothing in creative). */
    public static void give(PlayerEntity player, int n) {
        if (player.isCreative() || n <= 0) {
            return;
        }
        ItemStack stack = new ItemStack(LiquidItems.LIQUID_CAPSULE, n);
        if (!player.getInventory().insertStack(stack) && !stack.isEmpty()) {
            player.dropItem(stack, false);
        }
    }

    /**
     * Melts back into capsules the items of the inventory (worn ones included) that match, one capsule each. Returns
     * how many were melted.
     */
    public static int meltAll(PlayerEntity player, java.util.function.Predicate<net.minecraft.item.Item> which) {
        PlayerInventory inv = player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.size(); ++i) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && which.test(stack.getItem())) {
                n += stack.getCount();
                inv.setStack(i, ItemStack.EMPTY);
            }
        }
        give(player, n);
        return n;
    }

    // ---- Passives

    /** The range in which the player gets back his thrown liquid (Liquid Recall extends it). */
    public static double recoveryRange(PlayerEntity player) {
        AbilityData aData = AbilityData.get(player);
        return aData.isSkillLearned(LiquidRecall.INSTANCE) ?
                BASE_RECOVERY + MathUtils.lerpf(8, 20, aData.getSkillExp(LiquidRecall.INSTANCE)) : BASE_RECOVERY;
    }

    /** The experience of Enchanted Alloy, -1 if not learned. */
    public static float alloy(PlayerEntity player) {
        AbilityData aData = AbilityData.get(player);
        return aData.isSkillLearned(EnchantedAlloy.INSTANCE) ? aData.getSkillExp(EnchantedAlloy.INSTANCE) : -1;
    }

    /** An enchantment level given by Enchanted Alloy: 0 if not learned, else 1 to max with its experience. */
    public static int alloyLevel(PlayerEntity player, int max) {
        float exp = alloy(player);
        return exp < 0 ? 0 : 1 + (int) ((max - 1) * exp + 1e-4f);
    }

    public static void enchant(World world, ItemStack stack, RegistryKey<Enchantment> key, int level) {
        if (level > 0) {
            world.getRegistryManager().get(RegistryKeys.ENCHANTMENT).getEntry(key)
                    .ifPresent(e -> stack.addEnchantment(e, level));
        }
    }

    // ---- Targets

    /** Entities the player's liquid may hit: living, not him, not his clones nor his tamed pets. */
    public static boolean isFoe(PlayerEntity player, Entity e) {
        if (!(e instanceof LivingEntity) || e == player || !e.isAlive() || e.isSpectator()) {
            return false;
        }
        return !(e instanceof TameableEntity t && t.isTamed() && player.getUuid().equals(t.getOwnerUuid())) &&
                !(e instanceof EntityLiquidClone c && player.getUuid().equals(c.getOwnerUuid()));
    }

    /** A skill attack ignoring the given fraction of the target's armor (Breach of the hammer). */
    public static void attack(cn.academy.ability.AbilityContext ctx, Entity target, float damage, float breach) {
        if (breach > 0 && target instanceof LivingEntity living) {
            float reduced = net.minecraft.entity.DamageUtil.getDamageLeft(living, damage,
                    new cn.academy.ability.SkillDamageSource(ctx.player, ctx.skill), living.getArmor(),
                    (float) living.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ARMOR_TOUGHNESS));
            ctx.attackIgnoreArmor(target, reduced + breach * (damage - reduced));
        } else {
            ctx.attack(target, damage);
        }
    }

    /**
     * Pushes the entity along a direction. Not a player whose Vector Reflection is on: it absorbs the attack, the push
     * with it.
     */
    public static void push(Entity target, Vec3d dir, double strength, double up) {
        if (cn.academy.ability.vanilla.vecmanip.skill.VecReflection.reflects(target)) {
            return;
        }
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
