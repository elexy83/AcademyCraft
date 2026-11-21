package cn.academy.block.tileentity;

import cn.academy.block.ACTileEntities;
import cn.academy.block.block.BlockNode;
import cn.academy.block.block.BlockNode.NodeType;
import cn.academy.energy.api.IFItemManager;
import cn.academy.energy.api.WirelessHelper;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.impl.WirelessNet;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.ITickable;
import cn.lambdalib2.util.Side;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * @author WeathFolD
 *
 */
public class TileNode extends TileInventory implements IWirelessNode, ITickable  {

    static IFItemManager itemManager = IFItemManager.instance;
    static final String MSG_SYNC = "sync";
    protected double energy;

    private int updateTicker;
    private String password = "";

    /**
     * Client-only flag. Only *roughly* indicates whether the block is linked.
     * Used for just rendering.
     */
    public boolean enabled = false;

    public boolean chargingIn = false;

    public boolean chargingOut = false;
    private String placerName = "";

    public TileNode(BlockPos pos, BlockState state) {
        super(ACTileEntities.NODE, pos, state, "wireless_node", 2);
    }

    public void setPlacer(PlayerEntity player) {
        placerName = player.getName().getString();
    }

    public String getPlacerName() {
        return placerName;
    }

    @Override
    public void update() {
        if(!getWorld().isClient) {
            ++updateTicker;
            if(updateTicker == 10) {
                updateTicker = 0;
                WirelessNet net = WirelessHelper.getWirelessNet(this);
                enabled = net != null;
                NetworkMessage.sendToAllAround(TargetPoints.convert(this, 20),
                        this, MSG_SYNC,
                        enabled, chargingIn, chargingOut, energy, name, password, placerName);
                rebuildBlockState();
            }

            updateChargeIn();
            updateChargeOut();
        }
    }

    public void setPassword(String _pass) {
        password = _pass;
    }

    private void updateChargeIn() {
        ItemStack stack = this.getStack(0);
        if(stack != null && itemManager.isSupported(stack)) {
            //Charge into the node.
            double req = Math.min(getBandwidth(), getMaxEnergy() - energy);
            double pull = itemManager.pull(stack, req, false);

            chargingIn = pull != 0;
            this.setEnergy(energy + pull);
        } else {
            chargingIn = false;
        }
    }

    private void updateChargeOut() {
        ItemStack stack = this.getStack(1);
        if(stack != null && itemManager.isSupported(stack)) {
            double cur = getEnergy();
            if(cur > 0) {
                cur = Math.min(getBandwidth(), cur);
                double left = itemManager.charge(stack, cur);

                chargingOut = left != cur;
                this.setEnergy(getEnergy() - (cur - left));
            }
        } else {
            chargingOut = false;
        }
    }

    /** Server side, flags 0: the state isn't sent to the clients (they compute it, see hSync). */
    private void rebuildBlockState() {
        BlockState curState = getWorld().getBlockState(pos);
        Block block = curState.getBlock();
        // sometime block and tileentity are mismatch
        if (block instanceof BlockNode) {
            boolean lastConnected = curState.get(BlockNode.CONNECTED);
            int lastPct = curState.get(BlockNode.ENERGY);
            int pct = (int) Math.min(4, Math.round((4 * getEnergy() / getMaxEnergy())));
            if (pct != lastPct || lastConnected != enabled) {
                getWorld().setBlockState(pos,
                        curState
                                .with(BlockNode.CONNECTED, enabled)
                                .with(BlockNode.ENERGY, pct),
                        0);
            }
        }
    }

    @Override
    public double getMaxEnergy() {
        return getNodeType().maxEnergy;
    }

    @Override
    public double getEnergy() {
        return energy;
    }

    @Override
    public void setEnergy(double value) {
        energy = value;
        rebuildBlockState();
    }

    @Override
    public double getBandwidth() {
        return getNodeType().bandwidth;
    }

    @Override
    public double getRange() {
        return getNodeType().range;
    }

    /** getBlockMetadata of 1.12 was the node type (BlockNode#getMetaFromState). */
    public NodeType getNodeType() {
        return ((BlockNode) getCachedState().getBlock()).type;
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        energy = tag.getDouble("energy");
        name = tag.getString("nodeName");
        password = tag.getString("password");
        placerName = tag.getString("placer");
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putDouble("energy", energy);
        tag.putString("nodeName", name);
        tag.putString("password", password);
        tag.putString("placer", placerName);
    }

    String name = "Unnamed";

    @Override
    public String getNodeName() {
        return name;
    }

    @Override
    public String getPassword() {
        return password;
    }

    public void setNodeName(String name) {
        this.name = name;
    }

    @Listener(channel=MSG_SYNC, side=Side.CLIENT)
    void hSync(boolean enabled, boolean chargingIn, boolean chargingOut,
               double energy, String name, String pass, String placerName) {
        this.enabled = enabled;
        this.chargingIn = chargingIn;
        this.chargingOut = chargingOut;
        this.energy = energy;
        this.name = name;
        this.password = pass;
        this.placerName = placerName;

        // getActualState of 1.12: the client renders the state computed from these values
        BlockState state = getWorld().getBlockState(pos);
        if (state.getBlock() instanceof BlockNode) {
            BlockState actual = BlockNode.getActualState(state, this);
            if (actual != state) {
                getWorld().setBlockState(pos, actual, Block.NOTIFY_LISTENERS);
            }
        }
    }

    @Override
    public int getCapacity() {
        return getNodeType().capacity;
    }
}
