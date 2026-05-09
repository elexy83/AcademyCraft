package cn.academy.item;

import cn.academy.util.ItemNbtHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/**
 * Matrix Core item — determines Matrix tier.
 * Meta 0 = Basic, 1 = Standard, 2 = Advanced.
 * Port: stored in CUSTOM_DATA component "tier".
 */
public class ItemMatrixCore extends Item {
    public ItemMatrixCore() { super(new Item.Settings()); }

    public int getTier(ItemStack stack) {
        NbtCompound tag = ItemNbtHelper.getOrNull(stack);
        return tag != null ? tag.getInt("tier") : 0;
    }
}
