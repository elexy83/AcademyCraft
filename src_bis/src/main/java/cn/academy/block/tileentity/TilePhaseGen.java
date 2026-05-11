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
    private static final double BANDWIDTH = 40.0;
    private static final double BUFFER = 5000.0;

    public TilePhaseGen(BlockPos pos, BlockState state) {
        super(ACBlockEntities.PHASE_GEN, BUFFER, BANDWIDTH, pos, state);
    }

    @Override
    public double getGeneration(double required) {
        return 0; // Handled by consumable items logic in future
    }
}

