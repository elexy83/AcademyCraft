package cn.academy.block.container;

import cn.academy.ACItems;
import cn.academy.block.AbilityInterf;
import cn.academy.block.TileAbilityInterferer;
import cn.academy.support.EnergyItemHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;


/**
 * Created by Paindar on 2017/3/31.
 */
public class ContainAbilityInterferer extends TechUIContainer<TileAbilityInterferer>
{
    class SlotAIItem extends Slot
    {
        private int slot;

        public SlotAIItem(Inventory inv, int _slot, int x, int y) {
            super(inv, _slot, x, y);
            slot = _slot;
        }

        @Override
        public boolean canInsert(ItemStack stack)
        {
            return slot == 0 && stack.getItem() == ACItems.energy_unit;
        }

    }

    public ContainAbilityInterferer(TileAbilityInterferer _tile, PlayerEntity _player) {
        super(_player, _tile);

        initInventory();
    }

    private void initInventory() {
        this.addSlot(new SlotAIItem(tile, 0, 139, 25));
        PlayerInventory inv = player.getInventory();

        for(int i = 0; i < 9; ++i) {
            addSlot(new Slot(inv, i, 6 + i*18, 163));
        }

        SlotGroup gInv = gRange(0, 7), gMachine = gSlots(0);

        addTransferRule(gMachine, gInv);
        addTransferRule(gInv, EnergyItemHelper::isSupported, gSlots(AbilityInterf.SLOT_BATTERY));
    }

}
