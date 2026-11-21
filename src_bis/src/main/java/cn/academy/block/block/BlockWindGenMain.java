package cn.academy.block.block;

import cn.academy.ACBlocks;
import cn.academy.block.container.ContainerWindGenMain;
import cn.academy.block.tileentity.TileWindGenMain;
import cn.academy.energy.client.ui.GuiWindGenMain;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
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
public class BlockWindGenMain extends ACBlockMulti {

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerWindGenMain container = (ContainerWindGenMain) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiWindGenMain.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            TileWindGenMain gen = locate(world, x, y, z);
            return gen == null ? null : new ContainerWindGenMain(player, gen);
        }

        TileWindGenMain locate(World world, int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            Block block = world.getBlockState(pos).getBlock();
            if(block != ACBlocks.windgen_main)
                return null;
            BlockEntity te = ACBlocks.windgen_main.getOriginTile(world, pos);
            return (TileWindGenMain) ((te instanceof TileWindGenMain) ? te : null);
        }
    };

    public BlockWindGenMain() {
        // Material.ROCK, setHardness(4.0f), setHarvestLevel("pickaxe", 2) (block tags)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(4.0f));
        this.addSubBlock(new int[][] {
            { 0, 0, -1 },
            { 0, 0, 1 }
        });
        finishInit();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileWindGenMain(pos, state);
    }

    @Override
    public double[] getRotCenter() {
        return new double[] { 0.5, 0, 0.4 };
    }

    /** onBlockActivated of 1.12. */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if(!player.isSneaking()) {
            guiHandler.openGuiContainer(player, world, pos.getX(), pos.getY(), pos.getZ());
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

}
