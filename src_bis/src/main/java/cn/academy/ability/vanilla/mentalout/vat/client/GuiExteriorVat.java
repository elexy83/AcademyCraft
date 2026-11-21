package cn.academy.ability.vanilla.mentalout.vat.client;

import cn.academy.ability.vanilla.mentalout.vat.ContainerExteriorVat;
import cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.util.I18n;

/**
 * The screen of the vat (client only), in the style of AcademyCraft's machines: energy, brain development, owner and
 * state in the information panel, and the wireless page to link the vat to a node.
 */
public final class GuiExteriorVat {

    private GuiExteriorVat() {}

    private static String local(String key) {
        return I18n.translateToLocal("ac.gui.exterior_vat." + key);
    }

    public static ContainerUI apply(ContainerExteriorVat container) {
        TileExteriorVat tile = container.tile;
        ContainerUI ui = new ContainerUI(container, WirelessPage.userPage(tile));
        ui.infoPage.histogram(TechUI.histEnergy(tile::getEnergy, tile.getMaxEnergy()))
                .sepline("info")
                .property(local("brain"), () -> String.format("%.1f%%", tile.development * 100))
                .property(TechUI.localProperty.get("owner"), () -> tile.ownerName.isEmpty() ? "-" : tile.ownerName)
                .property(local("state"), () -> state(tile));
        return ui;
    }

    private static String state(TileExteriorVat tile) {
        if (!tile.isDeveloped()) {
            return local(tile.getEnergy() >= TileExteriorVat.DEVELOP_COST ? "state.growing" : "state.no_energy");
        }
        return local(tile.isCharged() ? "state.ready" : "state.charging");
    }

}
