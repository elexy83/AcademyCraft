package cn.academy.block.block;

import cn.academy.ability.develop.DeveloperType;
import cn.academy.block.tileentity.TileDeveloper;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Ability Developer block (normal and advanced variants).
 * Used to learn and upgrade ESPer skills.
 */
public class BlockDeveloper extends ACBlockContainer {

    public final DeveloperType developerType;

    public BlockDeveloper(DeveloperType type) {
        super(Block.Settings.create().strength(3.5f).requiresTool());
        this.developerType = type;
    }

    @Nullable @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileDeveloper(developerType, pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient) return null;
        return (w, pos, s, be) -> { if (be instanceof TileDeveloper d) d.tick(w, pos, s); };
    }
}
