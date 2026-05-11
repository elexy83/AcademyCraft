package cn.academy.block.screen;

import cn.academy.ACScreenHandlers;
import cn.academy.block.tileentity.TileNode;
import cn.academy.energy.api.block.ImagEnergyItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import org.jetbrains.annotations.Nullable;

public class NodeScreenHandler extends ScreenHandler {

    private static final int MACHINE_SLOTS = 2;

    private final Inventory machineInv;
    private final PropertyDelegate delegate;

    public NodeScreenHandler(int syncId, PlayerInventory playerInv, @Nullable TileNode tile) {
        this(syncId, playerInv,
                tile != null ? (Inventory)new SimpleInventory(MACHINE_SLOTS) : new SimpleInventory(MACHINE_SLOTS), // TODO properly implement Inventory on TileNode
                new ArrayPropertyDelegate(1)); // 0: energy
        if (tile != null) {
            delegate.set(0, (int) tile.getEnergy());
        }
    }

    private NodeScreenHandler(int syncId, PlayerInventory playerInv,
            Inventory machineInv, PropertyDelegate delegate) {
        super(ACScreenHandlers.NODE, syncId);
        this.machineInv = machineInv;
        this.delegate   = delegate;

        checkSize(machineInv, MACHINE_SLOTS);
        checkDataCount(delegate, 1);

        // Machine slots (0=charge IN to node, 1=charge OUT from node)
        addSlot(new BatterySlot(machineInv, 0, 44, 49));
        addSlot(new BatterySlot(machineInv, 1, 116, 49));

        // Player inventory (rows 0-2)
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));

        // Hotbar
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInv, col, 8 + col * 18, 142));

        addProperties(delegate);
    }

    public int getEnergyStored() { return delegate.get(0); }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();

        if (index < MACHINE_SLOTS) {
            if (!insertItem(stack, MACHINE_SLOTS, slots.size(), true))
                return ItemStack.EMPTY;
        } else {
            if (stack.getItem() instanceof ImagEnergyItem) {
                if (!insertItem(stack, 0, MACHINE_SLOTS, false))
                    return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
        else slot.markDirty();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTakeItem(player, stack);
        return original;
    }

    @Override
    public boolean canUse(PlayerEntity player) { return machineInv.canPlayerUse(player); }

    private static class BatterySlot extends Slot {
        BatterySlot(Inventory inv, int index, int x, int y) { super(inv, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) { return stack.getItem() instanceof ImagEnergyItem; }
    }
}
