package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.block.block.BlockNode;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.api.WirelessHelper;
import cn.academy.energy.impl.WirelessNet;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Tile entity for the Wireless Energy Node block.
 *
 * Port notes:
 * - TileInventory (LambdaLib2 custom) → plain BlockEntity + DefaultedList<ItemStack>.
 * - NetworkMessage @Listener → explicit packet (BlockEntityUpdateS2CPacket).
 * - ITickable.update() → tick() called by BlockNode.getTicker().
 * - getBlockMetadata() for NodeType → stored as a field set at construction from block instance.
 * - shouldRefresh() → not needed; Fabric handles this automatically.
 *
 * TODO: implement NamedScreenHandlerFactory for GUI (ContainerNode → ScreenHandler).
 */
public class TileNode extends BlockEntity implements IWirelessNode {

    public final BlockNode.NodeType nodeType;

    protected double energy = 0;
    private String nodeName = "Unnamed";
    private String password = "";
    private String placerName = "";

    /** Client-side flag: roughly whether this node is linked to a network. */
    public boolean enabled = false;
    public boolean chargingIn = false;
    public boolean chargingOut = false;

    private int updateTicker = 0;

    private final DefaultedList<ItemStack> inventory = DefaultedList.ofSize(2, ItemStack.EMPTY);

    public TileNode(BlockNode.NodeType type, BlockPos pos, BlockState state) {
        super(ACBlockEntities.NODE, pos, state);
        this.nodeType = type;
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        if (world.isClient) return;
        if (++updateTicker < 10) {
            updateChargeIn();
            updateChargeOut();
            return;
        }
        updateTicker = 0;
        updateChargeIn();
        updateChargeOut();

        WirelessNet net = WirelessHelper.getWirelessNet(this);
        boolean wasEnabled = enabled;
        enabled = net != null;

        // Update blockstate if needed
        boolean connected = state.get(cn.academy.block.block.BlockNode.CONNECTED);
        int energyLevel = (int) Math.min(4, Math.round(4 * energy / getMaxEnergy()));
        int stateLevel = state.get(cn.academy.block.block.BlockNode.ENERGY);
        if (connected != enabled || stateLevel != energyLevel) {
            world.setBlockState(pos,
                    state.with(cn.academy.block.block.BlockNode.CONNECTED, enabled)
                         .with(cn.academy.block.block.BlockNode.ENERGY, energyLevel), 3);
        }

        // Sync to clients
        world.updateListeners(pos, state, state, 3);
    }

    private void updateChargeIn() {
        // TODO: implement item energy charging in (slot 0 → node)
    }

    private void updateChargeOut() {
        // TODO: implement item energy charging out (node → slot 1)
    }

    public void setPlacerName(String name) { this.placerName = name; }
    public String getPlacerName() { return placerName; }

    // ---- IWirelessNode ----
    @Override public double getMaxEnergy()   { return nodeType.maxEnergy; }
    @Override public double getEnergy()      { return energy; }
    @Override public void setEnergy(double v){ this.energy = Math.max(0, Math.min(getMaxEnergy(), v)); }
    @Override public double getBandwidth()   { return nodeType.bandwidth; }
    @Override public int getCapacity()       { return nodeType.capacity; }
    @Override public double getRange()       { return nodeType.range; }
    @Override public String getNodeName()    { return nodeName; }
    @Override public String getPassword()    { return password; }
    public void setNodeName(String n)        { this.nodeName = n; }
    public void setPassword(String p)        { this.password = p; }

    // ---- Inventory helpers ----
    public DefaultedList<ItemStack> getInventory() { return inventory; }

    // ---- NBT ----
    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putDouble("energy", energy);
        tag.putString("nodeName", nodeName);
        tag.putString("password", password);
        tag.putString("placer", placerName);
        Inventories.writeNbt(tag, inventory, registries);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        energy = tag.getDouble("energy");
        nodeName = tag.getString("nodeName");
        password = tag.getString("password");
        placerName = tag.getString("placer");
        Inventories.readNbt(tag, inventory, registries);
    }

    @Nullable
    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }
}
