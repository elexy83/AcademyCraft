package cn.academy.block.block;

import cn.academy.block.tileentity.TileCatEngine;
import cn.academy.energy.api.WirelessHelper;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.event.energy.LinkUserEvent;
import cn.academy.event.energy.UnlinkUserEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.util.RandUtils;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;

/**
 * @author WeAthFolD
 */
public class BlockCatEngine extends ACBlockContainer {

    public BlockCatEngine() {
        // Material.ROCK (no hardness set: 0); isOpaqueCube = false
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().breakInstantly().nonOpaque(), null);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileCatEngine(pos, state);
    }

    /** onBlockActivated of 1.12. */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockEntity te = world.getBlockEntity(pos);
        if(te instanceof TileCatEngine) {
            if(!world.isClient) {
                TileCatEngine gen = (TileCatEngine) te;
                if(WirelessHelper.isGeneratorLinked(gen)) {
                    MinecraftForge.EVENT_BUS.post(new UnlinkUserEvent(gen));
                    player.sendMessage(Text.translatable("ac.cat_engine.unlink"), false);
                } else {
                    List<IWirelessNode> nodes = WirelessHelper.getNodesInRange(world, pos);
                    if(nodes.isEmpty()) {
                        player.sendMessage(Text.translatable("ac.cat_engine.notfound"), false);
                    } else {
                        IWirelessNode node = nodes.get(RandUtils.rangei(0, nodes.size()));
                        player.sendMessage(Text.translatable("ac.cat_engine.linked", node.getNodeName()), false);
                        MinecraftForge.EVENT_BUS.post(new LinkUserEvent(gen, node));
                    }
                }
            }
            return ActionResult.SUCCESS;
        }

        return ActionResult.PASS;
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

}
