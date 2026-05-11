package cn.academy.block.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Base class for AC machine blocks that have a BlockEntity and open a GUI on right-click.
 *
 * Port notes:
 * - ACBlockContainer (Forge, LambdaLib2) → Block + BlockEntityProvider (Fabric).
 * - GuiHandlerBase removed; use NamedScreenHandlerFactory instead.
 * - Block.Settings passed from subclass via protected static helpers.
 */
public abstract class ACBlockContainer extends Block implements BlockEntityProvider {

    protected ACBlockContainer(Block.Settings settings) {
        super(settings);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos,
                                 PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof net.minecraft.screen.NamedScreenHandlerFactory factory) {
                player.openHandledScreen(factory);
            }
        }
        return ActionResult.SUCCESS;
    }
}
