package cn.academy.block.tileentity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * You better directly extend this class rather than delegating it. Too much interfaces could be a burden.
 * <br/> P.S.Notch的脑子绝！对！秀！逗！了！
 * @author WeAthFolD
 * <p>
 * 1.21: IInventory → {@link Inventory}; the 1.12 quirks are kept (isEmpty() is always true, clear() does nothing,
 * setStack never caps the count).
 */
public class TileInventory extends BlockEntity implements Inventory {

    protected final ItemStack[] inventory;

    private final String invName;

    public TileInventory(BlockEntityType<?> type, BlockPos pos, BlockState state, String _invName, int size) {
        super(type, pos, state);
        inventory = new ItemStack[size];
        for(int i=0;i<size;i++)
        {
            inventory[i]=ItemStack.EMPTY;
        }
        invName = _invName;
    }

    public ItemStack[] getInventory() {
        return inventory;
    }

    @Override
    public int size() {
        return inventory.length;
    }

    @Override
    public ItemStack getStack(int slot) {
        return inventory[slot];
    }

    @Override
    public ItemStack removeStack(int slot, int count) {
        if (inventory[slot] != ItemStack.EMPTY) {
            ItemStack itemstack;
            if (inventory[slot].getCount() <= count) {
                itemstack = inventory[slot];
                inventory[slot] = ItemStack.EMPTY;
            } else {
                itemstack = inventory[slot].split(count);
                if (inventory[slot].getCount() == 0) {
                    inventory[slot] = ItemStack.EMPTY;//setCount(0) will make it empty, maybe this code can be removed.
                }
            }
            this.markDirty();
            return itemstack;
        } else {
            return ItemStack.EMPTY;
        }
    }

    @Override
    public ItemStack removeStack(int slot) {
        if (inventory[slot] != ItemStack.EMPTY) {
            ItemStack itemstack = inventory[slot];
            inventory[slot] = ItemStack.EMPTY;
            return itemstack;
        } else {
            return ItemStack.EMPTY;
        }
    }

    @Override
    public void setStack(int slot, ItemStack stack) {
        inventory[slot] = stack;
        if (stack.isEmpty() && stack.getCount() > this.getMaxCountPerStack()) {
            stack.setCount(this.getMaxCountPerStack());
        }
        this.markDirty();
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        NbtCompound tag = nbt.getCompound("inventory");
        for(int i = 0; i < inventory.length; ++i) {
            String name = "" + i;
            if(tag.contains(name)) {
                inventory[i] = ItemStack.fromNbtOrEmpty(registries, tag.getCompound(name));
            }
        }
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        NbtCompound tag = new NbtCompound();
        for(int i = 0; i < inventory.length; ++i) {
            if(inventory[i] != null) {
                // (1.12 wrote empty stacks as air entries; 1.21 can't encode an empty stack: an empty compound)
                tag.put("" + i, inventory[i].encodeAllowEmpty(registries));
            }
        }

        nbt.put("inventory", tag);
    }

    @Override
    public int getMaxCountPerStack() {
        return 64;
    }

    @Override
    public boolean canPlayerUse(PlayerEntity player) {
        return true;
    }

    @Override
    public void onOpen(PlayerEntity player) {}

    @Override
    public void onClose(PlayerEntity player) {}

    @Override
    public boolean isValid(int slot, ItemStack stack) {
        return true;
    }

    /** IInventory#getField (1.12 container field sync). */
    public int getField(int id) {
        return 0;
    }

    public void setField(int id, int value) {
    }

    public int getFieldCount() {
        return 0;
    }

    @Override
    public void clear() {
    }

    @Override
    public boolean isEmpty() {
        return true;
    }

    public String getName() {
        return invName;
    }

    public boolean hasCustomName() {
        return false;
    }
}
