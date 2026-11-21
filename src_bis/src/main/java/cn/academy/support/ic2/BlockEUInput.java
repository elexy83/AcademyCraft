package cn.academy.support.ic2;

import cn.academy.support.BlockConverterBase;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/**
 *
 * @author KSkun
 */
public class BlockEUInput extends BlockConverterBase {

    public BlockEUInput() {
        super( "EU", "IF", TileEUInput.class);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileEUInput(pos, state);
    }

}
