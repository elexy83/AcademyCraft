package cn.academy.block.screen;

import cn.academy.ACScreenHandlers;
import cn.academy.block.tileentity.TileMetalFormer;
import cn.academy.crafting.MetalFormerRecipes.Mode;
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

/**
 * Screen handler for the Metal Former.
 * Machine slots: 0=IN, 1=OUT, 2=BATTERY.
 * Player slots: 3–38 (inventory 3–29, hotbar 30–38).
 */
public class MetalFormerScreenHandler extends ScreenHandler {

    private static final int MACHINE_SLOTS = 3;

    private final Inventory machineInv;
    private final PropertyDelegate delegate;
    @Nullable
    private final TileMetalFormer tile;

    // Client-side constructor
    public MetalFormerScreenHandler(int syncId, PlayerInventory playerInv, net.minecraft.util.math.BlockPos pos) {
        this(syncId, playerInv, (TileMetalFormer) playerInv.player.getWorld().getBlockEntity(pos));
    }

    // Server-side constructor (called from TileMetalFormer.createMenu)
    public MetalFormerScreenHandler(int syncId, PlayerInventory playerInv, @Nullable TileMetalFormer tile) {
        this(syncId, playerInv, tile,
                tile != null ? tile : new SimpleInventory(MACHINE_SLOTS),
                tile != null ? tile.delegate : new ArrayPropertyDelegate(3));
    }

    // Shared constructor
    private MetalFormerScreenHandler(int syncId, PlayerInventory playerInv,
            @Nullable TileMetalFormer tile, Inventory machineInv, PropertyDelegate delegate) {
        super(ACScreenHandlers.METAL_FORMER, syncId);
        this.tile       = tile;
        this.machineInv = machineInv;
        this.delegate   = delegate;

        checkSize(machineInv, MACHINE_SLOTS);
        checkDataCount(delegate, 3);

        // Machine slots
        addSlot(new Slot(machineInv, TileMetalFormer.SLOT_IN,      13,  49));
        addSlot(new OutputSlot(machineInv, TileMetalFormer.SLOT_OUT, 143, 49));
        addSlot(new BatterySlot(machineInv, TileMetalFormer.SLOT_BATTERY, 42, 80));

        // Player inventory (rows 0-2)
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));

        // Hotbar
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInv, col, 8 + col * 18, 142));

        addProperties(delegate);
    }

    // ---- Synced getters (read from PropertyDelegate on client) ----

    public int    getWorkCounter()   { return delegate.get(0); }
    public Mode   getMode()          { Mode[] m = Mode.values(); int v = delegate.get(1); return m[Math.max(0, Math.min(v, m.length - 1))]; }
    public double getWorkProgress()  { return (double) getWorkCounter() / TileMetalFormer.WORK_TICKS; }
    public int    getEnergyStored()  { return delegate.get(2); }

    // ---- Button clicks (called on server via interactionManager.clickButton) ----

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {
        if (tile != null) {
            tile.cycleMode(id == 0 ? 1 : -1);
            return true;
        }
        return false;
    }

    // ---- Quick move ----

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();

        if (index < MACHINE_SLOTS) {
            // Machine → player
            if (!insertItem(stack, MACHINE_SLOTS, slots.size(), true))
                return ItemStack.EMPTY;
        } else {
            // Player → machine: try battery first if applicable, then input
            if (stack.getItem() instanceof ImagEnergyItem) {
                if (!insertItem(stack, TileMetalFormer.SLOT_BATTERY, TileMetalFormer.SLOT_BATTERY + 1, false))
                    return ItemStack.EMPTY;
            } else {
                if (!insertItem(stack, TileMetalFormer.SLOT_IN, TileMetalFormer.SLOT_IN + 1, false))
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
    public boolean canUse(PlayerEntity player) {
        return machineInv.canPlayerUse(player);
    }

    // ---- Custom slot types ----

    private static class OutputSlot extends Slot {
        OutputSlot(Inventory inv, int index, int x, int y) { super(inv, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) { return false; }
    }

    private static class BatterySlot extends Slot {
        BatterySlot(Inventory inv, int index, int x, int y) { super(inv, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) { return stack.getItem() instanceof ImagEnergyItem; }
    }
}
