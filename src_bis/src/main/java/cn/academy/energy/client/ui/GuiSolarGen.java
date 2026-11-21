package cn.academy.energy.client.ui;

import cn.academy.Resources;
import cn.academy.block.container.ContainerSolarGen;
import cn.academy.block.tileentity.TileSolarGen;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;
import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.util.HudUtils;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.util.Identifier;

/**
 * Port of GuiSolarGen.scala.
 */
public final class GuiSolarGen {

    private GuiSolarGen() {}

    private static Widget template_;

    private static Widget template() {
        if (template_ == null) {
            template_ = CGUIDocument.read(Resources.getGui("rework/page_solar")).getWidget("main");
        }
        return template_;
    }

    private static final Identifier texture = Resources.getTexture("guis/effect/effect_solar");

    public static ContainerUI apply(ContainerSolarGen container) {
        TileSolarGen tile = container.tile;

        Widget main = template().copy();

        Widget animFrame = main.getWidget("ui_block/anim_frame");
        animFrame.listen(FrameEvent.class, () -> {
            double v;
            switch (tile.getStatus()) {
                case STOPPED: v = 1.0 / 3.0; break;
                case STRONG: v = 0.0; break;
                case WEAK: v = 2.0 / 3.0; break;
                default: throw new IllegalStateException("MatchError: " + tile.getStatus());
            }
            RenderUtils.loadTexture(texture);
            HudUtils.rawRect(0, 0, 0, v,
                animFrame.transform.width,
                animFrame.transform.height,
                1, 1.0 / 3.0);
        });

        Page invPage = InventoryPage.apply(main);
        Page wirelessPage = WirelessPage.userPage(tile);

        ContainerUI ret = new ContainerUI(container, invPage, wirelessPage);

        ret.infoPage
            .histogram(TechUI.histBuffer(tile::getEnergy, tile.bufferSize))
            .seplineInfo()
            .property("gen_speed", () -> String.format("%.2fIF/T", tile.getGeneration(1024)));

        return ret;
    }

}
