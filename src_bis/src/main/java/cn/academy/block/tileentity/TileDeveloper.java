package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.AcademyCraft;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.energy.api.block.ImagEnergyItem;
import cn.academy.block.screen.DeveloperScreenHandler;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import cn.academy.energy.api.block.IWirelessReceiver;

public class TileDeveloper extends BlockEntity implements IDeveloper, Inventory, IWirelessReceiver, ExtendedScreenHandlerFactory<BlockPos> {

    public final DeveloperType developerType;
    private int stimulusLevel = 0;
    public double energy = 0;
    private String nodePassword = "";

    private final DefaultedList<ItemStack> items = DefaultedList.ofSize(2, ItemStack.EMPTY);

    public final PropertyDelegate delegate = new PropertyDelegate() {
        @Override public int get(int index) {
            if (index == 0) return (int) energy;
            if (index == 1) return (int) getMaxEnergy();
            return 0;
        }
        @Override public void set(int index, int value) {
            if (index == 0) energy = value;
        }
        @Override public int size() { return 2; }
    };

    public TileDeveloper(DeveloperType type, BlockPos pos, BlockState state) {
        super(ACBlockEntities.DEVELOPER, pos, state);
        this.developerType = type;
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        if (world.isClient) return;

        // Try charge items in inventory
        for (ItemStack stack : items) {
            if (cn.academy.energy.api.IFItemManager.instance.isSupported(stack)) {
                double consumed = cn.academy.energy.api.IFItemManager.instance.push(stack, energy, false);
                energy -= consumed;
                markDirty();
            }
        }
    }

    public boolean use(PlayerEntity player) {
        if (world.isClient) return false;
        if (player instanceof ServerPlayerEntity sp) {
            sp.openHandledScreen(this);
        }
        return true;
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayerEntity player) {
        return getPos();
    }

    @Override
    public Text getDisplayName() {
        return Text.translatable("ac.dev.title");
    }

    @Nullable
    @Override
    public ScreenHandler createMenu(int syncId, PlayerInventory playerInventory, PlayerEntity player) {
        return new DeveloperScreenHandler(syncId, playerInventory, this);
    }

    public int getStimulusLevel() { return stimulusLevel; }
    public void setStimulusLevel(int v) { stimulusLevel = v; }

    @Override public DeveloperType getDeveloperType() { return developerType; }
    @Override public double getEnergy() { return energy; }
    @Override public double getMaxEnergy() { return developerType == DeveloperType.ADVANCED ? 100000 : 50000; }

    @Override
    public boolean tryPullEnergy(double amount) {
        if (energy >= amount) {
            energy -= amount;
            markDirty();
            return true;
        }
        return false;
    }

    // ---- IWirelessReceiver ----
    @Override public double getMaxReceive() { return 100; }
    @Override public double getCurrentEnergy() { return energy; }
    @Override public void receiveEnergy(double amount) {
        energy = Math.min(getMaxEnergy(), energy + amount);
        markDirty();
    }
    @Override public String getNodePassword() { return nodePassword; }
    public void setNodePassword(String p) { this.nodePassword = p; }

    // ---- Inventory ----
    @Override public int size() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getStack(int slot) { return items.get(slot); }
    @Override public ItemStack removeStack(int slot, int amount) { markDirty(); return Inventories.splitStack(items, slot, amount); }
    @Override public ItemStack removeStack(int slot) { markDirty(); return Inventories.removeStack(items, slot); }
    @Override public void setStack(int slot, ItemStack stack) { items.set(slot, stack); markDirty(); }
    @Override public boolean canPlayerUse(PlayerEntity player) { return true; }
    @Override public void clear() { items.clear(); markDirty(); }

    // ---- NBT ----
    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putInt("stimulusLevel", stimulusLevel);
        tag.putDouble("energy", energy);
        Inventories.writeNbt(tag, items, registries);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        stimulusLevel = tag.getInt("stimulusLevel");
        energy = tag.getDouble("energy");
        Inventories.readNbt(tag, items, registries);
    }

    @Nullable @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }
    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) { return createNbt(registries); }
}
