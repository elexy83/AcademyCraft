package cn.academy.datapart;

import cn.academy.AcademyCraft;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Registers all Fabric data attachment types for AcademyCraft.
 *
 * Port notes:
 * - Replaces LambdaLib2's @RegDataPart + EntityData.get() system.
 * - AttachmentType is persistent (NBT codec) and initialized on first access.
 * - Access: entity.getAttachedOrCreate(ABILITY_DATA), entity.setAttached(...), etc.
 *
 * LambdaLib2 equivalent:
 *   @RegDataPart(EntityPlayer.class) class AbilityData extends DataPart<EntityPlayer> { ... }
 *   AbilityData data = EntityData.get(player).getPart(AbilityData.class);
 *
 * Fabric replacement:
 *   AbilityData data = player.getAttachedOrCreate(ACDataAttachments.ABILITY_DATA);
 */
public final class ACDataAttachments {

    public static final AttachmentType<AbilityData> ABILITY_DATA = AttachmentRegistry
            .<AbilityData>builder()
            .persistent(AbilityData.CODEC)
            .initializer(AbilityData::new)
            .buildAndRegister(AcademyCraft.id("ability_data"));

    public static final AttachmentType<CPData> CP_DATA = AttachmentRegistry
            .<CPData>builder()
            .persistent(CPData.CODEC)
            .initializer(CPData::new)
            .buildAndRegister(AcademyCraft.id("cp_data"));

    public static final AttachmentType<CooldownData> COOLDOWN_DATA = AttachmentRegistry
            .<CooldownData>builder()
            .persistent(CooldownData.CODEC)
            .initializer(CooldownData::new)
            .buildAndRegister(AcademyCraft.id("cooldown_data"));

    public static final AttachmentType<PresetData> PRESET_DATA = AttachmentRegistry
            .<PresetData>builder()
            .persistent(PresetData.CODEC)
            .initializer(PresetData::new)
            .buildAndRegister(AcademyCraft.id("preset_data"));

    public static final AttachmentType<cn.academy.terminal.TerminalData> TERMINAL_DATA = AttachmentRegistry
            .<cn.academy.terminal.TerminalData>builder()
            .persistent(cn.academy.terminal.TerminalData.CODEC)
            .initializer(cn.academy.terminal.TerminalData::new)
            .buildAndRegister(AcademyCraft.id("terminal_data"));

    private ACDataAttachments() {}

    /** Called from AcademyCraft.onInitialize() to trigger static init. */
    public static void register() {
        // Static fields are initialized by class loading; this just ensures the class is loaded.
    }
}
