package cn.academy.block.block;

import net.minecraft.block.Block;

/** Wind Generator pillar block (structural, no function on its own). */
public class BlockWindGenPillar extends ACBlockContainer {
    public BlockWindGenPillar() { super(Block.Settings.create().strength(2.5f).requiresTool()); }
    @Override public net.minecraft.block.entity.BlockEntity createBlockEntity(
            net.minecraft.util.math.BlockPos pos, net.minecraft.block.BlockState state) { return null; }
}
