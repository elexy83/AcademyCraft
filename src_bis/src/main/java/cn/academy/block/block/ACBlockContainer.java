package cn.academy.block.block;

import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.util.ITickable;
import cn.lambdalib2.util.StackUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * BaseClass for typical block containers. will automatically try to open the container gui.
 * @author WeAthFolD
 * <p>
 * 1.21: BlockContainer → {@link BlockWithEntity} (Material → Settings); tile entities implementing
 * {@link ITickable} get a ticker, like 1.12's ITickable tiles; breakBlock → onStateReplaced.
 */
public abstract class ACBlockContainer extends BlockWithEntity {

    final GuiHandlerBase guiHandler;

    public ACBlockContainer(Settings settings) {
        this(settings, null);
    }

    public ACBlockContainer(Settings settings, GuiHandlerBase _guiHandler) {
        super(settings);
        guiHandler = _guiHandler;
    }

    /** Not data driven: the codec always gives this block. */
    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return MapCodec.unit(this);
    }

    /** onBlockActivated of 1.12 (called with or without an item in hand). */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if(guiHandler != null && !player.isSneaking()) {
            if(!world.isClient)
                guiHandler.openGuiContainer(player, world, pos.getX(), pos.getY(), pos.getZ());
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    /** breakBlock of 1.12. */
    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock())) {
            if(!world.isClient) {
                BlockEntity te = world.getBlockEntity(pos);
                if(te instanceof Inventory) {
                    StackUtils.dropItems(world, pos, (Inventory) te);
                }
            }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    /** ITickable tile entities. */
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return ITickable.ticker();
    }
}
