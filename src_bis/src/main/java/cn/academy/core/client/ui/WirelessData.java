package cn.academy.core.client.ui;

import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.energy.api.block.IWirelessNode;
import cn.lambdalib2.s11n.SerializeIncluded;
import cn.lambdalib2.s11n.SerializeNullable;
import cn.lambdalib2.s11n.SerializeStrategy;
import cn.lambdalib2.s11n.SerializeStrategy.ExposeStrategy;
import cn.lambdalib2.s11n.network.NetworkS11nType;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Network data classes of TechUI.scala (UserResult, NodeResult, MatrixData, NodeData).
 */
final class WirelessData {

    private WirelessData() {}

    @NetworkS11nType
    static class UserResult {
        @SerializeIncluded
        @SerializeNullable
        NodeData linked = null;
        @SerializeIncluded
        NodeData[] avail = null;
    }

    @NetworkS11nType
    static class NodeResult {
        @SerializeIncluded
        @SerializeNullable
        MatrixData linked = null;
        @SerializeIncluded
        MatrixData[] avail = null;
    }

    @NetworkS11nType
    @SerializeStrategy(strategy=ExposeStrategy.ALL)
    static class MatrixData {
        int x = 0;
        int y = 0;
        int z = 0;
        String ssid = null;
        boolean encrypted = false;

        /** @return the matrix, or null (None) */
        IWirelessMatrix tile(World world) {
            BlockEntity tile = world.getBlockEntity(new BlockPos(x, y, z));
            return tile instanceof IWirelessMatrix ? (IWirelessMatrix) tile : null;
        }
    }

    @NetworkS11nType
    @SerializeStrategy(strategy=ExposeStrategy.ALL)
    static class NodeData {
        int x = 0;
        int y = 0;
        int z = 0;
        boolean encrypted = false;

        /** @return the node, or null (None) */
        IWirelessNode tile(World world) {
            BlockEntity tile = world.getBlockEntity(new BlockPos(x, y, z));
            return tile instanceof IWirelessNode ? (IWirelessNode) tile : null;
        }
    }

}
