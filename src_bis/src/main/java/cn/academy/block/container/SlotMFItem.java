package cn.academy.block.container;

import cn.academy.crafting.MetalFormerRecipes;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

/**
 * @author KSkun
 */
public class SlotMFItem extends Slot {

    private int slot;

    public SlotMFItem(Inventory inv, int _slot, int x, int y) {
        super(inv, _slot, x, y);
        slot = _slot;
    }

    @Override
    public boolean canInsert(ItemStack stack) {
        if(slot == 0) {
            for (MetalFormerRecipes.RecipeObject obj : MetalFormerRecipes.INSTANCE.getAllRecipes()) {
                if (obj.input.getItem() == stack.getItem()) return true;
            }
        }
        return false;
    }

}
