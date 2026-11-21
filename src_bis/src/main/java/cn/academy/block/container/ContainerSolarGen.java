package cn.academy.block.container;

import cn.academy.energy.api.IFItemManager;
import cn.academy.block.tileentity.TileSolarGen;
import net.minecraft.entity.player.PlayerEntity;

public class ContainerSolarGen extends TechUIContainer<TileSolarGen> {

    public ContainerSolarGen(PlayerEntity player, TileSolarGen tile) {
        super(player, tile);

        this.addSlot(new SlotIFItem(tile, TileSolarGen.SLOT_BATTERY, 42, 81));

        mapPlayerInventory();

        SlotGroup gInv = gRange(1, 1+36);
        SlotGroup gBattergy = gSlots(0);

        addTransferRule(gInv, IFItemManager.instance::isSupported, gBattergy);
        addTransferRule(gBattergy, gInv);
    }

}
