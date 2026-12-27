package cn.academy.cyborg.unit;

import cn.academy.block.container.SlotIFItem;
import cn.academy.block.container.TechUIContainer;
import cn.academy.cyborg.CyborgPart;
import cn.academy.support.EnergyItemHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

/** The container of the Cyborg Therapy Unit's screen: the tray where the part goes, a battery. */
public class ContainerTherapyUnit extends TechUIContainer<TileTherapyUnit> {

    /** Where the two slots are on the screen. */
    public static final int SLOT_X = 13, TRAY_Y = 20, BATTERY_Y = 65;

    public ContainerTherapyUnit(PlayerEntity player, TileTherapyUnit tile) {
        super(player, tile);
        addSlot(new Slot(tile, TileTherapyUnit.TRAY, SLOT_X, TRAY_Y) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return CyborgPart.of(stack) != null;
            }

            @Override
            public int getMaxItemCount() {
                return 1;
            }
        });
        addSlot(new SlotIFItem(tile, TileTherapyUnit.BATTERY, SLOT_X, BATTERY_Y));
        mapPlayerInventory();

        SlotGroup inventory = gRange(2, 2 + 36);
        addTransferRule(gSlots(0, 1), inventory);
        addTransferRule(inventory, EnergyItemHelper::isSupported, gSlots(1));
        addTransferRule(inventory, s -> CyborgPart.of(s) != null, gSlots(0));
    }

}
