package cn.lambdalib2.multiblock;

import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Port of LambdaLib2 MsgBlockMulti (sync request of a multi block info from the client, and its answer),
 * on top of NetworkMessage.
 */
public final class MsgBlockMulti {

    private static final String MSG_REQ = "req", MSG_SYNC = "sync";

    private MsgBlockMulti() {}

    static void sendRequest(InfoBlockMulti ibm) {
        BlockEntity te = ibm.te;
        NetworkMessage.sendToServer(NetworkMessage.staticCaller(MsgBlockMulti.class), MSG_REQ,
                cn.lambdalib2.util.SideUtils.getThePlayer(), te.getPos());
    }

    // ReqHandler
    @Listener(channel = MSG_REQ, side = Side.SERVER)
    private static void hRequest(ServerPlayerEntity player, BlockPos pos) {
        BlockEntity te = player.getWorld().getBlockEntity(pos);
        if (te instanceof IMultiTile) {
            InfoBlockMulti i = ((IMultiTile) te).getBlockInfo();
            if (i != null) {
                NetworkMessage.sendTo(player, NetworkMessage.staticCaller(MsgBlockMulti.class), MSG_SYNC,
                        pos, (byte) i.dir.ordinal(), (byte) i.subID);
            }
        }
    }

    // Handler
    @Listener(channel = MSG_SYNC, side = Side.CLIENT)
    private static void hSync(BlockPos pos, Byte dir, Byte s) {
        World world = cn.lambdalib2.util.SideUtils.getThePlayer().getWorld();
        BlockEntity te = world.getBlockEntity(pos);
        if (!(te instanceof IMultiTile))
            return;
        InfoBlockMulti info = ((IMultiTile) te).getBlockInfo();
        if (info != null) {
            info.dir = net.minecraft.util.math.Direction.values()[dir];
            info.subID = s;
            info.setLoaded();
        }
    }
}
