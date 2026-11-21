package cn.lambdalib2.s11n.network;

import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkMessage.NullablePar;
import cn.lambdalib2.s11n.network.NetworkS11n.ContextException;
import cn.lambdalib2.s11n.network.NetworkS11n.NetS11nAdaptor;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Port of LambdaLib2 Future: a value that is computed on the other side and sent back.
 */
public class Future<T> {

    int increm;
    Consumer<T> callback; // Valid only on creation side
    PlayerEntity creator; // Valid only if created in client

    /** Called by LambdaLib2 init. */
    public static void init() {
        NetworkS11n.addDirect(Future.class, new S11nHandler());
        NetworkS11n.register(FutureManager.class);
    }

    public static <T> Future<T> create(Consumer<T> callback) {
        return FutureManager.instance.create(callback);
    }

    public void sendResult(T value) {
        FutureManager.instance.sendResult(this, value);
    }

    Side getSide() {
        return creator == null ? Side.SERVER : Side.CLIENT;
    }

    /** Clears pending futures of the current side (called on disconnect). */
    public static void disconnect() {
        FutureManager.instance.threadContext.get().waitingFutures.clear();
    }

    @NetworkS11nType
    enum FutureManager {
        instance;

        private static final String MSG_RESULT = "result";

        final ThreadLocal<FutureContext> threadContext = ThreadLocal.withInitial(FutureContext::new);

        <T> Future<T> create(Consumer<T> callback) {
            FutureContext ctx = threadContext.get();

            ++ctx.increm;

            Future<T> fut = new Future<>();
            fut.increm = ctx.increm;
            fut.callback = callback;
            fut.creator = SideUtils.getThePlayer(); // null if in server, thePlayer if in client

            ctx.waitingFutures.put(ctx.increm, fut);

            return fut;
        }

        <T> void sendResult(Future<T> fut, T value) {
            if (fut.getSide() == SideUtils.getRuntimeSide()) {
                throw new IllegalStateException("Trying to sendResult in creation side of Future");
            }

            if (SideUtils.isClient()) {
                NetworkMessage.sendToServer(instance, MSG_RESULT, fut.increm, value);
            } else {
                NetworkMessage.sendTo(fut.creator, instance, MSG_RESULT, fut.increm, value);
            }
        }

        @Listener(channel = MSG_RESULT, side = {Side.CLIENT, Side.SERVER})
        @SuppressWarnings("unchecked")
        private <T> void hReceiveResult(int increm, @NullablePar T value) {
            FutureContext ctx = threadContext.get();
            Future future = ctx.waitingFutures.get(increm);
            if (future != null) {
                future.callback.accept(value);
                ctx.waitingFutures.remove(future.increm);
            }
        }
    }

    static class S11nHandler implements NetS11nAdaptor<Future> {

        @Override
        public void write(ByteBuf buf, Future obj) {
            buf.writeInt(obj.increm);
            NetworkS11n.serialize(buf, obj.creator, true);
        }

        @Override
        public Future read(ByteBuf buf) throws ContextException {
            int increm = buf.readInt();
            PlayerEntity player = NetworkS11n.deserialize(buf);

            Future ret = new Future();
            ret.increm = increm;
            ret.creator = player;

            return ret;
        }
    }

    static class FutureContext {
        int increm;
        Map<Integer, Future> waitingFutures = new HashMap<>();
    }

}
