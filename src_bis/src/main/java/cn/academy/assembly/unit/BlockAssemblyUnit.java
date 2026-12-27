package cn.academy.assembly.unit;

import cn.academy.assembly.client.GuiAssemblyUnit;
import cn.academy.block.block.ACBlockMulti;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.InventoryProvider;
import net.minecraft.block.MapColor;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.pathing.NavigationType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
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
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The Precision Assembly Unit (not part of the original mod, see ASSEMBLY_UNIT.md): 3x3x3 blocks, centered on the block it is
 * placed on, its front toward the player. Right click: what lies on its table if there is something, otherwise its screen.
 */
public class BlockAssemblyUnit extends ACBlockMulti implements InventoryProvider {

    /** What a block of the machine holds (left and right: of who faces it). */
    public enum Cell implements StringIdentifiable {
        /** Its shell: all of the block; the half of it in front; in front in the middle, its console. */
        BASE(box(0, 0, 0, 16, 14.5, 16)), FRONT(box(0, 0, 7, 16, 14.5, 16)), CONSOLE(box(0, 0, 7, 16, 14.5, 16), box(1, 12, 2.7, 15, 16, 7)),
        /** The wall under the arch, its hatch; a side of the arch, the foot of a big screen, the screen. */
        WALL(box(0, 0, 13.2, 16, 16, 15), box(1, 2.2, 10.6, 15, 16, 13.2)),
        WALL_LEFT(box(9, 0, 8, 10.6, 16, 15), box(10.6, 0, 13.2, 16, 16, 15), box(3.8, 0, 8.8, 5.4, 8.4, 10.4), box(0.6, 8.4, 7.2, 9, 16, 10.8)),
        WALL_RIGHT(box(5.4, 0, 8, 7, 16, 15), box(0, 0, 13.2, 5.4, 16, 15), box(10.6, 0, 8.8, 12.2, 8.4, 10.4), box(7, 8.4, 7.2, 15.4, 16, 10.8)),
        /** The foot of an arm. */
        ARM(box(5, 0, 9.5, 11.5, 11, 16)),
        /** The top of the arch, of the screens. */
        ROOF(box(0, 0, 12.4, 16, 4.7, 15), box(0, 4.7, 10.4, 16, 8.5, 15), box(0, 8.5, 0, 16, 12.4, 12.5)),
        ROOF_LEFT(box(9, 0, 8, 10.6, 8.5, 15), box(10.6, 0, 12.4, 16, 8.5, 15), box(9, 8.5, 0, 16, 12.4, 12.5), box(0.6, 0, 7.2, 9, 3.2, 10.8)),
        ROOF_RIGHT(box(5.4, 0, 8, 7, 8.5, 15), box(0, 0, 12.4, 5.4, 8.5, 15), box(0, 8.5, 0, 7, 12.4, 12.5), box(7, 0, 7.2, 15.4, 3.2, 10.8)),
        /** The ring of light that hangs in it. */
        LAMP(box(0, 7.8, 0, 16, 11.8, 16)), LAMP_FRONT(box(0, 7.8, 11.7, 16, 10.7, 16)), LAMP_LEFT(box(9, 7.8, 0, 16, 11.8, 16)),
        LAMP_RIGHT(box(0, 7.8, 0, 7, 11.8, 16)),
        OPEN;

        /** By the direction of its front. */
        final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

        Cell(double[]... boxes) {
            for (Direction d : Direction.Type.HORIZONTAL) {
                VoxelShape s = VoxelShapes.empty();
                for (double[] b : boxes) {
                    double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
                    s = VoxelShapes.union(s, switch (d) {
                        case SOUTH -> createCuboidShape(16 - x1, b[1], 16 - z1, 16 - x0, b[4], 16 - z0);
                        case WEST -> createCuboidShape(z0, b[1], 16 - x1, z1, b[4], 16 - x0);
                        case EAST -> createCuboidShape(16 - z1, b[1], x0, 16 - z0, b[4], x1);
                        default -> createCuboidShape(x0, b[1], z0, x1, b[4], z1);
                    });
                }
                shapes.put(d, s);
            }
        }

