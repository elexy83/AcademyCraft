package cn.academy.block.tileentity;

import cn.academy.block.ACTileEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/**
 * @author WeAthFolD
 */
public class TileWindGenPillar extends BlockEntity {

    public TileWindGenPillar(BlockPos pos, BlockState state) {
        super(ACTileEntities.WINDGEN_PILLAR, pos, state);
    }

}
