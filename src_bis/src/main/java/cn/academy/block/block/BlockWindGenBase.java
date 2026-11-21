package cn.academy.block.block;

import cn.academy.ACBlocks;
import cn.academy.block.container.ContainerWindGenBase;
import cn.academy.block.tileentity.TileWindGenBase;
import cn.academy.energy.client.ui.GuiWindGenBase;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 */
public class BlockWindGenBase extends ACBlockMulti {

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerWindGenBase container = (ContainerWindGenBase) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiWindGenBase.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            TileWindGenBase tile = locate(world, x, y, z);
            return tile == null ? null : new ContainerWindGenBase(player, tile);
        }

        private TileWindGenBase locate(World world, int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            Block b = world.getBlockState(pos).getBlock();
            if(b != ACBlocks.windgen_base)
                return null;

            BlockEntity te = ACBlocks.windgen_base.getOriginTile(world, pos);
            return te instanceof TileWindGenBase ? (TileWindGenBase) te : null;
        }
    };

    public BlockWindGenBase() {
        // Material.ROCK, setHardness(4.0f), setHarvestLevel("pickaxe", 2) (block tags)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(4.0f));
        addSubBlock(new int[][] {
            { 0, 1, 0 }
        });
        finishInit();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileWindGenBase(pos, state);
    }

    @Override
    public double[] getRotCenter() {
        return new double[] { 0.5, 0, 0.5 };
    }

    /**
     * onBlockActivated of 1.12 (with the held item: 1.21 calls onUseWithItem first). Holding a pillar, the
     * activation fails and the item is used (placed).
     */
    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos,
                                             PlayerEntity player, Hand hand, BlockHitResult hit) {
        if(stack.getItem() == ACBlocks.item_windgen_pillar)
            return ItemActionResult.SKIP_DEFAULT_BLOCK_INTERACTION;

        return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if(!player.isSneaking()) {
            if (!world.isClient) {
                guiHandler.openGuiContainer(player, world, pos.getX(), pos.getY(), pos.getZ());
            }
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

}
