package cn.academy.block.block;

import cn.academy.block.tileentity.TileMetalFormer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Metal Former — processes metals into plates/components via the Metal Former recipe system.
 */
public class BlockMetalFormer extends ACBlockContainer {
    public BlockMetalFormer() { super(Block.Settings.create().strength(3.0f).requiresTool()); }

    @Nullable @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileMetalFormer(pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient) return null;
        return (w, pos, s, be) -> { if (be instanceof TileMetalFormer m) TileMetalFormer.serverTick(w, pos, s, m); };
    }
}