        /** Its front toward the north (z = 0), in sixteenths of a block. */
        private static double[] box(double... b) {
            return b;
        }

        /** The block at (x, y, z) from the origin when its front is toward the north: z = -1 is its front, x = -1 its left. */
        static Cell at(int x, int y, int z) {
            return switch (y) {
                case 0 -> z >= 0 ? BASE : x == 0 ? CONSOLE : FRONT;
                case 1 -> z > 0 ? x == 0 ? WALL : x < 0 ? WALL_LEFT : WALL_RIGHT : z == 0 && x != 0 ? ARM : OPEN;
                default -> z > 0 ? x == 0 ? ROOF : x < 0 ? ROOF_LEFT : ROOF_RIGHT : z == 0 ? x == 0 ? LAMP : x < 0 ? LAMP_LEFT : LAMP_RIGHT :
                        x == 0 ? LAMP_FRONT : OPEN;
            };
        }

        @Override
        public String asString() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Cell> CELL = EnumProperty.of("cell", Cell.class);
    /** Where its front is. */
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerAssemblyUnit container = (ContainerAssemblyUnit) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiAssemblyUnit.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            return te instanceof TileAssemblyUnit tile ? new ContainerAssemblyUnit(player, tile) : null;
        }
    };

    public BlockAssemblyUnit() {
        super(AbstractBlock.Settings.create().mapColor(MapColor.WHITE).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(4.0f, 12.0f).nonOpaque().allowsSpawning((s, w, p, t) -> false)
                .suffocates((s, w, p) -> false).blockVision((s, w, p) -> false)
                .luminance(s -> s.get(CELL) == Cell.LAMP ? 12 : 0));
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
        setDefaultState(getStateManager().getDefaultState().with(CELL, Cell.BASE).with(FACING, Direction.NORTH));
    }

    /** Hoppers and pipes: each of its cells leads to the inventory of its origin (its reserve, its table). */
    @Override
    public SidedInventory getInventory(BlockState state, WorldAccess world, BlockPos pos) {
        return world instanceof World w && getOriginTile(w, pos) instanceof TileAssemblyUnit tile ? tile : null;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(CELL, FACING);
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
                        world.setBlockState(at, getDefaultState().with(CELL, Cell.at(x, y, z)).with(FACING, dir));
                    }
                }
            }
        }
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(CELL).shapes.get(state.get(FACING));
    }

    @Override
    protected boolean canPathfindThrough(BlockState state, NavigationType type) {
        return false;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileAssemblyUnit(pos, state);
    }

    /** The machine is centered on its origin block. */
    @Override
    public double[] getRotCenter() {
        return new double[] { 0.5, 0, 0.5 };
    }

    /** What it was making falls too. */
    @Override
    public void breakBlock(World world, BlockPos pos, BlockState state) {
        if (!world.isClient && world.getBlockEntity(pos) instanceof TileAssemblyUnit t && t.isOrigin()) {
            t.giveBack(world);
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockPos origin = getOrigin(world, pos);
        if (origin == null || player.isSneaking()) {
            return ActionResult.PASS;
        }
        if (world.getBlockEntity(origin) instanceof TileAssemblyUnit t && !t.getStack(TileAssemblyUnit.OUTPUT).isEmpty()) {
            if (!world.isClient) {
                player.getInventory().offerOrDrop(t.removeStack(TileAssemblyUnit.OUTPUT));
                world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.4f, 1.4f);
                t.markDirty();
                t.sync();
            }
            return ActionResult.success(world.isClient);
        }
        guiHandler.openGuiContainer(player, world, origin.getX(), origin.getY(), origin.getZ());
        return ActionResult.SUCCESS;
    }

}
