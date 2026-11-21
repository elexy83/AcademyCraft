package cn.academy.energy.client.ui;

import cn.academy.block.tileentity.TileMatrix;
import cn.academy.energy.api.WirelessHelper;
import cn.academy.energy.client.ui.GuiMatrix2.InitData;
import cn.academy.energy.impl.WirelessNet;
import cn.academy.event.energy.ChangePassEvent;
import cn.academy.event.energy.CreateNetworkEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * object MatrixNetProxy of GuiMatrix.scala (server side of the matrix GUI).
 */
public final class MatrixNetProxy {

    public static final MatrixNetProxy INSTANCE = new MatrixNetProxy();

    private MatrixNetProxy() {}

    /** @StateEventCallback __init(FMLInitializationEvent) */
    public static void init() {
        NetworkS11n.addDirectInstance(INSTANCE);
    }

    public static final String MSG_GATHER_INFO = "gather";
    public static final String MSG_INIT = "init";
    public static final String MSG_CHANGE_PASSWORD = "pass";
    public static final String MSG_CHANGE_SSID = "ssid";

    @Listener(channel=MSG_GATHER_INFO, side=Side.SERVER)
    public void gatherInfo(TileMatrix matrix, Future<InitData> future) {
        WirelessNet net = WirelessHelper.getWirelessNet(matrix);
        InitData result = new InitData();
        if (net != null) {
            result.ssid = net.getSSID();
            result.pass = net.getPassword();
            result.load = net.getLoad();
        }

        future.sendResult(result);
    }

    @Listener(channel=MSG_INIT, side=Side.SERVER)
    public void hInit(TileMatrix matrix, String ssid, String pwd, Future<Boolean> fut) {
        MinecraftForge.EVENT_BUS.post(new CreateNetworkEvent(matrix, ssid, pwd));

        fut.sendResult(true);
    }

    @Listener(channel=MSG_CHANGE_PASSWORD, side=Side.SERVER)
    public void changePassword(TileMatrix matrix, PlayerEntity player, String pwd) {
        if (matrix.getPlacerName().equals(player.getName().getString())) {
            MinecraftForge.EVENT_BUS.post(new ChangePassEvent(matrix, pwd));
        }
    }

    @Listener(channel=MSG_CHANGE_SSID, side=Side.SERVER)
    public void changeSSID(TileMatrix matrix, PlayerEntity player, String newSSID) {
        if (matrix.getPlacerName().equals(player.getName().getString())) {
            WirelessNet net = WirelessHelper.getWirelessNet(matrix);
            if (net != null) {
                net.setSSID(newSSID);
            }
        }
    }

}
