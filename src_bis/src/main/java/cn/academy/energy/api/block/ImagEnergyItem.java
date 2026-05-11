package cn.academy.energy.api.block;

import net.minecraft.item.ItemStack;

/**
 * Interface for items that can store/transfer Imaginary Energy (TP).
 * Literal port (pure data interface). Logic is in IFItemManager.
 */
public interface ImagEnergyItem {

    double getMaxEnergy();

    double getBandwidth();

    void setEnergy(ItemStack stack, double value);

    default double getEnergy(ItemStack stack) {
        return cn.academy.energy.api.IFItemManager.instance.getEnergy(stack);
    }
}
