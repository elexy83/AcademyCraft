package cn.academy.block.block;

import cn.academy.block.container.ContainerImagFusor;
import cn.academy.block.tileentity.TileImagFusor;
import cn.academy.crafting.client.ui.GuiImagFusor;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: FRAME was the "actual state" of 1.12 (computed from the tile entity when the block was re-rendered, which the
 * tile entity's sync triggered) and the light value depended on the tile entity (6 when working). The client sets FRAME
 * when the tile entity is synced ({@link #getActualState}, TileImagFusor#onSync); the light comes from FRAME.
 */
public class BlockImagFusor extends ACBlockContainer {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final IntProperty FRAME = IntProperty.of("frame", 0, 4);

    public BlockImagFusor() {
        // Material.ROCK, setHardness(3.0f), setHarvestLevel("pickaxe", 1) (block tags); getLightValue
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(3.0f).luminance(state -> state.get(FRAME) > 0 ? 6 : 0), guiHandler);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(FRAME, 0));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, FRAME);
    }

    @Override
    public void onPlaced(World worldIn, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        worldIn.setBlockState(pos, state.with(FACING, placer.getHorizontalFacing().getOpposite()), 2);
    }

    static final int[] map = { 2, 0, 1, 3 };

    /** getActualState of 1.12 */
    public static BlockState getActualState(BlockState state, BlockView world, BlockPos pos) {
        TileImagFusor te = check(world, pos);
        int frame = 0;
        if (te != null && te.isWorking()) {
            frame = 1 + (int) ((GameTimer.getTime() * 2.5f) % 4);
        }
        return state.with(FRAME, frame);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileImagFusor(pos, state);
    }

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            TileImagFusor te = check(world, new BlockPos(x, y, z));
            return te == null ? null : GuiImagFusor.apply(new ContainerImagFusor(te, player));
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            TileImagFusor te = check(world, new BlockPos(x, y, z));
            return te == null ? null : new ContainerImagFusor(te, player);
        }

    };

    private static TileImagFusor check(BlockView world, BlockPos pos) {
        BlockEntity te = world.getBlockEntity(pos);
        return (TileImagFusor) (te instanceof TileImagFusor ? te : null);
    }

}
