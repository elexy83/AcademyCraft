package cn.academy.crafting.client.ui;

import cn.academy.block.tileentity.TileMetalFormer;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.util.Side;

/**
 * object MFNetDelegate of GuiMetalFormer.scala (server side of the Metal Former GUI).
 */
public final class MFNetDelegate {

    public static final MFNetDelegate INSTANCE = new MFNetDelegate();

    private MFNetDelegate() {}

    /** @StateEventCallback init(FMLInitializationEvent) */
    public static void init() {
        NetworkS11n.addDirectInstance(INSTANCE);
    }

    public static final String MSG_ALTERNATE = "alt";

    @Listener(channel=MSG_ALTERNATE, side=Side.SERVER)
    public void alternate(TileMetalFormer tile, int dir, Future<TileMetalFormer.Mode> fut) {
        tile.cycleMode(dir);
        fut.sendResult(tile.mode);
    }

}
