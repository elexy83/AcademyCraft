package cn.lambdalib2.util;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * Port of LambdaLib2 StackUtils.
 * <p>
 * 1.21 item stacks have no mutable NBT tag anymore: custom data lives in the (immutable) CUSTOM_DATA component.
 * {@link #loadTag(ItemStack)} returns a <b>copy</b>; callers that modify it must write it back with
 * {@link #saveTag(ItemStack, NbtCompound)}.
 */
public class StackUtils {

    public static void dropItems(World world, BlockPos pos, Inventory inv) {
        Random rand = new Random();
        for (int i = 0; i < inv.size(); ++i) {
            ItemStack stack = inv.getStack(i);
            if (stack != null && stack.getCount() > 0) {
                float rx = rand.nextFloat() * 0.8F + 0.1F;
                float ry = rand.nextFloat() * 0.8F + 0.1F;
                float rz = rand.nextFloat() * 0.8F + 0.1F;

                ItemEntity entityItem = new ItemEntity(world,
                    pos.getX() + rx, pos.getY() + ry, pos.getZ() + rz, stack.copy());

                float factor = 0.05F;
                entityItem.setVelocity(rand.nextGaussian() * factor,
                        rand.nextGaussian() * factor + 0.2F,
                        rand.nextGaussian() * factor);
                world.spawnEntity(entityItem);
                stack.setCount(0);
            }
        }
    }

    public static boolean isStackDataEqual(ItemStack s1, ItemStack s2) {
        return ItemStack.areItemsAndComponentsEqual(s1, s2);
    }

    /**
     * @return A copy of the stack's custom NBT data (empty compound if none).
     */
    public static NbtCompound loadTag(ItemStack stack) {
        NbtComponent comp = stack.get(DataComponentTypes.CUSTOM_DATA);
        return comp == null ? new NbtCompound() : comp.copyNbt();
    }

    /**
     * Writes back the custom NBT data of a stack (1.12 stacks held the tag directly).
     */
    public static void saveTag(ItemStack stack, NbtCompound tag) {
        if (tag.isEmpty()) {
            stack.remove(DataComponentTypes.CUSTOM_DATA);
        } else {
            stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
        }
    }

}
