package cn.academy.ability.vanilla.mentalout.vat;

import cn.academy.ability.vanilla.mentalout.MentalOutData;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.vat.client.GuiExteriorVat;
import cn.academy.block.block.ACBlockMulti;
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
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Exterior, the brain vat (not part of the original mod): 5x5 blocks wide and 8 high, centered on the block it is
 * placed on. The player who places it is linked to it, unless his vat still exists: then it belongs to nobody.
 */
public class BlockExteriorVat extends ACBlockMulti {

    /** Half width (the vat is 2 * RADIUS + 1 blocks wide) and height, in blocks. */
    public static final int RADIUS = 2, HEIGHT = 8;

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerExteriorVat container = (ContainerExteriorVat) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiExteriorVat.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            return te instanceof TileExteriorVat vat ? new ContainerExteriorVat(player, vat) : null;
        }
    };

    public BlockExteriorVat() {
        super(AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(4.0f, 12.0f).nonOpaque().allowsSpawning((s, w, p, t) -> false));
        for (int x = -RADIUS; x <= RADIUS; ++x) {
            for (int y = 0; y < HEIGHT; ++y) {
                for (int z = -RADIUS; z <= RADIUS; ++z) {
                    if (x != 0 || y != 0 || z != 0) {
                        addSubBlock(x, y, z);
                    }
                }
            }
        }
        finishInit();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileExteriorVat(pos, state);
    }

    /** The vat is centered on its origin block. */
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

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && placer instanceof ServerPlayerEntity player &&
                world.getBlockEntity(pos) instanceof TileExteriorVat vat) {
            // One vat per player: while his vat exists, a new one belongs to nobody
            TileExteriorVat current = MentalOutHelper.linkedVat(player);
            if (current != null && current != vat) {
                MentalOutHelper.fail(player, "vat.already_linked", current.getPos().toShortString());
                return;
            }
            vat.setOwner(player);
            MentalOutData.get(player).linkVat(world, pos);
            MentalOutHelper.info(player, "vat.linked");
        }
    }

    @Override
    public void breakBlock(World world, BlockPos pos, BlockState state) {
        if (!world.isClient && getOriginTile(world, pos) instanceof TileExteriorVat vat && vat.owner != null &&
                world.getServer() != null) {
            ServerPlayerEntity owner = world.getServer().getPlayerManager().getPlayer(vat.owner);
            if (owner != null) {
                MentalOutData.get(owner).unlinkVat(world, vat.getPos());
            }
        }
        super.breakBlock(world, pos, state);
    }

}
