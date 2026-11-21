package cn.academy.block.container;

import cn.academy.ACItems;
import cn.academy.item.ItemMatterUnit.MatterMaterial;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

/**
 * @author WeAthFolD
 */
public class SlotMatterUnit extends Slot {

    final MatterMaterial material;

    public SlotMatterUnit(Inventory inv, int slot, int x, int y) {
        this(inv, null, slot, x, y);
    }

    public SlotMatterUnit(Inventory inv, MatterMaterial mat, int slot, int x, int y) {
        super(inv, slot, x, y);
        material = mat;
    }

    @Override
    public boolean canInsert(ItemStack stack) {
        return (stack != null &&
                stack.getItem() == ACItems.matter_unit &&
                (material == null || ACItems.matter_unit.getMaterial(stack) == material));
    }

}
