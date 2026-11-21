package cn.academy.energy.client.ui;

import cn.academy.block.container.ContainerPhaseGen;
import cn.academy.block.tileentity.TilePhaseGen;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;
import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.util.Colors;

/**
 * Port of GuiPhaseGen.scala.
 */
public final class GuiPhaseGen {

    private GuiPhaseGen() {}

    public static ContainerUI apply(ContainerPhaseGen container) {
        TilePhaseGen tile = container.tile;
        Page inventoryPage = InventoryPage.apply("phasegen");
        Page wirelessPage = WirelessPage.userPage(tile);

        ContainerUI ret = new ContainerUI(container,  inventoryPage, wirelessPage);
        ret.infoPage.histogram(
            TechUI.histEnergy(tile::getEnergy, tile.bufferSize),
            new TechUI.HistElement("IF", Colors.fromHexColor(0xffb983fb),
                () -> (double) tile.getLiquidAmount() / tile.getTankSize(),
                () -> String.format("%d mB", tile.getLiquidAmount())));

        return ret;
    }

}
