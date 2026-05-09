package cn.academy.network;

import cn.academy.ability.Category;
import cn.academy.ability.CategoryManager;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.ability.develop.LearningHelper;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.ACDataAttachments;
import cn.academy.datapart.CPData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

import static cn.academy.AcademyCraft.id;

/**
 * Manages all AcademyCraft network packets (Fabric Networking API).
 *
 * Packets:
 *   C→S: ContextActivatePayload     — player activates a skill context
 *   C→S: ContextMessagePayload      — player sends message to server context
 *   S→C: ContextActivatedPayload    — server confirms context activation
 *   S→C: ContextMessagePayload      — server sends message to client context
 *   S→C: ContextTerminatePayload    — server terminates a context
 *   S→C: CPDataSyncPayload          — server syncs CP/overload state
 *   C→S: AbilityActivatePayload     — player toggles ability activation
 *   C→S: DevelopLearnSkillPayload   — player learns a skill via developer
 *   C→S: DevelopLevelUpPayload      — player levels up via developer
 */
public final class NetworkManager {

    private NetworkManager() {}

    // ---- Payload IDs ----
    public static final CustomPayload.Id<ContextActivatePayload>    ID_CTX_ACTIVATE     = new CustomPayload.Id<>(id("ctx_activate"));
    public static final CustomPayload.Id<ContextActivatedPayload>   ID_CTX_ACTIVATED    = new CustomPayload.Id<>(id("ctx_activated"));
    public static final CustomPayload.Id<ContextMessagePayload>     ID_CTX_MESSAGE      = new CustomPayload.Id<>(id("ctx_message"));
    public static final CustomPayload.Id<ContextTerminatePayload>   ID_CTX_TERMINATE    = new CustomPayload.Id<>(id("ctx_terminate"));
    public static final CustomPayload.Id<CPDataSyncPayload>         ID_CP_SYNC          = new CustomPayload.Id<>(id("cp_sync"));
    public static final CustomPayload.Id<AbilityActivatePayload>    ID_ABILITY_ACTIVATE = new CustomPayload.Id<>(id("ability_activate"));
    public static final CustomPayload.Id<DevelopLearnSkillPayload>  ID_DEVELOP_LEARN    = new CustomPayload.Id<>(id("develop_learn"));
    public static final CustomPayload.Id<DevelopLevelUpPayload>     ID_DEVELOP_LEVELUP  = new CustomPayload.Id<>(id("develop_levelup"));
    public static final CustomPayload.Id<AbilityDataSyncPayload>    ID_ABILITY_SYNC     = new CustomPayload.Id<>(id("ability_sync"));

    // ---- Payload records ----

