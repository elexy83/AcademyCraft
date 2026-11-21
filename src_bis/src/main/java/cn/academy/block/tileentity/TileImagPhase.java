package cn.academy.block.tileentity;

import cn.academy.block.ACTileEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

public class TileImagPhase extends BlockEntity implements IRenderPass {

    public TileImagPhase(BlockPos pos, BlockState state) {
        super(ACTileEntities.IMAG_PHASE, pos, state);
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }
}
