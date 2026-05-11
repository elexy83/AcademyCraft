package cn.academy.energy.api;

import cn.academy.energy.api.block.ImagEnergyItem;
import cn.academy.util.ItemNbtHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/**
 * Literal port of IFItemManager (original was EnergyItemManager implementation).
 */
public final class IFItemManager {

    public static final IFItemManager instance = new IFItemManager();

    private IFItemManager() {}

    public double getEnergy(ItemStack stack) {
        if (!isSupported(stack)) return 0;
        NbtCompound tag = ItemNbtHelper.getOrNull(stack);
        return tag != null ? tag.getDouble("energy") : 0;
    }

    public double getMaxEnergy(ItemStack stack) {
        return ((ImagEnergyItem) stack.getItem()).getMaxEnergy();
    }

    public void setEnergy(ItemStack stack, double amt) {
        ImagEnergyItem item = (ImagEnergyItem) stack.getItem();
        amt = Math.max(0, Math.min(item.getMaxEnergy(), amt));
        NbtCompound tag = ItemNbtHelper.getOrCreate(stack);
        tag.putDouble("energy", amt);
        ItemNbtHelper.set(stack, tag);
    }

    /** @return How much energy was successfully pushed into the stack. */
    public double push(ItemStack stack, double amt, boolean ignoreBandwidth) {
        ImagEnergyItem item = (ImagEnergyItem) stack.getItem();
        double cur = getEnergy(stack);
        double max = item.getMaxEnergy();
        double limit = ignoreBandwidth ? Double.MAX_VALUE : item.getBandwidth();
        
        double canAccept = max - cur;
        double push = Math.min(amt, Math.min(canAccept, limit));
        
        setEnergy(stack, cur + push);
        return push;
    }

    public double pull(ItemStack stack, double amt, boolean ignoreBandwidth) {
        ImagEnergyItem item = (ImagEnergyItem) stack.getItem();
        double cur = getEnergy(stack);
        double limit = ignoreBandwidth ? Double.MAX_VALUE : item.getBandwidth();
        
        double pull = Math.min(amt, Math.min(cur, limit));
        
        setEnergy(stack, cur - pull);
        return pull;
    }

    public boolean isSupported(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ImagEnergyItem;
    }
}
