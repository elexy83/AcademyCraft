package cn.academy.support.ic2;

import cn.academy.block.tileentity.TileGeneratorBase;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import team.reborn.energy.api.EnergyStorage;

import static cn.academy.support.ic2.IC2Support.eu2if;
import static cn.academy.support.ic2.IC2Support.if2eu;

/**
 * Port of TileEUInput: a wireless generator fed with Team Reborn energy (IC2's IEnergySink in the original). Every
 * side accepts energy (acceptsEnergyFrom); what doesn't fit in the buffer is left (injectEnergy). IC2's sink tier
 * (2) has no equivalent in Team Reborn's API.
 *
 * @author KSkun
 */
public class TileEUInput extends TileGeneratorBase {

    /** IEnergySink of the original, for every side. */
    final EnergyStorage energyStorage = new Storage();

    public TileEUInput(BlockPos pos, BlockState state) {
        super(IC2Support.TILE_EU_INPUT, pos, state, "ac_eu_input", 0, 2000, 100);
    }

    @Override
    public double getGeneration(double required) {
        return 0;
    }

    /** getDemandedEnergy of IEnergySink */
    public double getDemandedEnergy() {
        return bufferSize - getEnergy();
    }

    private class Storage extends SnapshotParticipant<Double> implements EnergyStorage {

        @Override
        public boolean supportsExtraction() {
            return false;
        }

        /** injectEnergy: the energy that fits in the buffer. */
        @Override
        public long insert(long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notNegative(maxAmount);
            long accepted = Math.min(maxAmount, (long) if2eu(getDemandedEnergy()));
            if (accepted > 0) {
                updateSnapshots(transaction);
                addEnergy(eu2if(accepted));
            }
            return accepted;
        }

        @Override
        public long extract(long maxAmount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public long getAmount() {
            return (long) if2eu(getEnergy());
        }

        @Override
        public long getCapacity() {
            return (long) if2eu(bufferSize);
        }

        @Override
        protected Double createSnapshot() {
            return getEnergy();
        }

        @Override
        protected void readSnapshot(Double snapshot) {
            setEnergy(snapshot);
        }

        @Override
        protected void onFinalCommit() {
            markDirty();
        }
    }

}
