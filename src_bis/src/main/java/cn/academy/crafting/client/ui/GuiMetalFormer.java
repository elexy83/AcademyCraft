package cn.academy.crafting.client.ui;

import cn.academy.Resources;
import cn.academy.block.container.ContainerMetalFormer;
import cn.academy.block.tileentity.TileMetalFormer;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;
import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.ProgressBar;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.event.LeftClickEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.render.font.IFont.FontAlign;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.util.Colors;

import java.util.function.Consumer;

import static cn.academy.crafting.client.ui.MFNetDelegate.*;

/**
 * Port of GuiMetalFormer.scala.
 */
public final class GuiMetalFormer {

    private GuiMetalFormer() {}

    private static Widget template_;

    private static Widget template() {
        if (template_ == null) {
            template_ = CGUIDocument.read(Resources.getGui("rework/page_metalformer")).getWidget("main");
        }
        return template_;
    }

    public static ContainerUI apply(ContainerMetalFormer container) {
        TileMetalFormer tile = container.tile;

        Widget invWidget = template().copy();

        {
            Consumer<TileMetalFormer.Mode> updateModeTexture = mode -> {
                invWidget.getWidget("icon_mode").getComponent(DrawTexture.class).texture = mode.texture;
            };

            updateModeTexture.accept(tile.mode);

            invWidget.getWidget("progress").listen(FrameEvent.class, (w, evt) -> {
                w.getComponent(ProgressBar.class).progress = tile.getWorkProgress();
            });

            invWidget.getWidget("btn_left").listen(LeftClickEvent.class, handleAlt(tile, -1, updateModeTexture));
            invWidget.getWidget("btn_right").listen(LeftClickEvent.class, handleAlt(tile, 1, updateModeTexture));

            {
                FontOption option = new FontOption(10, FontAlign.CENTER, Colors.fromHexColor(0xaaffffff));
                invWidget.getWidget("icon_mode").listen(FrameEvent.class, (w, evt) -> {
                    if (evt.hovering) {
                        TechUI.drawTextBox(tile.mode.toString(), option, 6, -10);
                    }
                });
            }
        }

        Page invPage = InventoryPage.apply(invWidget);
        Page wirelessPage = WirelessPage.userPage(tile);

        ContainerUI ret = new ContainerUI(container, invPage, wirelessPage);

        ret.infoPage.histogram(TechUI.histEnergy(tile::getEnergy, tile.getMaxEnergy()));

        return ret;
    }

    private static Runnable handleAlt(TileMetalFormer tile, int dir, Consumer<TileMetalFormer.Mode> updateModeTexture) {
        return () -> send(MSG_ALTERNATE, tile, dir, Future.create(updateModeTexture));
    }

    private static void send(String channel, Object... args) {
        NetworkMessage.sendToServer(MFNetDelegate.INSTANCE, channel, args);
    }

}
