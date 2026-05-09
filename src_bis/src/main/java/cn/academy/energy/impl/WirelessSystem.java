package cn.academy.energy.impl;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

/**
 * Server-side wireless energy system tick handler.
 *
 * Port notes:
 * - @RegEventHandler + @SubscribeEvent onServerTick → Fabric ServerTickEvents (registered in AcademyCraft).
 * - Forge event-based linkage (CreateNetworkEvent, LinkNodeEvent, etc.) replaced with
 *   direct method calls on WiWorldData. GUIs and item interactions call these directly.
 */
public class WirelessSystem {

    public static final WirelessSystem INSTANCE = new WirelessSystem();
    private WirelessSystem() {}

    public static void register() {
        // Events are registered in AcademyCraft.onInitialize():
        //   ServerTickEvents.END_SERVER_TICK.register(WirelessSystem.INSTANCE::onServerTick);
    }

    public void onServerTick(MinecraftServer server) {
        for (ServerWorld world : server.getWorlds()) {
            WiWorldData data = WiWorldData.getNonCreate(world);
            if (data != null) data.tick();
        }
    }
}
