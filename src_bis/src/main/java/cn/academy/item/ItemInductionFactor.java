package cn.academy.item;

import cn.academy.util.ItemNbtHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/**
 * Induction Factor item — determines which category a player learns.
 * Metadata 0 = Electromaster, 1 = Meltdowner, 2 = Teleporter, 3 = Vector Manipulator.
 *
 * Port notes:
 * - Meta-based multi-variant (damage 0-3) → store category index in CUSTOM_DATA component.
 * - Model variants registered as ModelPredicateProvider on client (TODO).
 */
public class ItemInductionFactor extends Item {

    public ItemInductionFactor() {
        super(new Item.Settings().maxCount(1));
    }

    public int getCategoryIndex(ItemStack stack) {
        NbtCompound tag = ItemNbtHelper.getOrNull(stack);
        return tag != null ? tag.getInt("catIdx") : 0;
    }

    public ItemStack forCategory(int idx) {
        ItemStack stack = new ItemStack(this);
        NbtCompound tag = ItemNbtHelper.getOrCreate(stack);
        tag.putInt("catIdx", idx);
        ItemNbtHelper.set(stack, tag);
        return stack;
    }

    public static final int ELECTROMASTER = 0;
    public static final int MELTDOWNER    = 1;
    public static final int TELEPORTER    = 2;
    public static final int VECMANIP      = 3;
}
