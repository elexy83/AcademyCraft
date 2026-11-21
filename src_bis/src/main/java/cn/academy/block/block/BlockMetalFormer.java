package cn.academy.block.block;

import cn.academy.block.container.ContainerMetalFormer;
import cn.academy.block.tileentity.TileMetalFormer;
import cn.academy.crafting.client.ui.GuiMetalFormer;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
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
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * @author WeAthFolD
 */
public class BlockMetalFormer extends ACBlockContainer {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerMetalFormer container = (ContainerMetalFormer) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiMetalFormer.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            BlockEntity tile = world.getBlockEntity(new BlockPos(x, y, z));
            return tile instanceof TileMetalFormer ? new ContainerMetalFormer((TileMetalFormer) tile, player) : null;
        }
    };

    public BlockMetalFormer() {
        // Material.ROCK, setHardness(3.0f), setHarvestLevel("pickaxe", 1) (block tags)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(3.0f), guiHandler);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public void onPlaced(World worldIn, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        worldIn.setBlockState(pos, state.with(FACING, placer.getHorizontalFacing().getOpposite()), 2);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileMetalFormer(pos, state);
    }

}
