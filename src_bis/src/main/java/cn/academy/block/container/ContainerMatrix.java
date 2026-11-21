package cn.academy.block.container;

import cn.academy.ACItems;
import cn.academy.block.tileentity.TileMatrix;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

/**
 * @author WeAthFolD
 */
public class ContainerMatrix extends TechUIContainer<TileMatrix> {

    public ContainerMatrix(TileMatrix _tile, PlayerEntity _player) {
        super(_player, _tile);

        initInventory();
    }

    private void initInventory() {
        this.addSlot(new SlotPlate(tile, 0, 78, 11));
        this.addSlot(new SlotPlate(tile, 1, 53, 60));
        this.addSlot(new SlotPlate(tile, 2, 104, 60));

        this.addSlot(new SlotCore(tile, 3, 78, 36));

        mapPlayerInventory();

        SlotGroup invGroup = gRange(4, 4 + 36);

        addTransferRule(invGroup, stack -> stack.getItem() == ACItems.constraint_plate, gSlots(0, 1, 2));
        addTransferRule(invGroup, stack -> stack.getItem() == ACItems.mat_core, gSlots(3));
        addTransferRule(gRange(0, 4), invGroup);
    }

    public static class SlotCore extends Slot {

        public SlotCore(Inventory inv, int slot, int x, int y) {
            super(inv, slot, x, y);
        }

        @Override
        public boolean canInsert(ItemStack stack) {
            return !stack.isEmpty() && stack.getItem() == ACItems.mat_core;
        }

    }

    public static class SlotPlate extends Slot {

        public SlotPlate(Inventory inv, int slot, int x, int y) {
            super(inv, slot, x, y);
        }

        @Override
        public boolean canInsert(ItemStack stack) {
            return !stack.isEmpty() && stack.getItem() == ACItems.constraint_plate;
        }

    }

}
