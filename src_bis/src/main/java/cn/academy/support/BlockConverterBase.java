package cn.academy.support;

import cn.academy.block.block.ACBlockContainer;
import cn.academy.energy.api.block.IWirelessUser;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;

/**
 * Port of BlockConverterBase: the energy bridges. Material.ROCK with the pickaxe (harvest level 0) and hardness 2.5;
 * right click (not sneaking) opens the wireless user page of the tile.
 *
 * @author WeAthFolD
 */
public abstract class BlockConverterBase extends ACBlockContainer {

    /** Kept from the original, which registered the converters with a plain ItemBlock (this tooltip isn't shown). */
    public static class Item extends BlockItem {
        BlockConverterBase converter;

        public Item(Block block) {
            super(block, new net.minecraft.item.Item.Settings());
            converter = (BlockConverterBase) block;
        }

        @Override
        public void appendTooltip(ItemStack stack, net.minecraft.item.Item.TooltipContext context, List<Text> list,
                                  TooltipType type) {
            list.add(Text.translatable("ac.converter.desc_template", converter.from, converter.to));
        }
    }

    public final Class<? extends BlockEntity> tileType;
    public final String from, to;

    public BlockConverterBase(String _from, String _to, Class<? extends BlockEntity> _tileType) {
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(2.5f));
        from = _from;
        to = _to;
        tileType = _tileType;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockEntity te = world.getBlockEntity(pos);
        if (te != null && tileType.isInstance(te)) {
            if (te instanceof IWirelessUser && !player.isSneaking()) {
                if (world.isClient) {
                    cn.academy.support.client.ConverterGui.display(te);
                }
                return ActionResult.SUCCESS;
            }
        }
        return ActionResult.PASS;
    }

}
