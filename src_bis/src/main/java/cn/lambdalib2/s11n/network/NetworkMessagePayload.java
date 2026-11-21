package cn.lambdalib2.s11n.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * The single Fabric payload that carries every {@link NetworkMessage} (replaces LambdaLib2's SimpleNetworkWrapper channel).
 */
public record NetworkMessagePayload(byte[] data) implements CustomPayload {

    public static final CustomPayload.Id<NetworkMessagePayload> ID =
            new CustomPayload.Id<>(Identifier.of("lambdalib2", "msg"));

    public static final PacketCodec<RegistryByteBuf, NetworkMessagePayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeByteArray(value.data),
            buf -> new NetworkMessagePayload(buf.readByteArray()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    /** Called on the game thread of the receiving side. */
    public void handle() {
        NetworkMessage.handleReceived(data);
    }
}
