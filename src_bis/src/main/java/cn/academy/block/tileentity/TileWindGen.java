package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Wind Generator tile entity.
 * Output depends on height (y >= 64 optimal) and sky exposure.
 * TODO: implement weather modifier (thunder = +50% output).
 */
public class TileWindGen extends TileGeneratorBase {
    private static final double MAX_BANDWIDTH = 40.0;

    public TileWindGen(BlockPos pos, BlockState state) {
        super(ACBlockEntities.WINDGEN_MAIN, MAX_BANDWIDTH, pos, state);
    }

    @Override
    protected double generatePerTick(World world, BlockPos pos) {
        int y = pos.getY();
        float heightFactor = Math.min(1.0f, Math.max(0, (y - 50) / 100.0f));
        return MAX_BANDWIDTH * heightFactor;
    }
}
