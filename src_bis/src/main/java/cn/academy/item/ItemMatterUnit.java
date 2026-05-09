package cn.academy.item;

import cn.academy.util.ItemNbtHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/**
 * Matter Unit item — used by Meltdowner to convert matter.
 * Meta 0 = empty, 1 = contains phase liquid.
 */
public class ItemMatterUnit extends Item {
    public ItemMatterUnit() { super(new Item.Settings().maxCount(16)); }

    public boolean hasPhaseLiquid(ItemStack stack) {
        NbtCompound tag = ItemNbtHelper.getOrNull(stack);
        return tag != null && tag.getBoolean("phase");
    }
}
