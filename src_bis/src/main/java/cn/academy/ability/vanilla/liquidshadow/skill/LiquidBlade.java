package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.item.LiquidItems;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Hand;

import java.util.function.Function;

/**
 * Liquid Blade (Liquid Shadow, level 1): with an empty main hand, a capsule becomes a sword of liquid metal (from iron
 * to beyond netherite). With the sword in hand, it melts back into a capsule. Liquid Pick works the same way.
 */
public class LiquidBlade extends Skill {

    public static final LiquidBlade INSTANCE = new LiquidBlade();

    private LiquidBlade() {
        super("liquid_blade", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    /**
     * Melts the tool back into a capsule if the player has one (anywhere in the inventory: it stays until the skill is
     * used again), or makes it in the empty main hand.
     */
    static boolean makeOrMelt(LSContext<?> c, Item item, Function<Float, ItemStack> maker,
                              RegistryKey<Enchantment> enchantment, int maxLevel) {
        PlayerEntity player = c.player;
        if (LSHelper.meltAll(player, item::equals) > 0) {
            LSEffects.splash(player, player.getEyePos().add(player.getRotationVec(1).multiply(0.6)).add(0, -0.4, 0), 0.4f);
            LSHelper.play(player, LSSounds.MELT, 1.0f, 1.0f);
            return false;
        }
        ItemStack held = player.getMainHandStack();
        if (!held.isEmpty()) {
            LSHelper.fail(player, "need_empty_hand");
            return false;
        }
        if (!LSHelper.has(player, 1) || !c.consume(c.lerp(12, 8), c.lerp(60, 40))) {
            return false;
        }
        LSHelper.take(player, 1);
        ItemStack stack = maker.apply(c.exp());
        LiquidItems.markFormed(stack, player.getWorld().getTime());
        LSHelper.enchant(player.getWorld(), stack, enchantment, LSHelper.alloyLevel(player, maxLevel));
        player.setStackInHand(Hand.MAIN_HAND, stack);
        LSEffects.splash(player, player.getEyePos().add(player.getRotationVec(1).multiply(0.6)).add(0, -0.4, 0), 0.5f);
        LSHelper.play(player, LSSounds.FORM, 1.0f, 1.0f);
        c.ctx.addSkillExp(0.005f);
        c.alloyExp();
        return false;
    }

    public static class Ctx extends LSContext.Press<LiquidBlade> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            return makeOrMelt(this, LiquidItems.LIQUID_SWORD, LiquidItems::sword, Enchantments.SHARPNESS, 5);
        }

    }

}
