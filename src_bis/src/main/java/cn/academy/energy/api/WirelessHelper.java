package cn.academy.energy.api;

import cn.academy.energy.api.block.IWirelessGenerator;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.impl.WiWorldData;
import cn.academy.energy.impl.WirelessNet;
import net.minecraft.block.entity.BlockEntity;

/**
 * Utility API for the wireless energy system.
 */
public final class WirelessHelper {
    private WirelessHelper() {}

    /** @return The WirelessNet that this node belongs to, or null. */
    public static WirelessNet getWirelessNet(IWirelessNode node) {
        BlockEntity be = node.asBlockEntity();
        if (be == null || be.getWorld() == null) return null;
        WiWorldData data = WiWorldData.getNonCreate(be.getWorld());
        if (data == null) return null;
        return data.getNetworkForNode(node);
    }

    /** Push energy from a generator into its connected node. */
    public static void pushEnergy(IWirelessGenerator gen, double amount) {
        BlockEntity be = gen.asBlockEntity();
        if (be == null || be.getWorld() == null) return;
        WiWorldData data = WiWorldData.get(be.getWorld());
        data.pushGeneratorEnergy(gen, amount);
    }

    /** Link a wireless device (generator/receiver) to a node. */
    public static void linkDeviceToNode(cn.academy.energy.api.block.IWirelessUser device, IWirelessNode node) {
        BlockEntity be = device.asBlockEntity();
        if (be == null || be.getWorld() == null) return;
        WiWorldData data = WiWorldData.get(be.getWorld());
        data.linkDeviceToNode(device, node);
    }
}
