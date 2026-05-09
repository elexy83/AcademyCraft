package cn.academy.energy.impl;

import cn.academy.energy.api.block.IWirelessGenerator;
import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.energy.api.block.IWirelessNode;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;
import net.minecraft.world.World;

import java.util.*;

/**
 * Per-world persistent state for the wireless energy system.
 *
 * Port notes:
 * - Original used IExtendedEntityProperties / WorldSavedData (Forge) equivalents.
 * - Fabric: extend PersistentState and store in the world's PersistentStateManager.
 * - Networks are keyed by the Matrix block position (as string).
 * - Node→network associations rebuilt each time a node is loaded.
 */
public class WiWorldData extends PersistentState {

    private static final String KEY = "academy_wireless";

    private final Map<String, WirelessNet> networks = new HashMap<>();
    /** node blockpos string → network ssid */
    private final Map<String, String> nodeToNet = new HashMap<>();

    public WiWorldData() {}

    // ---- Factory ----

    public static WiWorldData get(World world) {
        if (world instanceof ServerWorld sw) {
            PersistentStateManager manager = sw.getPersistentStateManager();
            return manager.getOrCreate(new Type<>(WiWorldData::new, WiWorldData::fromNbt, null), KEY);
        }
        return new WiWorldData(); // client fallback (shouldn't be called)
    }

    public static WiWorldData getNonCreate(World world) {
        if (world instanceof ServerWorld sw) {
            return sw.getPersistentStateManager().get(
                    new Type<>(WiWorldData::new, WiWorldData::fromNbt, null), KEY);
        }
        return null;
    }

    // ---- Network management ----

    public boolean createNetwork(IWirelessMatrix mat, String ssid, String pwd) {
        if (networks.containsKey(ssid)) return false;
        networks.put(ssid, new WirelessNet(ssid, pwd));
        markDirty();
        return true;
    }

    public WirelessNet getNetwork(IWirelessMatrix mat) {
        // Find by matrix SSID
        if (mat == null) return null;
        String ssid = mat.getSsid();
        return networks.get(ssid);
    }

    public WirelessNet getNetworkForNode(IWirelessNode node) {
        String posKey = posKey(node);
        String ssid = nodeToNet.get(posKey);
        return ssid != null ? networks.get(ssid) : null;
    }

    public void tick() {
        for (WirelessNet net : new ArrayList<>(networks.values())) {
            net.tick();
        }
    }

    public void pushGeneratorEnergy(IWirelessGenerator gen, double amount) {
        // Find which node this generator is connected to and push energy
        // TODO: implement generator → node association
    }

    private static String posKey(IWirelessNode node) {
        return node.getBlockPos2().toShortString();
    }

    // ---- PersistentState NBT ----

    @Override
    public NbtCompound writeNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        // TODO: serialize network topology
        return tag;
    }

    public static WiWorldData fromNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        WiWorldData data = new WiWorldData();
        // TODO: deserialize network topology
        return data;
    }
}
