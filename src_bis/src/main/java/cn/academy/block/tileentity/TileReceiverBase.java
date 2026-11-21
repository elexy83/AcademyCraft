package cn.academy.block.tileentity;

import cn.academy.energy.api.block.IWirelessReceiver;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.ITickable;
import cn.lambdalib2.util.Side;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * BaseClass that should be used on all energy receivers.
 * This class will automatically sync its energy field to client side.
 * @author WeAthFolD
 */
public class TileReceiverBase extends TileInventory implements IWirelessReceiver, ITickable {

    private static final int UPDATE_WAIT = 20;
    int updateTicker = 0;

    final double maxEnergy;
    final double bandwidth;

    public double energy;

    public TileReceiverBase(BlockEntityType<?> type, BlockPos pos, BlockState state,
                            String name, int invSize, double max, double bwidth) {
        super(type, pos, state, name, invSize);
        maxEnergy = max;
        bandwidth = bwidth;
    }

    public void update() {
        if(!getWorld().isClient) {
            if(++updateTicker == UPDATE_WAIT) {
                updateTicker = 0;
                NetworkMessage.sendToAllAround(TargetPoints.convert(this, 15), this, ".tile.sync",
                        createNbt(getWorld().getRegistryManager()));
            }
        }
    }

    /** getUpdateTag of 1.12: the whole data goes with the chunk. */
    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }

    @Override
    public double getRequiredEnergy() {
        return maxEnergy - energy;
    }

    @Override
    public double injectEnergy(double amt) {
        double req = maxEnergy - energy;
        double give = Math.min(amt, req);
        energy += give;
        return amt - give;
    }

    public double getEnergy() {
        return energy;
    }

    public double getMaxEnergy() {
        return maxEnergy;
    }

    @Override
    public double getBandwidth() {
        return bandwidth;
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        energy = tag.getDouble("energy");
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putDouble("energy", energy);
    }

    @Listener(channel=".tile.sync", side=Side.CLIENT)
    private void hSync(NbtCompound nbt) {
        read(nbt, getWorld().getRegistryManager());
        BlockState ibs = getWorld().getBlockState(pos);
        // markBlockRangeForRenderUpdate + notifyBlockUpdate (scheduleBlockUpdate did nothing on the client)
        getWorld().updateListeners(pos, ibs, ibs, 3);
        onSync();
    }

    /**
     * Client, after a sync. 1.12 re-rendered the block here, evaluating its actual state (getActualState); 1.21 blocks
     * whose state depends on the tile entity set it in this hook.
     */
    protected void onSync() {
    }

    @Override
    public double pullEnergy(double amt) {
        double a = Math.min(amt, energy);
        energy -= a;
        return a;
    }
}
