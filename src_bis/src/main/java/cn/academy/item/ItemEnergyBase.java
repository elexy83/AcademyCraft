package cn.academy.item;

import cn.academy.energy.api.block.ImagEnergyItem;
import cn.academy.util.ItemNbtHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Item that stores and transfers Imaginary Energy (TP).
 *
 * Port notes:
 * - addPropertyOverride (1.12.2 damage-based model) → use ModelPredicateProviderRegistry
 *   on client side (see AcademyCraftClient TODO) with "energy" predicate key.
 * - setMaxDamage for visual bar → energy stored in CUSTOM_DATA component "energy" tag;
 *   getDamage() override returns visual fill level.
 * - IFItemManager.instance → direct ImagEnergyItem interface methods.
 */
public class ItemEnergyBase extends Item implements ImagEnergyItem {

    public final double maxEnergy;
    public final double bandwidth;

    public ItemEnergyBase(double maxEnergy, double bandwidth) {
        super(new Item.Settings().maxCount(1).maxDamage(13));
        this.maxEnergy = maxEnergy;
        this.bandwidth = bandwidth;
    }

    // ---- ImagEnergyItem ----
    @Override public double getMaxEnergy() { return maxEnergy; }
    @Override public double getBandwidth() { return bandwidth; }

    @Override
    public double getEnergy(ItemStack stack) {
        NbtCompound tag = ItemNbtHelper.getOrNull(stack);
        return tag != null ? tag.getDouble("energy") : 0;
    }

    @Override
    public void setEnergy(ItemStack stack, double value) {
        NbtCompound tag = ItemNbtHelper.getOrCreate(stack);
        tag.putDouble("energy", Math.max(0, Math.min(maxEnergy, value)));
        ItemNbtHelper.set(stack, tag);
        int dmg = (int) Math.round(13 * (1.0 - value / maxEnergy));
        stack.setDamage(dmg);
    }

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
        double energy = getEnergy(stack);
        tooltip.add(Text.translatable("ac.tooltip.energy",
                String.format("%.0f", energy), String.format("%.0f", maxEnergy)));
    }
}
