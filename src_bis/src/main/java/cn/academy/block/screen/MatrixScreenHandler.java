package cn.academy.block.screen;

import cn.academy.ACScreenHandlers;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

/**
 * Screen handler for the Wireless Energy Matrix.
 * The Matrix has no physical items, only settings (SSID, password) which are managed by custom packets.
 */
public class MatrixScreenHandler extends ScreenHandler {

    public MatrixScreenHandler(int syncId, PlayerInventory playerInv) {
        super(ACScreenHandlers.MATRIX, syncId);
        
        // Player inventory (rows 0-2)
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));

        // Hotbar
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        return ItemStack.EMPTY; // No machine slots to move into
    }

    @Override
    public boolean canUse(PlayerEntity player) { return true; }
}
