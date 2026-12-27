package cn.academy.cyborg.unit;

import cn.academy.block.block.ACBlockMulti;
import cn.academy.cyborg.client.GuiTherapyUnit;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.pathing.NavigationType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The Cyborg Therapy Unit (not part of the original mod, see CYBORG.md): 3x3x3 blocks, centered on the block it is placed on,
 * its front toward the player. The patient stands on its platform: unlike the other machines, it is open (only the platform,
 * the column behind him, the ring above and the foot of its console are solid). Right click: its screen.
 */
public class BlockTherapyUnit extends ACBlockMulti {

    /** What a block of the machine holds, besides the column: its plinth, the space where he stands, its ring; CONSOLE: its plinth and
     *  the foot of its console (its front corner on the right of who faces it, tools/cyborg/unit.py: CONSOLE). */
    public enum Cell implements StringIdentifiable {
        FLOOR, OPEN, TOP, CONSOLE;

        @Override
        public String asString() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Cell> CELL = EnumProperty.of("cell", Cell.class);
    public static final BooleanProperty COLUMN = BooleanProperty.of("column");
    /** Where its front is. */
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    // its plinth, its ring (2.70 to 2.93 high), the console in the middle of its block
    private static final VoxelShape PLATFORM = createCuboidShape(0, 0, 0, 16, 8, 16), RING = createCuboidShape(0, 11, 0, 16, 15, 16),
            CONSOLE_FOOT = VoxelShapes.union(PLATFORM, createCuboidShape(5, 8, 5, 11, 16, 11)),
            BACK_NORTH = createCuboidShape(1, 0, 6, 15, 16, 16), BACK_SOUTH = createCuboidShape(1, 0, 0, 15, 16, 10),
            BACK_WEST = createCuboidShape(6, 0, 1, 16, 16, 15), BACK_EAST = createCuboidShape(0, 0, 1, 10, 16, 15);

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerTherapyUnit container = (ContainerTherapyUnit) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiTherapyUnit.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            return te instanceof TileTherapyUnit tile ? new ContainerTherapyUnit(player, tile) : null;
        }
    };

    public BlockTherapyUnit() {
        super(AbstractBlock.Settings.create().mapColor(MapColor.WHITE).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(4.0f, 12.0f).nonOpaque().allowsSpawning((s, w, p, t) -> false)
                .suffocates((s, w, p) -> false).blockVision((s, w, p) -> false)
                .luminance(s -> s.get(CELL) == Cell.OPEN ? 0 : 7));
        for (int x = -1; x <= 1; ++x) {
            for (int y = 0; y < 3; ++y) {
                for (int z = -1; z <= 1; ++z) {
                    if (x != 0 || y != 0 || z != 0) {
                        addSubBlock(x, y, z);
                    }
                }
            }
        }
        finishInit();
        setDefaultState(getStateManager().getDefaultState().with(CELL, Cell.FLOOR).with(COLUMN, false).with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(CELL, COLUMN, FACING);
    }

    /** The shape of each of its blocks is in its state (the game asks for it even before the tile entities are synced). */
    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!(world.getBlockEntity(pos) instanceof IMultiTile tile) || tile.getBlockInfo() == null) {
            return;
        }
        Direction dir = tile.getBlockInfo().getDir();
        for (int x = -1; x <= 1; ++x) {
            for (int y = 0; y < 3; ++y) {
                for (int z = -1; z <= 1; ++z) {
                    SubBlockPos q = rotate(new SubBlockPos(x, y, z), dir);
                    BlockPos at = pos.add(q.dx, q.dy, q.dz);
                    if (world.getBlockState(at).isOf(this)) {
                        Cell cell = y == 0 ? x == -1 && z == -1 ? Cell.CONSOLE : Cell.FLOOR : y == 2 && (x != 0 || z != 0) ? Cell.TOP : Cell.OPEN;
                        world.setBlockState(at, getDefaultState().with(CELL, cell).with(COLUMN, x == 0 && z == 1).with(FACING, dir));
                    }
                }
            }
        }
    }

    private static VoxelShape back(Direction front) {
        return switch (front) {
            case SOUTH -> BACK_SOUTH;
            case WEST -> BACK_WEST;
            case EAST -> BACK_EAST;
            default -> BACK_NORTH;
        };
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        VoxelShape s = switch (state.get(CELL)) {
            case FLOOR -> PLATFORM;
            case CONSOLE -> CONSOLE_FOOT;
            case TOP -> RING;
            case OPEN -> VoxelShapes.empty();
        };
        return state.get(COLUMN) ? VoxelShapes.union(s, back(state.get(FACING))) : s;
    }

    @Override
    protected boolean canPathfindThrough(BlockState state, NavigationType type) {
        return false;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileTherapyUnit(pos, state);
    }

    /** The machine is centered on its origin block. */
    @Override
    public double[] getRotCenter() {
        return new double[] { 0.5, 0, 0.5 };
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockPos origin = getOrigin(world, pos);
        if (origin == null || player.isSneaking()) {
            return ActionResult.PASS;
        }
        guiHandler.openGuiContainer(player, world, origin.getX(), origin.getY(), origin.getZ());
        return ActionResult.SUCCESS;
    }

}
