package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Wind Generator tile entity.
 * Literally ported from 1.12.2.
 */
public class TileWindGen extends TileGeneratorBase {
    private static final double MAX_BANDWIDTH = 40.0;
    private static final double BUFFER = 2000.0;

    public TileWindGen(BlockPos pos, BlockState state) {
        super(ACBlockEntities.WINDGEN_MAIN, BUFFER, MAX_BANDWIDTH, pos, state);
    }

    @Override
    public double getGeneration(double required) {
        if (world == null) return 0;
        int y = pos.getY();
        float heightFactor = Math.min(1.0f, Math.max(0, (y - 50) / 100.0f));
        return Math.min(required, MAX_BANDWIDTH * heightFactor);
    }
}
