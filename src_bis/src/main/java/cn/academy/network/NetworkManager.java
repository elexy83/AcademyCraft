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
import cn.academy.datapart.PresetData;
import cn.academy.terminal.TerminalData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import static cn.academy.AcademyCraft.id;

/**
 * Manages all AcademyCraft network packets (Fabric Networking API).
 */
public final class NetworkManager {

    public static IClientSender clientSender;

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
    public static final CustomPayload.Id<OpenDevScreenPayload>      ID_OPEN_DEV         = new CustomPayload.Id<>(id("open_dev"));
    public static final CustomPayload.Id<PresetSwitchPayload>       ID_PRESET_SWITCH    = new CustomPayload.Id<>(id("preset_switch"));
    public static final CustomPayload.Id<PresetEditPayload>         ID_PRESET_EDIT      = new CustomPayload.Id<>(id("preset_edit"));
    public static final CustomPayload.Id<OpenPresetEditPayload>     ID_OPEN_PRESET_EDIT = new CustomPayload.Id<>(id("open_preset_edit"));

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

    public record DevelopLearnSkillPayload(String skillFullName) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, DevelopLearnSkillPayload> CODEC =
                PacketCodec.of((v, buf) -> buf.writeString(v.skillFullName),
                               buf -> new DevelopLearnSkillPayload(buf.readString()));
        @Override public Id<DevelopLearnSkillPayload> getId() { return ID_DEVELOP_LEARN; }
    }

    public record DevelopLevelUpPayload() implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, DevelopLevelUpPayload> CODEC =
                PacketCodec.of((v, buf) -> {}, buf -> new DevelopLevelUpPayload());
        @Override public Id<DevelopLevelUpPayload> getId() { return ID_DEVELOP_LEVELUP; }
    }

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

    public record OpenDevScreenPayload(BlockPos pos, int devType) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, OpenDevScreenPayload> CODEC =
                PacketCodec.tuple(BlockPos.PACKET_CODEC, OpenDevScreenPayload::pos,
                                  PacketCodecs.INTEGER,   OpenDevScreenPayload::devType,
                                  OpenDevScreenPayload::new);
        @Override public Id<OpenDevScreenPayload> getId() { return ID_OPEN_DEV; }
    }

    public record PresetSwitchPayload(int presetId) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, PresetSwitchPayload> CODEC =
                PacketCodec.of((v, buf) -> buf.writeInt(v.presetId), buf -> new PresetSwitchPayload(buf.readInt()));
        @Override public Id<PresetSwitchPayload> getId() { return ID_PRESET_SWITCH; }
    }

    public record PresetEditPayload(int preset, int slot, int skillId) implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, PresetEditPayload> CODEC =
                PacketCodec.tuple(PacketCodecs.INTEGER, PresetEditPayload::preset,
                                  PacketCodecs.INTEGER, PresetEditPayload::slot,
                                  PacketCodecs.INTEGER, PresetEditPayload::skillId,
                                  PresetEditPayload::new);
        @Override public Id<PresetEditPayload> getId() { return ID_PRESET_EDIT; }
    }

    public record OpenPresetEditPayload() implements CustomPayload {
        public static final PacketCodec<PacketByteBuf, OpenPresetEditPayload> CODEC =
                PacketCodec.of((v, buf) -> {}, buf -> new OpenPresetEditPayload());
        @Override public Id<OpenPresetEditPayload> getId() { return ID_OPEN_PRESET_EDIT; }
    }

    // ---- Registration ----

    public static void registerServerReceivers() {
        PayloadTypeRegistry.playC2S().register(ID_CTX_ACTIVATE,     ContextActivatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_CTX_MESSAGE,      ContextMessagePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_ABILITY_ACTIVATE, AbilityActivatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_DEVELOP_LEARN,    DevelopLearnSkillPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_DEVELOP_LEVELUP,  DevelopLevelUpPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_PRESET_SWITCH,    PresetSwitchPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_PRESET_EDIT,      PresetEditPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ID_OPEN_PRESET_EDIT, OpenPresetEditPayload.CODEC);

        PayloadTypeRegistry.playS2C().register(ID_CTX_ACTIVATED,  ContextActivatedPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_CTX_MESSAGE,    ContextMessagePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_CTX_TERMINATE,  ContextTerminatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_CP_SYNC,        CPDataSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_ABILITY_SYNC,   AbilityDataSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ID_OPEN_DEV,       OpenDevScreenPayload.CODEC);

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
            context.server().execute(() -> {
                CPData.get(context.player()).setActivateState(context.player(), payload.activated());
                sendCPDataSync(context.player(), CPData.get(context.player()));
            }));

        ServerPlayNetworking.registerGlobalReceiver(ID_PRESET_SWITCH, (payload, context) ->
            context.server().execute(() -> {
                PresetData data = PresetData.get(context.player());
                data.setActivePreset(payload.presetId());
                data.syncToClient(context.player());
            }));

        ServerPlayNetworking.registerGlobalReceiver(ID_PRESET_EDIT, (payload, context) ->
            context.server().execute(() -> {
                PresetData data = PresetData.get(context.player());
                data.setSlot(payload.preset(), payload.slot(), payload.skillId());
                data.syncToClient(context.player());
            }));

        ServerPlayNetworking.registerGlobalReceiver(ID_OPEN_PRESET_EDIT, (payload, context) ->
            context.server().execute(() -> {
                context.player().openHandledScreen(new net.minecraft.screen.NamedScreenHandlerFactory() {
                    @Override public net.minecraft.text.Text getDisplayName() { return net.minecraft.text.Text.translatable("ac.gui.preset_edit.tag"); }
                    @Override public net.minecraft.screen.ScreenHandler createMenu(int syncId, net.minecraft.entity.player.PlayerInventory inv, net.minecraft.entity.player.PlayerEntity player) {
                        return new cn.academy.block.screen.PresetEditScreenHandler(syncId, inv);
                    }
                });
            }));

        ServerPlayNetworking.registerGlobalReceiver(ID_DEVELOP_LEARN, (payload, context) ->
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                Skill skill = findSkill(payload.skillFullName());
                if (skill == null) return;
                AbilityData data = AbilityData.get(player);
                if (LearningHelper.canLearn(data, portableDev(DeveloperType.PORTABLE), skill)) {
                    data.learnSkill(player, skill);
                    sendAbilityDataSync(player, data);
                }
            }));

        ServerPlayNetworking.registerGlobalReceiver(ID_DEVELOP_LEVELUP, (payload, context) ->
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                AbilityData data = AbilityData.get(player);
                CPData cpData = CPData.get(player);
                if (!data.hasCategory()) {
                    CategoryManager man = CategoryManager.INSTANCE;
                    Category cat = man.getCategory("electromaster");
                    if (cat == null && man.getCategoryCount() > 0) cat = man.getCategory(0);
                    
                    if (cat != null) {
                        data.setCategory(player, cat);
                        data.setLevel(player, 1);
                        if (cat.getSkillCount() > 0) data.learnSkill(player, cat.getSkill(0));
                        cpData.recalcMaxValue(player);
                        cpData.recoverAll(player);
                        TerminalData.get(player).install(player);
                        
                        sendAbilityDataSync(player, data);
                        sendCPDataSync(player, cpData);
                        player.sendMessage(net.minecraft.text.Text.literal("Neural link established. Category: " + cat.getName()), false);
                    }
                } else if (data.getLevel() < 5) {
                    data.setLevel(player, data.getLevel() + 1);
                    cpData.recalcMaxValue(player);
                    sendAbilityDataSync(player, data);
                    sendCPDataSync(player, cpData);
                }
            }));
    }

    // ---- Send helpers ----

    public static void sendContextTerminate(ServerPlayerEntity player, int serverID) {
        if (player != null) ServerPlayNetworking.send(player, new ContextTerminatePayload(serverID));
    }

    public static void sendContextMessage(ServerPlayerEntity player, int serverID, String channel, Object[] args) {
        String argsJson = args.length > 0 ? args[0].toString() : "";
        if (player != null) ServerPlayNetworking.send(player, new ContextMessagePayload(serverID, channel, argsJson));
    }

    public static void sendCPDataSync(ServerPlayerEntity player, CPData data) {
        ServerPlayNetworking.send(player, new CPDataSyncPayload(
                data.getCP(), data.getMaxCP(),
                data.getOverload(), data.getMaxOverload(),
                data.isActivated(), data.isInterfering()));
    }

    public static void sendAbilityDataSync(ServerPlayerEntity player, AbilityData data) {
        ServerPlayNetworking.send(player, new AbilityDataSyncPayload(data.toNbt()));
    }

    public static void sendOpenDevScreen(ServerPlayerEntity player, BlockPos pos, DeveloperType type) {
        ServerPlayNetworking.send(player, new OpenDevScreenPayload(pos, type.ordinal()));
    }

    public static void sendContextMessageExceptOwner(int serverID, String channel, Object[] args) {
        // Placeholder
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
            @Override public DeveloperType getDeveloperType() { return type; }
            @Override public double getEnergy() { return type.getEnergy(); }
            @Override public double getMaxEnergy() { return type.getEnergy(); }
            @Override public boolean tryPullEnergy(double a){ return true; }
        };
    }
}
