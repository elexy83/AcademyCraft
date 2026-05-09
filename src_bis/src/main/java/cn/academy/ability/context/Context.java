package cn.academy.ability.context;

import cn.academy.ability.Skill;
import cn.academy.network.NetworkManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

import java.util.List;

/**
 * Represents an active ability execution context, bound to a player.
 *
 * When activated via {@link ContextManager#activate(Context)}, a mirroring context is
 * created on the server (and nearby clients). Messages can flow between sides via
 * sendToServer/sendToClient/etc.
 *
 * Port notes (IMPORTANT - LambdaLib2 NetworkMessage is gone):
 * -----------------------------------------------------------
 * Original relied on LambdaLib2 NetworkMessage with @Listener annotation.
 * The new system uses explicit method dispatch instead:
 *
 *   1. Messages are string channels with an NBT-encoded payload.
 *   2. Each Context subclass registers its own listener methods via
 *      overriding onMessage(String channel, Object... args) OR
 *      by providing a MessageDispatcher via registerListeners().
 *   3. ContextManager serializes/deserializes the context class (by a
 *      registered string ID) and routes incoming packets to the right instance.
 *
 * Key change: @Listener annotations no longer work.
 * Instead, override onMessage() and dispatch manually, OR use the
 * helper method listen(channel, handler) inside initListeners().
 *
 * Context subclass example:
 * <pre>
 * {@code
 * public class SkillFooContext extends Context<SkillFoo> {
 *     public SkillFooContext(PlayerEntity player, SkillFoo skill) { super(player, skill); }
 *
 *     @Override protected void initListeners() {
 *         listen(MSG_KEYDOWN, (args) -> { ... }); // server-side handler
 *     }
 * }
 * }
 * </pre>
 *
 * - Minecraft.getMinecraft() → MinecraftClient.getInstance()
 * - world.isRemote → !world.isClient (reversed in Fabric/1.16+)
 * - EntityPlayer → PlayerEntity
 */
public abstract class Context<TSkill extends Skill> {

    public static final boolean DEBUG_MSG = false;

    // Built-in channel constants
    public static final String MSG_TERMINATED = "i_term";
    public static final String MSG_MADEALIVE  = "i_alive";
    public static final String MSG_TICK       = "i_tick";
    public static final String MSG_KEYDOWN    = "keydown";
    public static final String MSG_KEYTICK    = "keytick";
    public static final String MSG_KEYUP      = "keyup";
    public static final String MSG_KEYABORT   = "keyabort";

    public enum Status { CONSTRUCTED, ALIVE, TERMINATED }

    public final PlayerEntity player;
    public final TSkill skill;

    Status status = Status.CONSTRUCTED;
    int serverID = -1;

    /** Listener map: channel → handler */
    private final java.util.Map<String, java.util.List<MessageHandler>> listeners = new java.util.HashMap<>();

    public Context(PlayerEntity player, TSkill skill) {
        this.player = player;
        this.skill = skill;
        initListeners();
    }

    /**
     * Override this to register message listeners via listen().
     * Called once from the constructor.
     */
    protected void initListeners() {}

    protected void listen(String channel, MessageHandler handler) {
        listeners.computeIfAbsent(channel, k -> new java.util.ArrayList<>()).add(handler);
    }

    /** Called by ContextManager when a message arrives for this context. */
    public final void receiveMessage(String channel, Object... args) {
        if (DEBUG_MSG)
            cn.academy.AcademyCraft.LOGGER.info("[CTX]{} recv: {}", getClass().getSimpleName(), channel);
        List<MessageHandler> handlers = listeners.get(channel);
        if (handlers != null)
            for (MessageHandler h : handlers)
                h.handle(args);
    }

    // ---- Messaging API ----

    public void sendToServer(String channel, Object... args) {
        ContextManager.instance.mToServer(this, channel, args);
    }

    public void sendToClient(String channel, Object... args) {
        ContextManager.instance.mToClient(this, channel, args);
    }

    public void sendToLocal(String channel, Object... args) {
        ContextManager.instance.mToLocal(this, channel, args);
    }

    public void sendToExceptLocal(String channel, Object... args) {
        ContextManager.instance.mToExceptLocal(this, channel, args);
    }

    public void sendToSelf(String channel, Object... args) {
        ContextManager.instance.mToSelf(this, channel, args);
    }

    // ---- Lifetime ----

    public Status getStatus() { return status; }

    public void terminate() {
        ContextManager.instance.terminate(this);
    }

    // ---- Helpers ----

    /** @return true if this is the logical client side (world.isClient). */
    public boolean isRemote() {
        return player.getWorld().isClient;
    }

    @Environment(EnvType.CLIENT)
    public boolean isLocal() {
        if (!isRemote()) return false;
        return net.minecraft.client.MinecraftClient.getInstance().player == player;
    }

    public double getRange() { return 50.0; }

    @Environment(EnvType.CLIENT)
    protected ClientRuntime clientRuntime() {
        return ClientRuntime.instance();
    }

    protected World world() {
        return player.getWorld();
    }

    // ---- Inner types ----

    @FunctionalInterface
    public interface MessageHandler {
        void handle(Object... args);
    }

}
