package cn.academy.block.container;

import cn.academy.energy.api.IFItemManager;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

/**
 * @author WeAthFolD
 *
 */
public class SlotIFItem extends Slot {

    public SlotIFItem(Inventory inv, int slot, int x, int y) {
        super(inv, slot, x, y);
    }

    @Override
    public boolean canInsert(ItemStack stack) {
        return (stack != null && IFItemManager.instance.isSupported(stack));
    }

}