    public record ContextActivatePayload(String typeId, String skillFullName) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, ContextActivatePayload> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, ContextActivatePayload::typeId,
                                  PacketCodecs.STRING, ContextActivatePayload::skillFullName,
                                  ContextActivatePayload::new);
        @Override public Id<ContextActivatePayload> getId() { return ID_CTX_ACTIVATE; }
    }

    public record ContextActivatedPayload(int serverID, String typeId) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, ContextActivatedPayload> CODEC =
                PacketCodec.tuple(PacketCodecs.INTEGER, ContextActivatedPayload::serverID,
                                  PacketCodecs.STRING,  ContextActivatedPayload::typeId,
                                  ContextActivatedPayload::new);
        @Override public Id<ContextActivatedPayload> getId() { return ID_CTX_ACTIVATED; }
    }

    public record ContextMessagePayload(int serverID, String channel, String argsJson) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, ContextMessagePayload> CODEC =
                PacketCodec.tuple(PacketCodecs.INTEGER, ContextMessagePayload::serverID,
                                  PacketCodecs.STRING,  ContextMessagePayload::channel,
                                  PacketCodecs.STRING,  ContextMessagePayload::argsJson,
                                  ContextMessagePayload::new);
        @Override public Id<ContextMessagePayload> getId() { return ID_CTX_MESSAGE; }
    }

    public record ContextTerminatePayload(int serverID) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, ContextTerminatePayload> CODEC =
                PacketCodec.of((val, buf) -> buf.writeInt(val.serverID),
                               buf -> new ContextTerminatePayload(buf.readInt()));
        @Override public Id<ContextTerminatePayload> getId() { return ID_CTX_TERMINATE; }
    }

    public record CPDataSyncPayload(float cp, float maxCp, float overload, float maxOverload,
                                    boolean activated, boolean interfering) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, CPDataSyncPayload> CODEC =
                PacketCodec.of((v, buf) -> {
                    buf.writeFloat(v.cp); buf.writeFloat(v.maxCp);
                    buf.writeFloat(v.overload); buf.writeFloat(v.maxOverload);
                    buf.writeBoolean(v.activated); buf.writeBoolean(v.interfering);
                }, buf -> new CPDataSyncPayload(buf.readFloat(), buf.readFloat(),
                        buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readBoolean()));
        @Override public Id<CPDataSyncPayload> getId() { return ID_CP_SYNC; }
    }

    public record AbilityActivatePayload(boolean activated) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, AbilityActivatePayload> CODEC =
                PacketCodec.of((v, buf) -> buf.writeBoolean(v.activated),
                               buf -> new AbilityActivatePayload(buf.readBoolean()));
        @Override public Id<AbilityActivatePayload> getId() { return ID_ABILITY_ACTIVATE; }
    }

    /** C→S: player learns a skill via portable developer. */
    public record DevelopLearnSkillPayload(String skillFullName) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, DevelopLearnSkillPayload> CODEC =
                PacketCodec.of((v, buf) -> buf.writeString(v.skillFullName),
                               buf -> new DevelopLearnSkillPayload(buf.readString()));
        @Override public Id<DevelopLearnSkillPayload> getId() { return ID_DEVELOP_LEARN; }
    }

    /** C→S: player levels up (or gains category) via portable developer. */
    public record DevelopLevelUpPayload() implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, DevelopLevelUpPayload> CODEC =
                PacketCodec.of((v, buf) -> {}, buf -> new DevelopLevelUpPayload());
        @Override public Id<DevelopLevelUpPayload> getId() { return ID_DEVELOP_LEVELUP; }
    }

    /** S→C: server pushes full AbilityData NBT to client after any mutation. */
    public record AbilityDataSyncPayload(NbtCompound nbt) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, AbilityDataSyncPayload> CODEC =
                PacketCodec.of(
                    (v, buf) -> buf.writeNbt(v.nbt),
                    buf -> {
                        NbtCompound tag = buf.readNbt();
                        return new AbilityDataSyncPayload(tag != null ? tag : new NbtCompound());
                    });
        @Override public Id<AbilityDataSyncPayload> getId() { return ID_ABILITY_SYNC; }
    }

    // ---- Registration ----

    public static void registerServerReceivers() {
        // C→S types
        PayloadTypeRegistry.playC2S().register(ID_CTX_ACTIVATE,     ContextActivatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_CTX_MESSAGE,      ContextMessagePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_ABILITY_ACTIVATE, AbilityActivatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_DEVELOP_LEARN,    DevelopLearnSkillPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_DEVELOP_LEVELUP,  DevelopLevelUpPayload.CODEC);

        // S→C types
        PayloadTypeRegistry.playS2C().register(ID_CTX_ACTIVATED,  ContextActivatedPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_CTX_MESSAGE,    ContextMessagePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_CTX_TERMINATE,  ContextTerminatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_CP_SYNC,        CPDataSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_ABILITY_SYNC,   AbilityDataSyncPayload.CODEC);

        // C→S handlers
        ServerPlayNetworking.registerGlobalReceiver(ID_CTX_ACTIVATE, (payload, context) ->
            context.server().execute(() -> {
                Skill skill = findSkill(payload.skillFullName());
                if (skill != null)
                    ContextManager.instance.createAndActivateOnServer(context.player(), payload.typeId(), skill);
            }));

        ServerPlayNetworking.registerGlobalReceiver(ID_CTX_MESSAGE, (payload, context) ->
            context.server().execute(() ->
                ContextManager.instance.onContextMessageOnServer(
                        payload.serverID(), payload.channel(), new Object[]{payload.argsJson()})));

        ServerPlayNetworking.registerGlobalReceiver(ID_ABILITY_ACTIVATE, (payload, context) ->
            context.server().execute(() ->
                CPData.get(context.player()).setActivateState(context.player(), payload.activated())));

        // Learn skill via portable developer
        ServerPlayNetworking.registerGlobalReceiver(ID_DEVELOP_LEARN, (payload, context) ->
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                Skill skill = findSkill(payload.skillFullName());
                if (skill == null) return;
                AbilityData data = AbilityData.get(player);
                IDeveloper dev = portableDev(DeveloperType.PORTABLE);
                if (LearningHelper.canLearn(data, dev, skill)) {
                    data.learnSkill(player, skill);
                    sendAbilityDataSync(player, data);
                }
            }));

        // Level up via portable developer
        ServerPlayNetworking.registerGlobalReceiver(ID_DEVELOP_LEVELUP, (payload, context) ->
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                AbilityData data = AbilityData.get(player);
                IDeveloper dev = portableDev(DeveloperType.PORTABLE);
                if (LearningHelper.canLevelUp(dev.getType(), data)) {
                    if (!data.hasCategory()) {
                        CategoryManager man = CategoryManager.INSTANCE;
                        Category cat = man.getCategory(player.getRandom().nextInt(man.getCategoryCount()));
                        data.setCategory(player, cat);
                    } else {
                        data.setLevel(player, data.getLevel() + 1);
                    }
                    sendAbilityDataSync(player, data);
                }
            }));
    }

    public static void registerClientReceivers() {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                ID_CTX_ACTIVATED, (payload, context) ->
                    context.client().execute(() ->
                        ContextManager.instance.onContextActivatedOnClient(
                                payload.serverID(), payload.typeId(), null, null)));

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                ID_CTX_MESSAGE, (payload, context) ->
                    context.client().execute(() ->
                        ContextManager.instance.onContextMessageOnClient(
                                payload.serverID(), payload.channel(),
                                new Object[]{payload.argsJson()})));

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                ID_CTX_TERMINATE, (payload, context) ->
                    context.client().execute(() ->
                        ContextManager.instance.onContextTerminateOnClient(payload.serverID())));

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                ID_CP_SYNC, (payload, context) ->
                    context.client().execute(() -> {
                        if (context.client().player != null) {
                            CPData cpData = CPData.get(context.client().player);
                            cpData.setCP(payload.cp());
                            cpData.setOverload(payload.overload());
                        }
                    }));

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                ID_ABILITY_SYNC, (payload, context) ->
                    context.client().execute(() -> {
                        if (context.client().player != null && !payload.nbt().isEmpty()) {
                            context.client().player.setAttached(
                                ACDataAttachments.ABILITY_DATA, AbilityData.fromNbt(payload.nbt()));
                            // Refresh DeveloperScreen if open
                            if (context.client().currentScreen instanceof
                                    cn.academy.client.screen.DeveloperScreen dev) {
                                dev.refresh();
                            }
                        }
                    }));
    }

    // ---- Send helpers ----

    public static void sendContextActivate(String typeId, Skill skill) {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                new ContextActivatePayload(typeId, skill.getFullName()));
    }

    public static void sendContextTerminate(ServerPlayerEntity player, int serverID) {
        if (player != null)
            ServerPlayNetworking.send(player, new ContextTerminatePayload(serverID));
    }

    public static void sendContextMessage(int serverID, String channel, Object[] args, boolean toServer) {
        String argsJson = args.length > 0 ? args[0].toString() : "";
        ContextMessagePayload pkt = new ContextMessagePayload(serverID, channel, argsJson);
        if (toServer)
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(pkt);
    }

    public static void sendContextMessageExceptOwner(int serverID, String channel, Object[] args) {}

    public static void sendCPDataSync(ServerPlayerEntity player, CPData data) {
        ServerPlayNetworking.send(player, new CPDataSyncPayload(
                data.getCP(), data.getMaxCP(),
                data.getOverload(), data.getMaxOverload(),
                data.isActivated(), data.isInterfering()));
    }

    public static void sendAbilityDataSync(ServerPlayerEntity player, AbilityData data) {
        ServerPlayNetworking.send(player, new AbilityDataSyncPayload(data.toNbt()));
    }

    // ---- Helpers ----

    private static Skill findSkill(String fullName) {
        int dot = fullName.indexOf('.');
        if (dot < 0) return null;
        String catName  = fullName.substring(0, dot);
        String skillName = fullName.substring(dot + 1);
        Category cat = CategoryManager.INSTANCE.getCategory(catName);
        return cat != null ? cat.getSkill(skillName) : null;
    }

    private static IDeveloper portableDev(DeveloperType type) {
        return new IDeveloper() {
            @Override public DeveloperType getType()        { return type; }
            @Override public double getEnergy()             { return type.getEnergy(); }
            @Override public double getMaxEnergy()          { return type.getEnergy(); }
            @Override public boolean tryPullEnergy(double a){ return true; }
        };
    }
}
