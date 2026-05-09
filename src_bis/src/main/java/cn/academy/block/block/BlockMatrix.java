package cn.academy.block.block;

import cn.academy.block.tileentity.TileMatrix;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Energy Matrix block — the central hub of a wireless energy network.
 *
 * Port notes: multiblock system (LambdaLib2 ItemBlockMulti) needs re-implementation.
 * For now treated as a single block; multiblock support is a TODO.
 */
public class BlockMatrix extends ACBlockContainer {

    public BlockMatrix() {
        super(Block.Settings.create().strength(3.5f).requiresTool());
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileMatrix(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient) return null;
        return (w, pos, s, be) -> {
            if (be instanceof TileMatrix m) m.tick(w, pos, s);
        };
    }
}
