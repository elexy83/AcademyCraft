package cn.academy.block.block;

import net.minecraft.block.Block;

/**
 * Wind Generator base block (bottom part of the wind generator multiblock).
 * TODO: re-implement multiblock logic (LambdaLib2 multiblock removed).
 */
public class BlockWindGenBase extends ACBlockContainer {
    public BlockWindGenBase() { super(Block.Settings.create().strength(3.0f).requiresTool()); }
    @Override public net.minecraft.block.entity.BlockEntity createBlockEntity(
            net.minecraft.util.math.BlockPos pos, net.minecraft.block.BlockState state) { return null; }
}
