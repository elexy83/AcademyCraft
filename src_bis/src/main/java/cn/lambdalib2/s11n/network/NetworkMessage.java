/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.s11n.network;

import cn.lambdalib2.s11n.network.NetworkS11n.ContextException;
import cn.lambdalib2.s11n.network.NetworkS11n.NetS11nAdaptor;
import cn.lambdalib2.util.Debug;
import cn.lambdalib2.util.ReflectionUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Port of LambdaLib2 {@link NetworkMessage}: fast messaging of objects across network.
 * <p>
 * Use <code>NetworkMessage.sendXXX</code> to send a message to some object.
 * The object is then retrieved using deserialization in receiver side, and all event
 * listeners (methods decorated with {@link Listener} within the object)
 * are invoked with given parameters supplied.
 * <p>
 * Transport: one Fabric payload ({@link NetworkMessagePayload}) carrying the serialized message, registered for
 * both directions. Received messages are processed on the game thread of the receiving side.
 *
 * @author WeAthFolD
 */
public class NetworkMessage {

    private static final Map<ChannelID, List<INetworkListener>> cachedListeners = new ConcurrentHashMap<>();
    private static final Map<Class, ClassDelegate> classDelegates = new HashMap<>();

    static {
        NetworkS11n.addDirect(ClassDelegate.class, new NetS11nAdaptor<ClassDelegate>() {
            @Override
            public void write(ByteBuf buf, ClassDelegate obj) {
                NetworkS11n.serializeWithHint(buf, obj.type, Class.class);
            }

            @Override
            public ClassDelegate read(ByteBuf buf) throws ContextException {
                return staticCaller(NetworkS11n.deserializeWithHint(buf, Class.class));
            }
        });
    }

    /**
     * Creates a delegate object that invokes static method listeners of the given class. It shall be used as
     * the instance of network message.
     */
    public static synchronized ClassDelegate staticCaller(Class<?> type) {
        ClassDelegate ret = classDelegates.get(type);
        if (ret == null) {
            ret = new ClassDelegate(type);
            classDelegates.put(type, ret);
        }
        return ret;
    }

    /**
     * Send the message to the object itself on the fly.
     */
    public static void sendToSelf(Object instance, String channel, Object... params) {
        processMessage(instance, channel, params);
    }

    public static void sendToServer(Object instance, String channel, Object... params) {
        // 1.12 sent through the client channel even when called by the server side, where there were no listeners
        // for these messages: nothing happened
        if (!SideUtils.isClient()) {
            return;
        }
        NetworkMessageClient.sendToServer(new NetworkMessagePayload(encode(instance, channel, params)));
    }

    public static void sendTo(PlayerEntity player, Object instance, String channel, Object... params) {
        ServerPlayNetworking.send((ServerPlayerEntity) player, new NetworkMessagePayload(encode(instance, channel, params)));
    }

    public static void sendToPlayers(ServerPlayerEntity[] players, Object instance, String channel, Object... params) {
        if (players.length == 0) return;
        NetworkMessagePayload msg = new NetworkMessagePayload(encode(instance, channel, params));
        for (ServerPlayerEntity player : players) {
            ServerPlayNetworking.send(player, msg);
        }
    }

