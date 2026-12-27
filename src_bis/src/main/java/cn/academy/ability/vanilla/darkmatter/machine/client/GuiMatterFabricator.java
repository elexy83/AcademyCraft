package cn.academy.ability.vanilla.darkmatter.machine.client;

import cn.academy.ability.vanilla.darkmatter.machine.ContainerMatterFabricator;
import cn.academy.ability.vanilla.darkmatter.machine.TileMatterFabricator;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.util.I18n;

/**
 * The screen of the matter fabricator (client only), in the style of AcademyCraft's machines: energy and state in the
 * information panel, and the wireless page to link it to a node.
 */
public final class GuiMatterFabricator {

    private GuiMatterFabricator() {}

    private static String local(String key) {
        return I18n.translateToLocal("ac.gui.matter_fabricator." + key);
    }

    public static ContainerUI apply(ContainerMatterFabricator container) {
        TileMatterFabricator tile = container.tile;
        ContainerUI ui = new ContainerUI(container, WirelessPage.userPage(tile));
        ui.infoPage.histogram(TechUI.histEnergy(tile::getEnergy, tile.getMaxEnergy()))
                .sepline("info")
                .property(local("state"), () -> local(tile.isCharged() ? "state.ready" :
                        tile.getEnergy() > 0 ? "state.charging" : "state.empty"));
        return ui;
    }

}
