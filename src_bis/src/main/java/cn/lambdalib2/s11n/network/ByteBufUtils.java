package cn.lambdalib2.s11n.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;

import java.nio.charset.StandardCharsets;

/**
 * Port of the parts of Forge's ByteBufUtils used by LambdaLib2.
 */
public final class ByteBufUtils {

    private ByteBufUtils() {}

    public static void writeVarInt(ByteBuf to, int toWrite) {
        while ((toWrite & -128) != 0) {
            to.writeByte(toWrite & 127 | 128);
            toWrite >>>= 7;
        }
        to.writeByte(toWrite);
    }

    public static int readVarInt(ByteBuf buf) {
        int i = 0;
        int j = 0;
        byte b0;
        do {
            b0 = buf.readByte();
            i |= (b0 & 127) << j++ * 7;
            if (j > 5) {
                throw new RuntimeException("VarInt too big");
            }
        } while ((b0 & 128) == 128);
        return i;
    }

    public static void writeUTF8String(ByteBuf to, String string) {
        byte[] utf8Bytes = string.getBytes(StandardCharsets.UTF_8);
        writeVarInt(to, utf8Bytes.length);
        to.writeBytes(utf8Bytes);
    }

    public static String readUTF8String(ByteBuf from) {
        int len = readVarInt(from);
        String str = from.toString(from.readerIndex(), len, StandardCharsets.UTF_8);
        from.readerIndex(from.readerIndex() + len);
        return str;
    }

    public static void writeTag(ByteBuf to, NbtCompound tag) {
        new PacketByteBuf(to).writeNbt(tag);
    }

    public static NbtCompound readTag(ByteBuf from) {
        return new PacketByteBuf(from).readNbt();
    }
}
