package cn.academy.block.screen;

import cn.academy.ACScreenHandlers;
import cn.academy.block.tileentity.TileDeveloper;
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

public class DeveloperScreenHandler extends ScreenHandler {

    private final Inventory machineInv;
    private final PropertyDelegate delegate;
    @Nullable
    private final TileDeveloper tile;

    public DeveloperScreenHandler(int syncId, PlayerInventory playerInv, @Nullable TileDeveloper tile) {
        this(syncId, playerInv, tile,
                tile != null ? tile : new SimpleInventory(0),
                tile != null ? tile.delegate : new ArrayPropertyDelegate(2));
    }

    private DeveloperScreenHandler(int syncId, PlayerInventory playerInv,
            @Nullable TileDeveloper tile, Inventory machineInv, PropertyDelegate delegate) {
        super(ACScreenHandlers.DEVELOPER, syncId);
        this.tile = tile;
        this.machineInv = machineInv;
        this.delegate = delegate;

        // Restore Player inventory to original positions to verify sharpness
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 103 + row * 18));

        for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInv, col, 8 + col * 18, 161));

        addProperties(delegate);
    }

    public int getEnergyStored() { return delegate.get(0); }
    public int getMaxEnergy() { return delegate.get(1); }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canUse(PlayerEntity player) { return true; }
}
