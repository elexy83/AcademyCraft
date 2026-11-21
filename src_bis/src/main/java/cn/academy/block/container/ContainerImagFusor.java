package cn.academy.block.container;

import cn.academy.ACItems;
import cn.academy.block.tileentity.TileImagFusor;
import cn.academy.crafting.ImagFusorRecipes;
import cn.academy.item.ItemMatterUnit;
import cn.academy.energy.api.IFItemManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

import static cn.academy.block.tileentity.TileImagFusor.*;

/**
 * @author WeAthFolD
 *
 */
public class ContainerImagFusor extends TechUIContainer<TileImagFusor> {

    public ContainerImagFusor(TileImagFusor _tile, PlayerEntity _player) {
        super(_player, _tile);

        initInventory();
    }

    private void initInventory() {
        this.addSlot(new SlotCrystal(tile, SLOT_INPUT, 13, 49));
        this.addSlot(new SlotCrystal(tile, SLOT_OUTPUT, 143, 49));
        this.addSlot(new SlotMatterUnit(tile, ItemMatterUnit.MAT_PHASE_LIQUID, SLOT_IMAG_INPUT, 13, 10));
        this.addSlot(new SlotMatterUnit(tile, ItemMatterUnit.MAT_PHASE_LIQUID, SLOT_IMAG_OUTPUT, 143, 10));
        this.addSlot(new SlotIFItem(tile, SLOT_ENERGY_INPUT, 42, 80));

        mapPlayerInventory();

        ItemMatterUnit unit = ACItems.matter_unit;
        SlotGroup inventoryGroup = gRange(4, slots.size());

        this.addTransferRule(inventoryGroup,
                stack -> unit.getMaterial(stack) == ItemMatterUnit.MAT_PHASE_LIQUID,
                gSlots(2));

        this.addTransferRule(inventoryGroup,
                stack -> IFItemManager.instance.isSupported(stack),
                gSlots(3));

        this.addTransferRule(inventoryGroup, gSlots(0));

        this.addTransferRule(gRange(0, 4), inventoryGroup);
    }

    /**
     * @author KSkun
     */
    private static class SlotCrystal extends Slot {

        private int slot;

        public SlotCrystal(Inventory inv, int _slot, int x, int y) {
            super(inv, _slot, x, y);
            slot = _slot;
        }

        @Override
        public boolean canInsert(ItemStack stack) {
            if(slot == 0) {
                for (ImagFusorRecipes.IFRecipe obj : ImagFusorRecipes.INSTANCE.getAllRecipe()) {
                    if (obj.consumeType.getItem() == stack.getItem()) return true;
                }
            }
            return false;
        }

    }
}
