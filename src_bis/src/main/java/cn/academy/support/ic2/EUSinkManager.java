package cn.academy.support.ic2;

import cn.academy.support.EnergyBlockHelper.IEnergyBlockManager;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.Direction;
import team.reborn.energy.api.EnergyStorage;

/**
 * Port of EUSinkManager: the blocks that accept Team Reborn energy (IC2's IEnergySink), from the top side
 * (EnumFacing.UP of the original). IC2's voltage limit (233333 ignoring the bandwidth, 1024 otherwise) has no
 * equivalent in Team Reborn's API.
 */
public class EUSinkManager implements IEnergyBlockManager {

    @Override
    public boolean isSupported(BlockEntity tile) {
        return asSink(tile) != null;
    }

    EnergyStorage asSink(BlockEntity tile) {
        if (tile.getWorld() == null) {
            return null;
        }
        EnergyStorage storage = EnergyStorage.SIDED.find(tile.getWorld(), tile.getPos(), tile.getCachedState(), tile,
            Direction.UP);
        return storage != null && storage.supportsInsertion() ? storage : null;
    }

    @Override
    public double getEnergy(BlockEntity tile) {
        // NOT SUPPORTED
        return 0;
    }

    @Override
    public void setEnergy(BlockEntity tile, double energy) {
        // NOT SUPPORTED
        return;
    }

    @Override
    public double charge(BlockEntity tile, double amt, boolean ignoreBandwidth) {
        EnergyStorage sink = asSink(tile);
        if(sink != null) {
            double eu = amt / IC2Support.CONV_RATE;
            long inserted;
            try (Transaction transaction = Transaction.openOuter()) {
                inserted = sink.insert((long) eu, transaction);
                transaction.commit();
            }
            return IC2Support.CONV_RATE * (eu - inserted);
        }
        return amt;
    }

    @Override
    public double pull(BlockEntity tile, double amt, boolean ignoreBandwidth) {
        // NOT SUPPORTED
        return 0;
    }

}
