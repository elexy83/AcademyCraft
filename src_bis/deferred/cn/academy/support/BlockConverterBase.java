package cn.academy.support;

import cn.academy.block.block.ACBlockContainer;
import cn.academy.core.client.ui.WirelessPage;
import cn.academy.energy.api.block.IWirelessUser;
import cn.lambdalib2.cgui.CGuiScreen;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.block.BlockState;
import cn.lambdalib2.util.I18n;
import net.minecraft.util.math.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import cn.lambdalib2.util.Side;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.world.World;

import java.util.List;

/**
 * @author WeAthFolD
 */
public abstract class BlockConverterBase extends ACBlockContainer {

    public static class Item extends ItemBlock {

        BlockConverterBase converter;

        public Item(Block block) {
            super(block);
            converter = (BlockConverterBase) block;
        }

                public void addInformation(ItemStack stack, PlayerEntity player, List list, boolean idk) {
            list.add(I18n.format("ac.converter.desc_template", converter.from,
                    converter.to));
        }

    }

    public final Class<? extends BlockEntity> tileType;
    public final String from, to;

    public BlockConverterBase(String _from, String _to, Class<? extends BlockEntity> _tileType) {
        super(Material.ROCK);
        from = _from;
        to = _to;
        tileType = _tileType;
        setHarvestLevel("pickaxe", 0);
        setHardness(2.5f);
    }

    @Override
    @SuppressWarnings("sideonly")
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, PlayerEntity player, EnumHand hand,
                                    Direction facing, float hitX, float hitY, float hitZ) {
        BlockEntity te = world.getBlockEntity(pos);
        if (te != null && tileType.isInstance(te)) {
            if (te instanceof IWirelessUser && !player.isSneaking()) {
                if (world.isClient) {
                    displayGui((IWirelessUser) te);
                }
                return true;
            }
        }
        return false;
    }

        private void displayGui(IWirelessUser te) {
        CGuiScreen screen = new CGuiScreen() {
            @Override
            public boolean doesGuiPauseGame() {
                return false;
            }
        };
        screen.getGui().addWidget(WirelessPage.userPage((BlockEntity) te).window());

        MinecraftClient.getInstance().displayGuiScreen(screen);
    }

}