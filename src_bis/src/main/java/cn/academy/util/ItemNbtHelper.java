package cn.academy.util;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/** Compatibility helper: replaces 1.12.2 stack.getNbt() / getOrCreateNbt() for 1.21.1. */
public final class ItemNbtHelper {
    private ItemNbtHelper() {}

    public static NbtCompound getOrNull(ItemStack stack) {
        var comp = stack.get(DataComponentTypes.CUSTOM_DATA);
        return comp != null ? comp.copyNbt() : null;
    }

    public static NbtCompound getOrCreate(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
    }

    public static void set(ItemStack stack, NbtCompound tag) {
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
    }
}
