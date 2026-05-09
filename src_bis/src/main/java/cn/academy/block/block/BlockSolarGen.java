package cn.academy.block.block;

import cn.academy.block.tileentity.TileSolarGen;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/** Solar Generator — generates energy from sunlight. */
public class BlockSolarGen extends ACBlockContainer {
    public BlockSolarGen() {
        super(Block.Settings.create().strength(2.5f).requiresTool());
    }

    @Nullable @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileSolarGen(pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient) return null;
        return (w, pos, s, be) -> { if (be instanceof TileSolarGen g) g.tick(w, pos, s); };
    }
}
