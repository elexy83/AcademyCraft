package cn.academy.ability.context;

import cn.academy.ability.Skill;
import cn.academy.network.NetworkManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * Manages active Contexts and routes messages between client/server sides.
 *
 * Port notes (LambdaLib2 removal):
 * --------------------------------
 * LambdaLib2 NetworkMessage automatically found and invoked @Listener methods
 * via reflection. This replacement uses:
 *   1. A registry of Context types (string ID → BiFunction constructor).
 *   2. Active contexts tracked per player / server ID.
 *   3. Fabric networking (ServerPlayNetworking/ClientPlayNetworking) for packets.
 *
 * Context type registry:
 *   Call ContextManager.instance.registerContextType(id, ctor) once during mod init.
 *   The id should be a fully qualified class name or a mod-namespaced string.
 *
 * Message flow (client pressing a key):
 *   1. Client creates context, calls activate(context).
 *   2. ContextManager sends ContextActivatePayload to server.
 *   3. Server creates matching context instance, assigns serverID.
 *   4. ServerID sent back to client (ContextActivatedPayload).
 *   5. Messages via sendToServer/sendToClient travel as ContextMessagePayload.
 *
 * Message flow (server-initiated terminate):
 *   1. Server calls terminate(context).
 *   2. ContextTerminatePayload sent to client.
 *   3. Client context status set to TERMINATED.
 */
public class ContextManager {

    public static final ContextManager instance = new ContextManager();

    /** Registry: typeId → constructor(player, skill) */
    private final Map<String, BiFunction<PlayerEntity, Skill, Context<?>>> typeRegistry = new HashMap<>();

    /** Server-side: serverID → active context */
    private final Map<Integer, Context<?>> serverContexts = new ConcurrentHashMap<>();
    private int nextServerID = 1;

    /** Client-side: serverID → active context */
    @Environment(EnvType.CLIENT)
    private Map<Integer, Context<?>> clientContexts;

    private ContextManager() {}

    @Environment(EnvType.CLIENT)
    private Map<Integer, Context<?>> getClientContexts() {
        if (clientContexts == null) clientContexts = new ConcurrentHashMap<>();
        return clientContexts;
    }

    // ---- Type registry ----

    public <S extends Skill, C extends Context<S>> void registerContextType(
            String typeId, BiFunction<PlayerEntity, S, C> ctor) {
        typeRegistry.put(typeId, (BiFunction<PlayerEntity, Skill, Context<?>>) (BiFunction<?, ?, ?>) ctor);
    }

    public String getTypeId(Class<? extends Context<?>> cls) {
        return cls.getName(); // default: FQCN
    }

    // ---- Activation (client-side) ----

    @Environment(EnvType.CLIENT)
    public void activate(Context<?> context) {
        context.status = Context.Status.ALIVE;
        // No serverID yet — will be set when server responds
        // Send activation packet to server
        String typeId = getTypeId((Class<? extends Context<?>>) context.getClass());
        if (NetworkManager.clientSender != null) {
            NetworkManager.clientSender.sendContextActivate(typeId, context.skill);
        }
        getClientContexts().put(-1, context); // temporary; updated when server confirms
    }

    // ---- Server-side: create context from client packet ----

    public Context<?> createAndActivateOnServer(ServerPlayerEntity player, String typeId, Skill skill) {
        BiFunction<PlayerEntity, Skill, Context<?>> ctor = typeRegistry.get(typeId);
        if (ctor == null) {
            cn.academy.AcademyCraft.LOGGER.warn("Unknown context type: {}", typeId);
            return null;
        }
        Context<?> context = ctor.apply(player, skill);
        int id = nextServerID++;
        context.serverID = id;
        context.status = Context.Status.ALIVE;
        serverContexts.put(id, context);
        context.sendToSelf(Context.MSG_MADEALIVE);
        return context;
    }

    // ---- Termination ----

