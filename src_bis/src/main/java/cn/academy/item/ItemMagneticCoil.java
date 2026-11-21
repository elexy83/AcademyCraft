package cn.academy.item;

import cn.lambdalib2.util.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;

import java.util.List;

public class ItemMagneticCoil extends Item {

    public ItemMagneticCoil() {
        super(new Item.Settings());
    }

    /** addInformation of 1.12 */
    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        for (String line : I18n.translateToLocal("item.ac_magnetic_coil.desc").split("<br>")) {
            tooltip.add(Text.literal(line));
        }
    }

}
