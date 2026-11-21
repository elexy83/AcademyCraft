package cn.academy.block.block;

import cn.academy.block.container.ContainerSolarGen;
import cn.academy.block.tileentity.TileSolarGen;
import cn.academy.energy.client.ui.GuiSolarGen;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 */
public class BlockSolarGen extends ACBlockMulti {

    @RegGuiHandler
    public static final GuiHandlerBase handler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerSolarGen container = ((ContainerSolarGen) getServerContainer(player, world, x, y, z));
            return container == null ? null : GuiSolarGen.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            if (te instanceof TileSolarGen) {
                return new ContainerSolarGen(player, ((TileSolarGen) te));
            } else {
                return null;
            }
        }
    };

    public BlockSolarGen() {
        // Material.ROCK, setHardness(1.5f), setHarvestLevel("pickaxe", 1) (block tags)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(1.5f));
//        setBlockBounds(0, 0, 0, 1, 0.5f, 1);
        this.finishInit();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileSolarGen(pos, state);
    }

    @Override
    public double[] getRotCenter() {
        return new double[] { 0.5, 0, 0.5 };
    }

    /** onBlockActivated of 1.12. isOpaqueCube = false, INVISIBLE: see BlockMulti. */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if(handler != null && !player.isSneaking()) {
            if(!world.isClient)
                handler.openGuiContainer(player, world, pos.getX(), pos.getY(), pos.getZ());
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

}
