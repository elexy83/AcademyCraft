package cn.lambdalib2.s11n.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Client half of {@link NetworkMessage}. Only loaded in a client environment.
 */
public final class NetworkMessageClient {

    private NetworkMessageClient() {}

    static void sendToServer(NetworkMessagePayload payload) {
        ClientPlayNetworking.send(payload);
    }

    /** Registers the client side receiver. Called from LambdaLib2Client. */
    public static void registerReceiver() {
        ClientPlayNetworking.registerGlobalReceiver(NetworkMessagePayload.ID, (payload, context) -> payload.handle());
    }
}