    public void terminate(Context<?> context) {
        if (context.status == Context.Status.TERMINATED) return;
        context.status = Context.Status.TERMINATED;
        if (!context.isRemote()) {
            // Server: notify client, clean up
            serverContexts.remove(context.serverID);
            NetworkManager.sendContextTerminate(context.player instanceof ServerPlayerEntity
                    ? (ServerPlayerEntity) context.player : null, context.serverID);
            context.receiveMessage(Context.MSG_TERMINATED);
        } else {
            // Client: clean up
            getClientContexts().remove(context.serverID);
            context.receiveMessage(Context.MSG_TERMINATED);
        }
    }

    public void mToServer(Context<?> ctx, String channel, Object[] args) {
        if (ctx.isRemote()) {
            // Client → Server packet
            if (NetworkManager.clientSender != null) {
                NetworkManager.clientSender.sendContextMessage(ctx.serverID, channel, args);
            }
        } else {
            // Already on server: just deliver locally
            ctx.receiveMessage(channel, args);
        }
    }

    public void mToClient(Context<?> ctx, String channel, Object[] args) {
        if (!ctx.isRemote()) {
            // Server → Client packet
            cn.academy.network.NetworkManager.sendContextMessage(
                ctx.player instanceof ServerPlayerEntity ? (ServerPlayerEntity) ctx.player : null,
                ctx.serverID, channel, args);
        } else {
            ctx.receiveMessage(channel, args);
        }
    }

    public void mToSelf(Context<?> ctx, String channel, Object[] args) {
        ctx.receiveMessage(channel, args);
    }

    public void mToLocal(Context<?> ctx, String channel, Object[] args) {
        if (!ctx.isRemote()) {
            // Server: send to the owner client only
            cn.academy.network.NetworkManager.sendContextMessage(
                ctx.player instanceof ServerPlayerEntity ? (ServerPlayerEntity) ctx.player : null,
                ctx.serverID, channel, args);
        } else if (ctx.isLocal()) {
            ctx.receiveMessage(channel, args);
        }
    }

    public void mToExceptLocal(Context<?> ctx, String channel, Object[] args) {
        if (!ctx.isRemote()) {
            // Broadcast to clients near player, but not the owning client
            cn.academy.network.NetworkManager.sendContextMessageExceptOwner(ctx.serverID, channel, args);
        }
    }

    // ---- Server tick ----

    public void serverTick() {
        for (Context<?> ctx : new ArrayList<>(serverContexts.values())) {
            if (ctx.status == Context.Status.ALIVE)
                ctx.receiveMessage(Context.MSG_TICK);
        }
    }

    // ---- Packet handling helpers (called from NetworkManager) ----

    public void onContextActivatedOnClient(int serverID, String typeId, Skill skill, PlayerEntity player) {
        // Remap the -1 temporary entry
        if (clientContexts != null) {
            Context<?> ctx = getClientContexts().remove(-1);
            if (ctx != null) {
                ctx.serverID = serverID;
                getClientContexts().put(serverID, ctx);
                ctx.receiveMessage(Context.MSG_MADEALIVE);
            }
        }
    }

    public void onContextMessageOnServer(int serverID, String channel, Object[] args) {
        Context<?> ctx = serverContexts.get(serverID);
        if (ctx != null)
            ctx.receiveMessage(channel, args);
    }

    @Environment(EnvType.CLIENT)
    public void onContextMessageOnClient(int serverID, String channel, Object[] args) {
        Context<?> ctx = getClientContexts().get(serverID);
        if (ctx != null)
            ctx.receiveMessage(channel, args);
    }

    @Environment(EnvType.CLIENT)
    public void onContextTerminateOnClient(int serverID) {
        Context<?> ctx = getClientContexts().remove(serverID);
        if (ctx != null) {
            ctx.status = Context.Status.TERMINATED;
            ctx.receiveMessage(Context.MSG_TERMINATED);
        }
    }
}
