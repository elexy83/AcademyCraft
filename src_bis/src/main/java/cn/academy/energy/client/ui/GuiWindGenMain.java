package cn.academy.energy.client.ui;

import cn.academy.block.container.ContainerWindGenMain;
import cn.academy.block.tileentity.TileWindGenMain;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;

/**
 * Port of GuiWindGenMain.scala.
 */
public final class GuiWindGenMain {

    private GuiWindGenMain() {}

    public static ContainerUI apply(ContainerWindGenMain container) {
        TileWindGenMain tile = container.tile;

        Page invPage = InventoryPage.apply("windmain");

        ContainerUI ret = new ContainerUI(container, invPage);

        ret.infoPage.property("altitude", () -> tile.getPos().getY());

        return ret;
    }

}
