package cn.academy.block.block;

import cn.academy.block.container.ContainerMatrix;
import cn.academy.block.tileentity.TileMatrix;
import cn.academy.energy.client.ui.GuiMatrix2;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * @author WeAthFolD
 *
 */
public class BlockMatrix extends ACBlockMulti {

    public BlockMatrix() {
        // Material.ROCK, setHardness(3.0f), setLightLevel(1f)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(3.0f).luminance(state -> 15));

        addSubBlock(0, 0, 1);
        addSubBlock(1, 0, 1);
        addSubBlock(1, 0, 0);

        addSubBlock(0, 1, 0);
        addSubBlock(0, 1, 1);
        addSubBlock(1, 1, 1);
        addSubBlock(1, 1, 0);

        this.finishInit();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileMatrix(pos, state);
    }

    @Override
    public double[] getRotCenter() {
        return new double[] { 1.0, 0, 1.0};
    }

    /** onBlockActivated of 1.12. */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        // There is a small delay before tileEntity is set after placement
        BlockPos center = this.getOrigin(world, pos);
        if (center == null)
            return ActionResult.PASS;

        if(!player.isSneaking()) {
            guiHandler.openGuiContainer(player, world, center.getX(), center.getY(), center.getZ());
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (placer instanceof PlayerEntity) {
            BlockEntity tile = world.getBlockEntity(pos);
            if (tile instanceof TileMatrix) {
                ((TileMatrix) tile).setPlacer(((PlayerEntity) placer));
            }
        }

        super.onPlaced(world, pos, state, placer, stack);
    }

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerMatrix container = (ContainerMatrix) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiMatrix2.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            TileMatrix te = check(world, x, y, z);
            return te == null ? null : new ContainerMatrix(te, player);
        }

        private TileMatrix check(World world, int x, int y, int z) {
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            return (TileMatrix) (te instanceof TileMatrix ? te : null);
        }
    };

}
