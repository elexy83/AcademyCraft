package cn.academy.energy.client.ui;

import cn.academy.block.container.ContainerMatrix;
import cn.academy.block.tileentity.TileMatrix;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.s11n.SerializeNullable;
import cn.lambdalib2.s11n.SerializeStrategy;
import cn.lambdalib2.s11n.SerializeStrategy.ExposeStrategy;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkS11nType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

import java.util.function.Consumer;

import static cn.academy.energy.client.ui.MatrixNetProxy.*;

/**
 * object GuiMatrix2 of GuiMatrix.scala.
 */
public final class GuiMatrix2 {

    private GuiMatrix2() {}

    public static ContainerUI apply(ContainerMatrix container) {
        TileMatrix tile = container.tile;
        PlayerEntity thePlayer = MinecraftClient.getInstance().player;
        boolean isPlacer = tile.getPlacerName().equals(thePlayer.getName().getString());

        Page invPage = InventoryPage.apply("matrix");

        ContainerUI ret = new ContainerUI(container, invPage);

        {
            @SuppressWarnings("unchecked")
            Consumer<InitData>[] rebuildInfo = new Consumer[1];
            rebuildInfo[0] = data -> {
                ret.infoPage.reset();

                ret.infoPage.histogram(
                    TechUI.histCapacity(() -> data.load, tile::getCapacity)
                );

                ret.infoPage.seplineInfo()
                    .property("owner", tile::getPlacerName)
                    .property("range", () -> String.format("%.0f", tile.getRange()))
                    .property("bandwidth", () -> tile.getBandwidth() + " IF/T");

                if (data.init()) {
                    ret.infoPage.sepline("wireless_info");
                    if (isPlacer) {
                        ret.infoPage
                            .property("ssid", () -> data.ssid, newSSID -> {
                                send(MSG_CHANGE_SSID, tile, thePlayer, newSSID);
                            })
                            .sepline("change_pass")
                            .property("password", () -> data.pass, newPass -> {
                                send(MSG_CHANGE_PASSWORD, tile, thePlayer, newPass);
                            }, true);
                    } else {
                        ret.infoPage
                            .property("ssid", () -> data.ssid)
                            .property("password", () -> data.pass, null, true);
                    }
                } else {
                    TextBox[] ssidCell = new TextBox[1];
                    TextBox[] passwordCell = new TextBox[1];

                    if (isPlacer) {
                        ret.infoPage
                            .sepline("wireless_init")
                            .property("ssid", () -> "", s -> {}, false, false, ssidCell)
                            .property("password", () -> "", s -> {}, true, false, passwordCell)
                            .blank(1)
                            .button("INIT", () -> {
                                TextBox ssidBox = ssidCell[0], passBox = passwordCell[0];
                                send(MSG_INIT, tile, ssidBox.content, passBox.content, Future.create((Boolean b) ->
                                    send(MSG_GATHER_INFO, tile, Future.create((InitData inf) -> rebuildInfo[0].accept(inf)))
                                ));
                            });
                    } else {
                        ret.infoPage.sepline("wireless_noinit");
                    }
                }
            };

            send(MSG_GATHER_INFO, tile, Future.create((InitData inf) -> rebuildInfo[0].accept(inf)));
        }

        return ret;
    }

    private static void send(String channel, Object... args) {
        NetworkMessage.sendToServer(MatrixNetProxy.INSTANCE, channel, args);
    }

    @NetworkS11nType
    @SerializeStrategy(strategy=ExposeStrategy.ALL)
    static class InitData {
        @SerializeNullable
        String ssid = null;
        @SerializeNullable
        String pass = null;
        int load = 0;

        boolean init() {
            return ssid != null;
        }
    }

}
