package cn.academy.block.block;

import cn.academy.block.tileentity.TileAbilityInterferer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Ability Interferer — blocks ESPer ability usage in a radius.
 * Used by adversaries or for balance/containment gameplay.
 */
public class BlockAbilityInterferer extends ACBlockContainer {
    public BlockAbilityInterferer() { super(Block.Settings.create().strength(4.0f).requiresTool()); }

    @Nullable @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileAbilityInterferer(pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient) return null;
        return (w, pos, s, be) -> { if (be instanceof TileAbilityInterferer i) i.tick(w, pos, s); };
    }
}
