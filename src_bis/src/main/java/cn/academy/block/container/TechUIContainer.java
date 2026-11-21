package cn.academy.block.container;

import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.template.container.CleanContainer;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;

/**
 * 1.21: the screen handler type and sync id come from the GUI being opened (see GuiHandlerBase).
 */
public class TechUIContainer<T extends BlockEntity> extends CleanContainer {

    public final PlayerEntity player;
    public final T tile;

    public TechUIContainer(PlayerEntity _player, T _tile) {
        super(GuiHandlerBase.openingType(), GuiHandlerBase.openingSyncId());
        player = _player;
        tile = _tile;
    }

    protected void mapPlayerInventory() {
        int STEP = 18;
        PlayerInventory inv = player.getInventory();

        for(int i = 0; i < 9; ++i) {
            addSlot(new Slot(inv, i, 6 + i * STEP, 163));
        }

        for(int i = 1; i < 4; ++i) {
            for(int j = 0; j < 9; ++j) {
                int slot = (4 - i) * 9 + j;
                addSlot(new Slot(inv, slot, 6 + j * STEP, 159 - i * STEP));
            }
        }
    }

    @Override
    public final boolean canUse(PlayerEntity player) {
        // Entity#getDistanceSq(BlockPos) of 1.12: from the block's corner
        return tile.getPos().getSquaredDistance(player.getX(), player.getY(), player.getZ()) < 64 && !tile.isRemoved();
    }
}
