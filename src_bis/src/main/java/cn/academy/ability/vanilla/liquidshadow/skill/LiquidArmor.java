package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.item.LiquidItems;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Liquid Armor (Liquid Shadow, level 3): a piece of liquid metal armor in each free armor slot (a capsule each, as
 * many as the capsules allow; the chestplate first). Worn liquid armor melts back into capsules instead.
 */
public class LiquidArmor extends Skill {

    public static final LiquidArmor INSTANCE = new LiquidArmor();

    /** The order in which the pieces are made when the capsules are short. */
    private static final ArmorItem[] ORDER = { LiquidItems.LIQUID_CHESTPLATE, LiquidItems.LIQUID_LEGGINGS,
            LiquidItems.LIQUID_HELMET, LiquidItems.LIQUID_BOOTS };

    private LiquidArmor() {
        super("liquid_armor", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends LSContext.Press<LiquidArmor> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            // the pieces worn or kept in the inventory melt back into capsules
            if (LSHelper.meltAll(player, item -> LiquidItems.isLiquidArmor(new ItemStack(item))) > 0) {
                LSEffects.splash(player, player.getPos().add(0, 1, 0), 0.9f);
                LSHelper.play(player, LSSounds.MELT, 1.0f, 1.0f);
                return false;
            }
            List<ArmorItem> free = new ArrayList<>();
            for (ArmorItem item : ORDER) {
                if (player.getEquippedStack(item.getSlotType()).isEmpty()) {
                    free.add(item);
                }
            }
            if (free.isEmpty()) {
                LSHelper.fail(player, "no_free_slot");
                return false;
            }
            int n = player.isCreative() ? free.size() : Math.min(free.size(), LSHelper.capsules(player));
            if (n <= 0) {
                LSHelper.fail(player, "need_capsules", 1);
                return false;
            }
            if (!consume(lerp(8, 5) * n, lerp(40, 25) * n)) {
                return false;
            }
            LSHelper.take(player, n);
            int protection = LSHelper.alloyLevel(player, 4);
            for (int i = 0; i < n; ++i) {
                ItemStack stack = LiquidItems.armor(free.get(i), exp());
                LiquidItems.markFormed(stack, player.getWorld().getTime()); // its pieces set one by one, on 2C
                LSHelper.enchant(player.getWorld(), stack, Enchantments.PROTECTION, protection);
                player.equipStack(free.get(i).getSlotType(), stack);
            }
            LSEffects.splash(player, player.getPos().add(0, 1, 0), 1.0f);
            LSHelper.play(player, LSSounds.ARMOR, 1.0f, 1.0f);
            ctx.addSkillExp(0.004f * n);
            alloyExp();
            return false;
        }

    }

}
