package cn.academy.energy.api.block;

import net.minecraft.item.ItemStack;

/**
 * Interface for items that can store/transfer Imaginary Energy (TP).
 * Port notes: was cn.academy.energy.api.item.ImagEnergyItem in 1.12.2.
 */
public interface ImagEnergyItem {
    double getMaxEnergy();
    double getBandwidth();
    double getEnergy(ItemStack stack);
    void   setEnergy(ItemStack stack, double value);

    default double pull(ItemStack stack, double amount, boolean simulate) {
        double current = getEnergy(stack);
        double pulled = Math.min(current, Math.min(amount, getBandwidth()));
        if (!simulate) setEnergy(stack, current - pulled);
        return pulled;
    }

    default double push(ItemStack stack, double amount, boolean simulate) {
        double current = getEnergy(stack);
        double space = getMaxEnergy() - current;
        double pushed = Math.min(space, Math.min(amount, getBandwidth()));
        if (!simulate) setEnergy(stack, current + pushed);
        return pushed;
    }

    default boolean isSupported(ItemStack stack) {
        return stack.getItem() instanceof ImagEnergyItem;
    }
}
