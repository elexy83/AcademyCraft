package cn.academy.item;

import cn.academy.energy.api.IFItemManager;
import cn.academy.energy.api.item.ImagEnergyItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.Consumer;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: the "energy" model predicate is registered client side (ItemModelPredicates, {@link #getEnergyProperty}).
 */
public class ItemEnergyBase extends Item implements ImagEnergyItem, ISubItems {

    protected static IFItemManager itemManager = IFItemManager.instance;

    public final double maxEnergy;
    public final double bandwidth;

    public ItemEnergyBase(double _maxEnergy, double _bandwidth) {
        // setMaxStackSize(1); setMaxDamage(13)
        this(new Item.Settings(), _maxEnergy, _bandwidth);
    }

    protected ItemEnergyBase(Item.Settings settings, double _maxEnergy, double _bandwidth) {
        super(settings.maxCount(1).maxDamage(13));
        maxEnergy = _maxEnergy;
        bandwidth = _bandwidth;
    }

    /** The "energy" item property of the original. */
    public static float getEnergyProperty(ItemStack stack) {
        int damage = stack.getDamage();
        if (damage < 3)
            return 1.0f;
        if (damage > 10)
            return 0.0f;
        return 0.5f;
    }

    @Override
    public double getMaxEnergy() {
        return maxEnergy;
    }

    @Override
    public double getBandwidth() {
        return bandwidth;
    }

    @Override
    public void getSubItems(Consumer<ItemStack> items)
    {
        ItemStack is = new ItemStack(this);
        items.accept(is);
        itemManager.charge(is, 0, true);

        is = new ItemStack(this);
        itemManager.charge(is, Double.MAX_VALUE, true);
        items.accept(is);
    }

    /** addInformation of 1.12 */
    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.literal(itemManager.getDescription(stack)));
    }

}
