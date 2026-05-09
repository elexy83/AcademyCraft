package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Phase Generator tile entity.
 * Generates 200 TP/t when supplied with Imaginary Phase fluid.
 * TODO: fluid handling via Fabric Fluid API.
 */
public class TilePhaseGen extends TileGeneratorBase {
    private static final double BANDWIDTH = 200.0;

    public TilePhaseGen(BlockPos pos, BlockState state) {
        super(ACBlockEntities.PHASE_GEN, BANDWIDTH, pos, state);
    }

    @Override
    protected double generatePerTick(World world, BlockPos pos) {
        return 0; // TODO: check fluid inventory
    }
}
