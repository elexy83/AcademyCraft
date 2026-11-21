package cn.academy.core.client.ui;

import cn.academy.core.client.ui.WirelessData.MatrixData;
import cn.academy.core.client.ui.WirelessData.NodeData;
import cn.academy.core.client.ui.WirelessData.NodeResult;
import cn.academy.core.client.ui.WirelessData.UserResult;
import cn.academy.energy.api.WirelessHelper;
import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.api.block.IWirelessTile;
import cn.academy.energy.api.block.IWirelessUser;
import cn.academy.energy.impl.NodeConn;
import cn.academy.energy.impl.WirelessNet;
import cn.academy.event.energy.LinkNodeEvent;
import cn.academy.event.energy.LinkUserEvent;
import cn.academy.event.energy.UnlinkNodeEvent;
import cn.academy.event.energy.UnlinkUserEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.util.Side;
import net.minecraft.block.entity.BlockEntity;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import static cn.academy.core.client.ui.WirelessPage.*;

/**
 * object WirelessNetDelegate of TechUI.scala (server side of the wireless pages).
 */
public final class WirelessNetDelegate {

    public static final WirelessNetDelegate INSTANCE = new WirelessNetDelegate();

    private WirelessNetDelegate() {}

    /** @StateEventCallback __init(FMLInitializationEvent) */
    public static void init() {
        NetworkS11n.addDirectInstance(INSTANCE);
    }

    @Listener(channel=MSG_FIND_NODES, side=Side.SERVER)
    private void hFindNodes(BlockEntity user, Future<UserResult> fut) {
        NodeConn linked = WirelessHelper.getNodeConn((IWirelessUser) user);

        List<NodeConn> nodes = WirelessHelper.getNodesInRange(user.getWorld(), user.getPos()).stream()
            .map(WirelessHelper::getNodeConn)
            .filter(c -> !(linked != null && linked.equals(c)))
            .collect(Collectors.toList());

        UserResult data = new UserResult();

        data.linked = linked == null ? null : cvt(linked);
        data.avail = nodes.stream().map(WirelessNetDelegate::cvt).toArray(NodeData[]::new);

        fut.sendResult(data);
    }

    private static NodeData cvt(NodeConn conn) {
        BlockEntity tile = (BlockEntity) conn.getNode();
        NodeData ret = new NodeData();
        ret.x = tile.getPos().getX();
        ret.y = tile.getPos().getY();
        ret.z = tile.getPos().getZ();
        ret.encrypted = !((IWirelessNode) tile).getPassword().isEmpty();
        return ret;
    }

    @Listener(channel=MSG_FIND_NETWORKS, side=Side.SERVER)
    private void hFindNetworks(BlockEntity node, Future<NodeResult> fut) {
        WirelessNet linked = WirelessHelper.getWirelessNet((IWirelessNode) node);

        Collection<WirelessNet> networks = WirelessHelper.getNetInRange(node.getWorld(),
            node.getPos().getX(), node.getPos().getY(), node.getPos().getZ(),
            ((IWirelessNode) node).getRange(), 20)
            .stream()
            .filter(n -> !(linked != null && linked.equals(n)))
            .collect(Collectors.toList());

        NodeResult data = new NodeResult();

        data.linked = linked == null ? null : cvt(linked);
        data.avail = networks.stream().map(WirelessNetDelegate::cvt).toArray(MatrixData[]::new);

        fut.sendResult(data);
    }

    private static MatrixData cvt(WirelessNet net) {
        BlockEntity mat = (BlockEntity) net.getMatrix();
        MatrixData ret = new MatrixData();

        ret.x = mat.getPos().getX();
        ret.y = mat.getPos().getY();
        ret.z = mat.getPos().getZ();
        ret.ssid = net.getSSID();
        ret.encrypted = !net.getPassword().isEmpty();

        return ret;
    }

    @Listener(channel=MSG_USER_CONNECT, side=Side.SERVER)
    private void hUserConnect(BlockEntity user,
                              BlockEntity target,
                              String password,
                              Future<Boolean> fut) {
        LinkUserEvent evt = new LinkUserEvent((IWirelessTile) user, (IWirelessNode) target, password);
        boolean result = !MinecraftForge.EVENT_BUS.post(evt);

        fut.sendResult(result);
    }

    @Listener(channel=MSG_USER_DISCONNECT, side=Side.SERVER)
    private void hUserDisconnect(BlockEntity user, Future<Boolean> fut) {
        UnlinkUserEvent evt = new UnlinkUserEvent((IWirelessTile) user);
        boolean result = !MinecraftForge.EVENT_BUS.post(evt);

        fut.sendResult(result);
    }

    @Listener(channel=MSG_NODE_CONNECT, side=Side.SERVER)
    private void hNodeConnect(BlockEntity node, BlockEntity mat, String pwd, Future<Boolean> fut) {
        boolean result = !MinecraftForge.EVENT_BUS.post(new LinkNodeEvent((IWirelessNode) node, (IWirelessMatrix) mat, pwd));
        fut.sendResult(result);
    }

    @Listener(channel=MSG_NODE_DISCONNECT, side=Side.SERVER)
    private void hNodeDisconnect(BlockEntity node, Future<Boolean> fut) {
        MinecraftForge.EVENT_BUS.post(new UnlinkNodeEvent((IWirelessNode) node));
        fut.sendResult(true);
    }

}
