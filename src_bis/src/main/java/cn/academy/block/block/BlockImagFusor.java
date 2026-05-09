package cn.academy.block.block;

import cn.academy.block.tileentity.TileImagFusor;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/** Imaginary Fusor — specialized crafting machine for AcademyCraft recipes. */
public class BlockImagFusor extends ACBlockContainer {
    public BlockImagFusor() { super(Block.Settings.create().strength(3.0f).requiresTool()); }

    @Nullable @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileImagFusor(pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient) return null;
        return (w, pos, s, be) -> { if (be instanceof TileImagFusor f) TileImagFusor.serverTick(w, pos, s, f); };
    }
}
