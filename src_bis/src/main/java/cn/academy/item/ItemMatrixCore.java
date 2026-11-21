package cn.academy.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.function.Consumer;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: the level is the 1.12 metadata ({@link ItemMeta}).
 */
public class ItemMatrixCore extends Item implements ISubItems {

    int LEVELS = 3;

    public ItemMatrixCore() {
        // setHasSubtypes(true)
        super(new Item.Settings());
    }

    @Override
    public String getTranslationKey(ItemStack stack) {
        return super.getTranslationKey(stack) + "_" + ItemMeta.get(stack);
    }

    @Override
    public void getSubItems(Consumer<ItemStack> items) {
        for(int i = 0; i < LEVELS; ++i)
            items.accept(ItemMeta.stack(this, 1, i));
    }

}
