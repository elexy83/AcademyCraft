package cn.academy.energy.impl;

import cn.academy.energy.api.block.IWirelessGenerator;
import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.api.block.IWirelessReceiver;
import cn.academy.energy.api.block.IWirelessUser;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtLong;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;
import net.minecraft.world.World;

import java.util.*;

/**
 * Global wireless network data for a world.
 */
public class WiWorldData extends PersistentState {

    private static final String KEY = "academy_wireless";

    private final Map<String, WirelessNet> networks = new HashMap<>();
    private final Map<BlockPos, String> nodeToNet = new HashMap<>();
    private final Map<BlockPos, BlockPos> deviceToNode = new HashMap<>();

    public WiWorldData() {}

    public static WiWorldData get(World world) {
        if (world instanceof ServerWorld sw) {
            PersistentStateManager manager = sw.getPersistentStateManager();
            WiWorldData data = manager.getOrCreate(new Type<>(WiWorldData::new, WiWorldData::fromNbt, null), KEY);
            data.setWorld(world);
            return data;
        }
        return new WiWorldData();
    }

    public static WiWorldData getNonCreate(World world) {
        if (world instanceof ServerWorld sw) {
            WiWorldData data = sw.getPersistentStateManager().get(new Type<>(WiWorldData::new, WiWorldData::fromNbt, null), KEY);
            if (data != null) data.setWorld(world);
            return data;
        }
        return null;
    }

    private void setWorld(World world) {
        for (WirelessNet net : networks.values()) net.setWorld(world);
    }

    public boolean createNetwork(IWirelessMatrix mat, String ssid, String pwd) {
        if (networks.containsKey(ssid)) return false;
        WirelessNet net = new WirelessNet(ssid, pwd);
        net.setMatrixPos(mat.getBlockPos2());
        networks.put(ssid, net);
        markDirty();
        return true;
    }

    public WirelessNet getNetwork(String ssid) { return networks.get(ssid); }

    public WirelessNet getNetworkForNode(IWirelessNode node) {
        String ssid = nodeToNet.get(node.getBlockPos2());
        return ssid != null ? networks.get(ssid) : null;
    }

    public void linkNodeToNet(IWirelessNode node, String ssid) {
        nodeToNet.put(node.getBlockPos2(), ssid);
        WirelessNet net = networks.get(ssid);
        if (net != null) net.addNode(node, net.getPassword());
        markDirty();
    }

    public void linkDeviceToNode(IWirelessUser device, IWirelessNode node) {
        BlockPos dPos = device.getBlockPos2();
        BlockPos nPos = node.getBlockPos2();
        deviceToNode.put(dPos, nPos);

        WirelessNet net = getNetworkForNode(node);
        if (net != null) {
            if (device instanceof IWirelessGenerator gen) net.getGenerators().computeIfAbsent(nPos, k -> new ArrayList<>()).add(dPos);
            if (device instanceof IWirelessReceiver rec) net.getReceivers().computeIfAbsent(nPos, k -> new ArrayList<>()).add(dPos);
        }
        markDirty();
    }

    public void tick() {
        for (WirelessNet net : new ArrayList<>(networks.values())) net.tick();
    }

    public void pushGeneratorEnergy(IWirelessGenerator gen, double amount) {
        // Logic moved to WirelessNet.tick()
    }

    @Override
    public NbtCompound writeNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        NbtList netList = new NbtList();
        for (WirelessNet net : networks.values()) {
            NbtCompound netTag = new NbtCompound();
            netTag.putString("ssid", net.ssid);
            netTag.putString("pwd", net.getPassword());
            netTag.putDouble("buffer", net.getBuffer());
            
            NbtList nodesTag = new NbtList();
            for (BlockPos pos : net.getNodePositions()) {
                NbtCompound nodeTag = new NbtCompound();
                nodeTag.putLong("pos", pos.asLong());
                
                NbtList gensTag = new NbtList();
                for (BlockPos g : net.getGenerators().getOrDefault(pos, Collections.emptyList())) gensTag.add(NbtLong.of(g.asLong()));
                nodeTag.put("gens", gensTag);

                NbtList recsTag = new NbtList();
                for (BlockPos r : net.getReceivers().getOrDefault(pos, Collections.emptyList())) recsTag.add(NbtLong.of(r.asLong()));
                nodeTag.put("recs", recsTag);
                
                nodesTag.add(nodeTag);
            }
            netTag.put("nodes", nodesTag);
            netList.add(netTag);
        }
        tag.put("networks", netList);
        return tag;
    }

    public static WiWorldData fromNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        WiWorldData data = new WiWorldData();
        NbtList netList = tag.getList("networks", 10);
        for (int i = 0; i < netList.size(); i++) {
            NbtCompound netTag = netList.getCompound(i);
            String ssid = netTag.getString("ssid");
            WirelessNet net = new WirelessNet(ssid, netTag.getString("pwd"));
            net.setBuffer(netTag.getDouble("buffer"));
            
            NbtList nodesTag = netTag.getList("nodes", 10);
            for (int j = 0; j < nodesTag.size(); j++) {
                NbtCompound nodeTag = nodesTag.getCompound(j);
                BlockPos nPos = BlockPos.fromLong(nodeTag.getLong("pos"));
                net.getNodePositions().add(nPos);
                data.nodeToNet.put(nPos, ssid);
                
                NbtList gensTag = nodeTag.getList("gens", 4);
                for (int k = 0; k < gensTag.size(); k++) {
                    BlockPos gPos = BlockPos.fromLong(((NbtLong)gensTag.get(k)).longValue());
                    net.getGenerators().computeIfAbsent(nPos, key -> new ArrayList<>()).add(gPos);
                    data.deviceToNode.put(gPos, nPos);
                }

                NbtList recsTag = nodeTag.getList("recs", 4);
                for (int k = 0; k < recsTag.size(); k++) {
                    BlockPos rPos = BlockPos.fromLong(((NbtLong)recsTag.get(k)).longValue());
                    net.getReceivers().computeIfAbsent(nPos, key -> new ArrayList<>()).add(rPos);
                    data.deviceToNode.put(rPos, nPos);
                }
            }
            data.networks.put(ssid, net);
        }
        return data;
    }
}
