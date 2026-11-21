package cn.academy.crafting.client.ui;

import cn.academy.Resources;
import cn.academy.block.container.ContainerImagFusor;
import cn.academy.block.tileentity.TileImagFusor;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;
import cn.academy.core.client.ui.WirelessPage;
import cn.academy.crafting.ImagFusorRecipes.IFRecipe;
import cn.academy.util.LocalHelper;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.ProgressBar;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;

/**
 * Port of GuiImagFusor.scala.
 */
public final class GuiImagFusor {

    private GuiImagFusor() {}

    private static Widget template_;

    private static Widget template() {
        if (template_ == null) {
            template_ = CGUIDocument.read(Resources.getGui("rework/page_imagfusor")).getWidget("main");
        }
        return template_;
    }

    private static final LocalHelper local = LocalHelper.at("ac.imag_fusor");

    public static ContainerUI apply(ContainerImagFusor container) {
        TileImagFusor tile = container.tile;

        Page invPage = InventoryPage.apply(template().copy());

        ContainerUI ret = new ContainerUI(container, invPage, WirelessPage.userPage(tile));

        { // Work progress display
            Widget progWidget = invPage.window().getWidget("progress");
            ProgressBar bar = progWidget.getComponent(ProgressBar.class);

            progWidget.listen(FrameEvent.class, () -> {
                bar.progress = tile.getWorkProgress();
            });
        }

        { // Imag requirement display
            Widget reqWidget = invPage.window().getWidget("text_imagneeded");
            TextBox text = reqWidget.getComponent(TextBox.class);

            text.content = "IDLE";

            reqWidget.listen(FrameEvent.class, () -> {
                IFRecipe recipe = tile.getCurrentRecipe();
                text.content = recipe == null ? "IDLE" : String.valueOf(recipe.consumeLiquid);
            });
        }

        ret.infoPage.histogram(
            TechUI.histEnergy(tile::getEnergyForDisplay, tile.getMaxEnergy()),
            TechUI.histPhaseLiquid(tile::getLiquidAmount, tile.getTankSize()));

        return ret;
    }

}
