package cn.academy.support.ic2;

import cn.academy.support.BlockConverterBase;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/**
 *
 * @author KSkun
 */
public class BlockEUOutput extends BlockConverterBase {

    public BlockEUOutput() {
        super( "IF", "EU", TileEUOutput.class);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileEUOutput(pos, state);
    }

}
