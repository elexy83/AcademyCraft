package cn.academy.block.screen;

import cn.academy.ACScreenHandlers;
import cn.academy.block.tileentity.TileImagFusor;
import cn.academy.crafting.ImagFusorRecipes;
import cn.academy.energy.api.block.ImagEnergyItem;
import cn.academy.item.ItemMatterUnit;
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
 * Screen handler for the Imaginary Fusor.
 * Machine slots: 0=INPUT, 1=OUTPUT, 2=IMAG_INPUT, 3=ENERGY_INPUT, 4=IMAG_OUTPUT.
 * Player slots: 5–40.
 */
public class ImagFusorScreenHandler extends ScreenHandler {

    private static final int MACHINE_SLOTS = 5;

    private final Inventory machineInv;
    private final PropertyDelegate delegate;

    // Client-side constructor
    public ImagFusorScreenHandler(int syncId, PlayerInventory playerInv, net.minecraft.util.math.BlockPos pos) {
        this(syncId, playerInv, (TileImagFusor) playerInv.player.getWorld().getBlockEntity(pos));
    }

    // Server-side constructor (called from TileImagFusor.createMenu)
    public ImagFusorScreenHandler(int syncId, PlayerInventory playerInv, @Nullable TileImagFusor tile) {
        this(syncId, playerInv,
                tile != null ? tile : new SimpleInventory(MACHINE_SLOTS),
                tile != null ? tile.delegate : new ArrayPropertyDelegate(3));
    }

    private ImagFusorScreenHandler(int syncId, PlayerInventory playerInv,
            Inventory machineInv, PropertyDelegate delegate) {
        super(ACScreenHandlers.IMAG_FUSOR, syncId);
        this.machineInv = machineInv;
        this.delegate   = delegate;

        checkSize(machineInv, MACHINE_SLOTS);
        checkDataCount(delegate, 3);

        // Machine slots
        addSlot(new RecipeInputSlot(machineInv, TileImagFusor.SLOT_INPUT,        13,  49));
        addSlot(new OutputSlot(     machineInv, TileImagFusor.SLOT_OUTPUT,       143,  49));
        addSlot(new ImagInputSlot(  machineInv, TileImagFusor.SLOT_IMAG_INPUT,    13,  10));
        addSlot(new BatterySlot(    machineInv, TileImagFusor.SLOT_ENERGY_INPUT,  42,  80));
        addSlot(new OutputSlot(     machineInv, TileImagFusor.SLOT_IMAG_OUTPUT,  143,  10));

        // Player inventory (rows 0-2)
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));

        // Hotbar
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInv, col, 8 + col * 18, 142));

        addProperties(delegate);
    }

    // ---- Synced getters ----

    public double getWorkProgress() { return delegate.get(0) / 10000.0; }
    public int    getLiquidAmount() { return delegate.get(1); }
    public int    getEnergyStored() { return delegate.get(2); }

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
            // Player → machine: route by item type
            boolean moved = false;
            if (stack.getItem() instanceof ImagEnergyItem) {
                moved = insertItem(stack, TileImagFusor.SLOT_ENERGY_INPUT, TileImagFusor.SLOT_ENERGY_INPUT + 1, false);
            } else if (stack.getItem() instanceof ItemMatterUnit mu && mu.hasPhaseLiquid(stack)) {
                moved = insertItem(stack, TileImagFusor.SLOT_IMAG_INPUT, TileImagFusor.SLOT_IMAG_INPUT + 1, false);
            } else {
                moved = insertItem(stack, TileImagFusor.SLOT_INPUT, TileImagFusor.SLOT_INPUT + 1, false);
            }
            if (!moved) return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
        else slot.markDirty();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTakeItem(player, stack);
        return original;
    }

    @Override
    public boolean canUse(PlayerEntity player) { return machineInv.canPlayerUse(player); }

    // ---- Custom slot types ----

    private static class RecipeInputSlot extends Slot {
        RecipeInputSlot(Inventory inv, int index, int x, int y) { super(inv, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) {
            return ImagFusorRecipes.INSTANCE.getRecipe(stack) != null;
        }
    }

    private static class ImagInputSlot extends Slot {
        ImagInputSlot(Inventory inv, int index, int x, int y) { super(inv, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) {
            return stack.getItem() instanceof ItemMatterUnit mu && mu.hasPhaseLiquid(stack);
        }
    }

    private static class BatterySlot extends Slot {
        BatterySlot(Inventory inv, int index, int x, int y) { super(inv, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) { return stack.getItem() instanceof ImagEnergyItem; }
    }

    private static class OutputSlot extends Slot {
        OutputSlot(Inventory inv, int index, int x, int y) { super(inv, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) { return false; }
    }
}
