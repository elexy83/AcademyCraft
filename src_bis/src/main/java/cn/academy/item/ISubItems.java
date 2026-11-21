package cn.academy.item;

import net.minecraft.item.ItemStack;

import java.util.function.Consumer;

/**
 * 1.12 Item#getSubItems(CreativeTabs, NonNullList): items exposing several variants in the creative tab.
 */
public interface ISubItems {
    void getSubItems(Consumer<ItemStack> items);
}