    public static void sendToAll(Object instance, String channel, Object... params) {
        MinecraftServer server = SideUtils.getServer();
        if (server == null) return;
        NetworkMessagePayload msg = new NetworkMessagePayload(encode(instance, channel, params));
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(player, msg);
        }
    }

    public static void sendToAllAround(TargetPoint trg, Object instance, String channel, Object... params) {
        MinecraftServer server = SideUtils.getServer();
        if (server == null) return;
        NetworkMessagePayload msg = null;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.getWorld().getRegistryKey().getValue().equals(trg.dimension)) {
                double d4 = trg.x - player.getX();
                double d5 = trg.y - player.getY();
                double d6 = trg.z - player.getZ();

                if (d4 * d4 + d5 * d5 + d6 * d6 < trg.range * trg.range) {
                    if (msg == null) {
                        msg = new NetworkMessagePayload(encode(instance, channel, params));
                    }
                    ServerPlayNetworking.send(player, msg);
                }
            }
        }
    }

    public static void sendToDimension(Identifier dimension, Object instance, String channel, Object... params) {
        MinecraftServer server = SideUtils.getServer();
        if (server == null) return;
        NetworkMessagePayload msg = null;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.getWorld().getRegistryKey().getValue().equals(dimension)) {
                if (msg == null) {
                    msg = new NetworkMessagePayload(encode(instance, channel, params));
                }
                ServerPlayNetworking.send(player, msg);
            }
        }
    }

    // ---

    static final byte MAGIC = 0x3c;

    private static byte[] encode(Object instance, String channel, Object... params) {
        ByteBuf buf = Unpooled.buffer(64);
        ByteBufUtils.writeUTF8String(buf, channel);
        NetworkS11n.serialize(buf, instance, false);
        buf.writeByte(params.length);
        for (Object o : params) {
            buf.writeByte(MAGIC);
            NetworkS11n.serialize(buf, o, true);
        }
        byte[] ret = new byte[buf.readableBytes()];
        buf.readBytes(ret);
        return ret;
    }

    /**
     * Invoked at the receiving side, on the game thread.
     */
    static void handleReceived(byte[] data) {
        ByteBuf buf = Unpooled.wrappedBuffer(data);
        String channel = null;
        Object instance = null;
        Object[] params;
        try {
            channel = ByteBufUtils.readUTF8String(buf);
            instance = NetworkS11n.deserialize(buf);
            params = new Object[buf.readByte()];
            for (int i = 0; i < params.length; ++i) {
                final int ii = i;
                Debug.assert2(buf.readByte() == MAGIC, () -> ("Error during serializing param " + ii));
                params[i] = NetworkS11n.deserialize(buf);
            }
        } catch (ContextException e) {
            Debug.debug("Ignored network message " + instance + ", " + channel + ", reason: " + e.getMessage());
            return;
        } catch (Exception e) {
            throw new RuntimeException("Error deserializing network message " + channel + "@" + instance, e);
        }
        processMessage(instance, channel, params);
    }

    private static ChannelID id(Class c, String channel, Side side) {
        return new ChannelID(c, channel, side);
    }

    /**
     * Invoked at callee side. Send the message to the instance.
     */
    private static void processMessage(Object instance, String channel, Object... params) {
        if (instance instanceof IMessageDelegate) {
            ((IMessageDelegate) instance).onMessage(channel, params);
        }

        Side side = SideUtils.getRuntimeSide();
        List<INetworkListener> listeners = getListeners(instance, channel, side);
        for (INetworkListener m : listeners) {
            invokeListener(m, channel, instance, params);
        }
    }

    private static void invokeListener(INetworkListener m, String channel, Object instance, Object... params) {
        // Check parameter size
        final int paramc = m.getParameterCount();
        if (paramc > params.length) {
            throw new RuntimeException("Too few arguments in event " + eventSignature(instance, channel)
                    + " for event listener [" + m + "]. Expected at least " + paramc + " arguments");
        } else {
            Object[] paramsArg;
            if (paramc == params.length || paramc == -1) {
                paramsArg = params;
            } else {
                paramsArg = Arrays.copyOf(params, paramc);
            }

            try {
                m.invoke(instance, paramsArg);
            } catch (IllegalArgumentException e) {
                Debug.error("Illegal argument for event listener " + m, e);
            } catch (Exception e) {
                Debug.error("Error during network message.", e);
            }
        }
    }

    private static String eventSignature(Object instance, String channel) {
        return (instance == null ? "null" : instance.getClass().getName()) + "#" + channel;
    }

    private static List<INetworkListener> getListeners(Object instance, String channel, Side side) {
        final Class type = instance.getClass();
        final ChannelID cid = id(type, channel, side);

        List<INetworkListener> result = cachedListeners.get(cid);
        if (result == null) {
            result = new ArrayList<>();
            buildCache(cid, result);

            cachedListeners.put(cid, result);
        }
        return result;
    }

    private static boolean matches(ChannelID cid, Method m) {
        Listener anno = m.getAnnotation(Listener.class);

        if (anno == null || !anno.channel().equals(cid.channel)) {
            return false;
        } else {
            for (Side s : anno.side()) {
                if (s == cid.side) {
                    return true;
                }
            }
            return false;
        }
    }

    private static void buildCache(ChannelID cid, List<INetworkListener> out) {
        out.addAll(ReflectionUtils.getAccessibleMethods(cid.c)
                .stream()
                .filter(m -> matches(cid, m))
                .map(NetworkMessage::methodListener)
                .collect(Collectors.toList()));
    }

    private static INetworkListener methodListener(Method m) {
        return new INetworkListener() {

            final BitSet nullUnchecked = new BitSet();

            {
                Parameter[] pars = m.getParameters();
                for (int i = 0; i < m.getParameterCount(); ++i) {
                    if (pars[i].isAnnotationPresent(NullablePar.class)) {
                        nullUnchecked.set(i);
                    }
                }
            }

            @Override
            public void invoke(Object instance, Object... args) throws Exception {
                for (int i = 0; i < args.length; ++i) { // Null check
                    if (!nullUnchecked.get(i)) {
                        if (args[i] == null) {
                            return;
                        }
                    }
                }
                m.invoke(instance, args);
            }

            @Override
            public int getParameterCount() {
                return m.getParameterCount();
            }

            @Override
            public String toString() {
                return m.toString();
            }
        };
    }

    /**
     * Annotates on network message listener methods. The method can contain arbitary parameters. The serialized
     * parameters should be able to be passed into the method, or it results in an exception.
     */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface Listener {
        /**
         * @return The channel that this method listens
         */
        String channel();

        /**
         * @return The side(s) that this listener receives event
         */
        Side[] side();
    }

    /**
     * Network handlers objects with this interface will have {@link #onMessage(String, Object...)} invoked every time
     * a message is handled.
     */
    public interface IMessageDelegate {

        void onMessage(String channel, Object... args);

    }

    /**
     * Indicate that this parameter can be transformed & deserialized as null.
     */
    @Target(ElementType.PARAMETER)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface NullablePar {
    }

    public interface INetworkListener {
        void invoke(Object instance, Object... args) throws Exception;

        /**
         * Get the parameter limit of this listener. If return -1 there is no limit.
         */
        default int getParameterCount() {
            return -1;
        }
    }

    private static class ChannelID {
        public final Class c;
        public final String channel;
        public final Side side;

        public ChannelID(Class _c, String _channel, Side _side) {
            c = _c;
            channel = _channel;
            side = _side;
        }

        @Override
        public int hashCode() {
            return c.hashCode() ^ channel.hashCode() ^ side.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            if (other instanceof ChannelID) {
                ChannelID chn = ((ChannelID) other);
                return chn.c == c && channel.equals(chn.channel) && side == chn.side;
            }
            return false;
        }
    }

    @NetworkS11nType
    public static class ClassDelegate implements IMessageDelegate {

        final Class type;
        final Map<ChannelID, List<INetworkListener>> cache = new ConcurrentHashMap<>();

        ClassDelegate(Class<?> _type) {
            type = _type;
        }

        private List<INetworkListener> load(ChannelID key) {
            ArrayList<INetworkListener> ret = new ArrayList<>();

            for (Method m : type.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers()) && matches(key, m)) {
                    m.setAccessible(true);
                    ret.add(methodListener(m));
                }
            }

            return ret;
        }

        @Override
        public void onMessage(String channel, Object... params) {
            Side side = SideUtils.getRuntimeSide();
            ChannelID id = id(type, channel, side);

            for (INetworkListener listener : cache.computeIfAbsent(id, this::load)) {
                invokeListener(listener, id.channel, null, params);
            }
        }
    }

}
