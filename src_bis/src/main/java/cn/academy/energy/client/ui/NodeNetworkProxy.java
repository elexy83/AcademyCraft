package cn.academy.energy.client.ui;

import cn.academy.block.tileentity.TileNode;
import cn.academy.energy.api.WirelessHelper;
import cn.academy.energy.impl.NodeConn;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * object NodeNetworkProxy of GuiNode.scala (server side of the node GUI).
 */
public final class NodeNetworkProxy {

    public static final NodeNetworkProxy INSTANCE = new NodeNetworkProxy();

    public static final String MSG_RENAME = "rename";
    public static final String MSG_CHANGE_PASS = "repass";
    public static final String MSG_INIT   = "init";
    public static final String MSG_QUERY_LINK = "query_link";

    private NodeNetworkProxy() {}

    /** @StateEventCallback __init(FMLInitializationEvent) */
    public static void init() {
        NetworkS11n.addDirectInstance(INSTANCE);
    }

    @Listener(channel=MSG_RENAME, side=Side.SERVER)
    public void rename(PlayerEntity player, TileNode node, String name) {
        if (player.getName().getString().equals(node.getPlacerName())) {
            node.setNodeName(name);
        }
    }

    @Listener(channel=MSG_CHANGE_PASS, side=Side.SERVER)
    public void changePassword(PlayerEntity player, TileNode node, String name) {
        if (player.getName().getString().equals(node.getPlacerName())) {
            node.setPassword(name);
        }
    }

    @Listener(channel=MSG_QUERY_LINK, side=Side.SERVER)
    public void queryIsLinked(TileNode node, Future<Boolean> future) {
        future.sendResult(WirelessHelper.isNodeLinked(node));
    }

    @Listener(channel=MSG_INIT, side=Side.SERVER)
    public void hInit(TileNode node, Future<Integer> future) {
        NodeConn conn = WirelessHelper.getNodeConn(node);
        future.sendResult(conn.getLoad());
    }

}
