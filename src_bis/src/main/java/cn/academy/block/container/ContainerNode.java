package cn.academy.block.container;

import cn.academy.block.tileentity.TileNode;
import cn.academy.energy.api.IFItemManager;
import net.minecraft.entity.player.PlayerEntity;

/**
 * @author WeathFolD
 */
public class ContainerNode extends TechUIContainer<TileNode> {

    public ContainerNode(TileNode _node, PlayerEntity player) {
        super(player, _node);
        initInventory();
    }

    @Override
    public void sendContentUpdates() {
        super.sendContentUpdates();
    }

    private void initInventory() {
        this.addSlot(new SlotIFItem(tile, 0, 42, 10));
        this.addSlot(new SlotIFItem(tile, 1, 42, 80));

        mapPlayerInventory();

        SlotGroup gBatteries = gSlots(0, 1);
        SlotGroup gInv = gRange(2, 2+36);
        addTransferRule(gBatteries, gInv);
        addTransferRule(gInv, IFItemManager.instance::isSupported, gBatteries);
    }

}
