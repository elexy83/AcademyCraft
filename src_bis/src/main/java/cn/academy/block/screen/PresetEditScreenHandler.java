package cn.academy.block.screen;

import cn.academy.ACScreenHandlers;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

public class PresetEditScreenHandler extends ScreenHandler {

    private final Inventory inventory = new SimpleInventory(0);

    public PresetEditScreenHandler(int syncId, PlayerInventory playerInv) {
        super(ACScreenHandlers.PRESET_EDIT, syncId);

        // Move slots off-screen to keep HandledScreen rendering mode (sharp) 
        // without showing inventory items
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18 + 1000));

        for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInv, col, 8 + col * 18, 142 + 1000));
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canUse(PlayerEntity player) { return true; }
}
