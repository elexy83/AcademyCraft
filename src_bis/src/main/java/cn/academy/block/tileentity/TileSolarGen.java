package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Solar Generator tile entity.
 * Generates energy proportional to light level / day cycle.
 * Base output: ~20 TP/t at full sun, 0 at night or underground.
 */
public class TileSolarGen extends TileGeneratorBase {
    private static final double BANDWIDTH = 20.0;

    public TileSolarGen(BlockPos pos, BlockState state) {
        super(ACBlockEntities.SOLAR_GEN, BANDWIDTH, pos, state);
    }

    @Override
    protected double generatePerTick(World world, BlockPos pos) {
        if (!world.isSkyVisible(pos.up())) return 0;
        float celestialAngle = world.getSkyAngle(1.0f);
        float dayFactor = Math.max(0, (float) Math.cos(celestialAngle * Math.PI * 2));
        return BANDWIDTH * dayFactor;
    }
}
