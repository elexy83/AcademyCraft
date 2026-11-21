package cn.academy.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/**
 * The remote control of Shokuhou Misaki: the Mental Out skills can only be cast with it in a hand.
 * Not part of the original mod.
 */
public class ItemRemoteControl extends Item {

    public ItemRemoteControl() {
        super(new Item.Settings().maxCount(1));
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.ac_remote_control.desc").formatted(Formatting.GRAY));
    }

}
