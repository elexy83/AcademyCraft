package cn.academy.support.ic2;

import cn.academy.support.EnergyBlockHelper.IEnergyBlockManager;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.Direction;
import team.reborn.energy.api.EnergyStorage;

/**
 * Port of EUSourceManager: the blocks that give Team Reborn energy (IC2's IEnergySource), from the top side.
 */
public class EUSourceManager implements IEnergyBlockManager {

    @Override
    public boolean isSupported(BlockEntity tile) {
        return asSource(tile) != null;
    }

    EnergyStorage asSource(BlockEntity tile) {
        if (tile.getWorld() == null) {
            return null;
        }
        EnergyStorage storage = EnergyStorage.SIDED.find(tile.getWorld(), tile.getPos(), tile.getCachedState(), tile,
            Direction.UP);
        return storage != null && storage.supportsExtraction() ? storage : null;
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
        // NOT SUPPORTED
        return amt;
    }

    @Override
    public double pull(BlockEntity tile, double amt, boolean ignoreBandwidth) {
        EnergyStorage src = asSource(tile);
        if(src != null) {
            long drawn;
            try (Transaction transaction = Transaction.openOuter()) {
                drawn = src.extract((long) (amt / IC2Support.CONV_RATE), transaction);
                transaction.commit();
            }
            return drawn * IC2Support.CONV_RATE;
        }
        return 0;
    }

}
