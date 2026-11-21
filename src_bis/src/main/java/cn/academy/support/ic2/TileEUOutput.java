package cn.academy.support.ic2;

import cn.academy.block.tileentity.TileReceiverBase;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;

import static cn.academy.support.ic2.IC2Support.eu2if;
import static cn.academy.support.ic2.IC2Support.if2eu;

/**
 * Port of TileEUOutput: a wireless receiver giving its energy as Team Reborn energy (IC2's IEnergySource in the
 * original). IC2's energy net took the offered energy (all of it) every tick: Team Reborn has no energy net, so the
 * energy is given to the storages around every tick, and can be drawn from every side (emitsEnergyTo). IC2's source
 * tier (2) has no equivalent in Team Reborn's API.
 *
 * @author KSkun
 */
public class TileEUOutput extends TileReceiverBase {

    /** IEnergySource of the original, for every side. */
    final EnergyStorage energyStorage = new Storage();

    public TileEUOutput(BlockPos pos, BlockState state) {
        super(IC2Support.TILE_EU_OUTPUT, pos, state, "ac_eu_output", 0, 2000, 100);
    }

    @Override
    public void update() {
        super.update();
        World world = getWorld();
        if (!world.isClient && energy > 0) {
            for (Direction dir : Direction.values()) {
                EnergyStorage target = EnergyStorage.SIDED.find(world, pos.offset(dir), dir.getOpposite());
                if (target != null) {
                    EnergyStorageUtil.move(energyStorage, target, Long.MAX_VALUE, null);
                }
            }
        }
    }

    /** getOfferedEnergy of IEnergySource */
    public double getOfferedEnergy() {
        return if2eu(energy);
    }

    private class Storage extends SnapshotParticipant<Double> implements EnergyStorage {

        @Override
        public boolean supportsInsertion() {
            return false;
        }

        @Override
        public long insert(long maxAmount, TransactionContext transaction) {
            return 0;
        }

        /** drawEnergy */
        @Override
        public long extract(long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notNegative(maxAmount);
            long drawn = Math.min(maxAmount, (long) getOfferedEnergy());
            if (drawn > 0) {
                updateSnapshots(transaction);
                energy -= eu2if(drawn);
                if (energy < 0d) energy = 0d;
            }
            return drawn;
        }

        @Override
        public long getAmount() {
            return (long) if2eu(energy);
        }

        @Override
        public long getCapacity() {
            return (long) if2eu(getMaxEnergy());
        }

        @Override
        protected Double createSnapshot() {
            return energy;
        }

        @Override
        protected void readSnapshot(Double snapshot) {
            energy = snapshot;
        }

        @Override
        protected void onFinalCommit() {
            markDirty();
        }
    }

}
