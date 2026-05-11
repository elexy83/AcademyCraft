package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.energy.api.block.IWirelessGenerator;
import cn.academy.energy.api.block.ImagEnergyItem;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Base class for wireless energy generator tile entities.
 * Literally ported from 1.12.2 logic.
 */
public abstract class TileGeneratorBase extends BlockEntity implements IWirelessGenerator, Inventory {

    public final double bufferSize;
    public final double bandwidth;
    protected double energy;
    private String nodePassword = "";

    protected final DefaultedList<ItemStack> items;

    protected TileGeneratorBase(BlockEntityType<?> type, double _bufferSize, double _bandwidth, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.bufferSize = _bufferSize;
        this.bandwidth = _bandwidth;
        this.items = DefaultedList.ofSize(size(), ItemStack.EMPTY);
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        if (world.isClient) return;

        double required = bufferSize - energy;
        energy += getGeneration(required);
        if (energy > bufferSize) energy = bufferSize;

        // tryChargeStack logic
        ItemStack battery = getStack(0);
        if (cn.academy.energy.api.IFItemManager.instance.isSupported(battery)) {
            double consumed = cn.academy.energy.api.IFItemManager.instance.push(battery, energy, false);
            energy -= consumed;
        }

        // Wireless push is handled by WirelessNet pulling from us in this port
    }

    public abstract double getGeneration(double required);

    @Override public double pullEnergy(double amount) {
        double pull = Math.min(amount, energy);
        energy -= pull;
        markDirty();
        return pull;
    }

    @Override public double getBandwidth()    { return bandwidth; }
    @Override public String getNodePassword() { return nodePassword; }
    public void setNodePassword(String p)     { this.nodePassword = p; }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putString("nodePassword", nodePassword);
        tag.putDouble("energy", energy);
        Inventories.writeNbt(tag, items, registries);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        nodePassword = tag.getString("nodePassword");
        energy = tag.getDouble("energy");
        Inventories.readNbt(tag, items, registries);
    }

    // ---- Inventory ----
    @Override public int size() { return 1; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getStack(int slot) { return items.get(slot); }
    @Override public ItemStack removeStack(int slot, int amount) { markDirty(); return Inventories.splitStack(items, slot, amount); }
    @Override public ItemStack removeStack(int slot) { markDirty(); return Inventories.removeStack(items, slot); }
    @Override public void setStack(int slot, ItemStack stack) { items.set(slot, stack); markDirty(); }
    @Override public boolean canPlayerUse(PlayerEntity player) { return Inventory.canPlayerUse(this, player); }
    @Override public void clear() { items.clear(); markDirty(); }

    @Nullable @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }
}
