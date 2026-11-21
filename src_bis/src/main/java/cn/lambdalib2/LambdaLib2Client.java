package cn.lambdalib2;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.ClientDisconnectionFromServerEvent;
import cn.lambdalib2.event.forge.TickEvent;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessageClient;
import cn.lambdalib2.util.GameTimer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * Client half of {@link LambdaLib2}. Called first in AcademyCraftClient#onInitializeClient.
 */
public final class LambdaLib2Client {

    private static boolean initialized = false;

    private LambdaLib2Client() {}

    public static void init() {
        if (initialized) return;
        initialized = true;

        NetworkMessageClient.registerReceiver();
        cn.lambdalib2.auxgui.AuxGuiHandler.init();
        cn.lambdalib2.util.ControlOverrider.init();
        // Fixed function lighting / lightmap / fog of the GL emulation
        cn.lambdalib2.render.legacy.LegacyFixedShader.register();

        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                cn.lambdalib2.registry.mc.LL2EntityTypes.PARTICLE, cn.lambdalib2.particle.RenderParticle::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                cn.lambdalib2.registry.mc.LL2EntityTypes.DUMMY, cn.lambdalib2.renderhook.RenderDummy::new);

        // Forge render pass 1 of the legacy entity renderers: after the translucent terrain
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(ctx ->
                cn.lambdalib2.render.mc.LegacyEntityRender.beginFrame());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(
                cn.lambdalib2.render.mc.LegacyEntityRender::renderPass1);

        // FML TickEvent.ClientTickEvent
        ClientTickEvents.START_CLIENT_TICK.register(c ->
                MinecraftForge.EVENT_BUS.post(new TickEvent.ClientTickEvent(TickEvent.Phase.START)));
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            GameTimer.onClientTick();
            MinecraftForge.EVENT_BUS.post(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        });

        // FMLNetworkEvent.ClientDisconnectionFromServerEvent
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            MinecraftForge.EVENT_BUS.post(new ClientDisconnectionFromServerEvent());
            Future.disconnect();
        });
    }
}
