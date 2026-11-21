package cn.academy.block.container;

import cn.academy.ACItems;
import cn.academy.block.tileentity.TileWindGenMain;
import net.minecraft.entity.player.PlayerEntity;

/**
 * @author WeAthFolD
 */
public class ContainerWindGenMain extends TechUIContainer<TileWindGenMain> {
    
    public ContainerWindGenMain(PlayerEntity _player, TileWindGenMain _tile) {
        super(_player, _tile);

        this.addSlot(new SlotFan(tile, 0, 78, 9));

        mapPlayerInventory();

        SlotGroup gInv = gRange(1, 1+36), gFan = gSlots(0);

        addTransferRule(gFan, gInv);
        addTransferRule(gInv, stack -> stack.getItem() == ACItems.windgen_fan, gFan);
    }

}