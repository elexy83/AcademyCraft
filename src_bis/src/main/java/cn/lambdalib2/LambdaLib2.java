package cn.lambdalib2;

import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.PlayerEvent;
import cn.lambdalib2.event.forge.TickEvent;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessagePayload;
import cn.lambdalib2.util.SideUtils;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Fabric port of the LambdaLib2 core: sets up the network channel and forwards the Fabric / vanilla callbacks
 * to the Forge-style {@link MinecraftForge#EVENT_BUS}.
 * <p>
 * Must be initialized before AcademyCraft registers anything (called first in AcademyCraft#onInitialize).
 */
public final class LambdaLib2 {

    public static final Logger log = LogManager.getLogger("LambdaLib2");

    private static boolean initialized = false;

    private LambdaLib2() {}

    public static Logger getLogger() {
        return log;
    }

    public static void init() {
        if (initialized) return;
        initialized = true;

        // Network channel (one payload for both directions)
        PayloadTypeRegistry.playC2S().register(NetworkMessagePayload.ID, NetworkMessagePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NetworkMessagePayload.ID, NetworkMessagePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(NetworkMessagePayload.ID, (payload, context) -> payload.handle());

        Future.init();

        cn.lambdalib2.registry.mc.LL2EntityTypes.register();

        // Server instance tracking
        ServerLifecycleEvents.SERVER_STARTING.register(SideUtils::setServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> SideUtils.setServer(null));

        // FML TickEvent.ServerTickEvent
        ServerTickEvents.START_SERVER_TICK.register(s ->
                MinecraftForge.EVENT_BUS.post(new TickEvent.ServerTickEvent(TickEvent.Phase.START)));
        ServerTickEvents.END_SERVER_TICK.register(s ->
                MinecraftForge.EVENT_BUS.post(new TickEvent.ServerTickEvent(TickEvent.Phase.END)));

        // FML PlayerLoggedIn/Out
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(handler.player));
            Future.disconnect();
        });

        // Forge PlayerEvent.Clone
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) ->
                EntityData.onPlayerClone(oldPlayer, newPlayer));

        // Forge PlayerWakeUpEvent: posted by PlayerEntityMixin (wakeUp)

        MinecraftForge.EVENT_BUS.register(EntityData.EventListener.instance);

        // LambdaLib2's own DataParts (DummyRenderData is client only, see LambdaLib2Client)
        cn.lambdalib2.datapart.RegDataPart.Impl.register(cn.lambdalib2.datapart.PlayerDataTag.class);
    }
}
