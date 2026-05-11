package cn.academy.datapart;

import cn.academy.ability.Controllable;
import cn.academy.ability.Category;
import com.mojang.serialization.Codec;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;

import java.util.Arrays;

/**
 * Stores the player's skill preset configuration: which skills are mapped to which keys.
 *
 * Port notes: Fabric AttachmentType replacement for LambdaLib2 DataPart.
 */
public class PresetData {

    public static final Codec<PresetData> CODEC = Codec.unit(PresetData::new);

    public static final int PRESET_COUNT = 3;
    public static final int SLOT_COUNT   = 5;

    /** preset[presetIndex][slotIndex] = controllable ctrlID (or -1 if empty) */
    private final int[][] presets = new int[PRESET_COUNT][SLOT_COUNT];
    private int activePreset = 0;

    public PresetData() {
        for (int[] row : presets) Arrays.fill(row, -1);
    }

    public static PresetData get(PlayerEntity player) {
        return player.getAttachedOrCreate(ACDataAttachments.PRESET_DATA);
    }

    public int getActivePreset() { return activePreset; }

    public void setActivePreset(int idx) {
        if (idx >= 0 && idx < PRESET_COUNT) {
            activePreset = idx;
        }
    }

    public void syncToClient(PlayerEntity player) {
        if (player instanceof net.minecraft.server.network.ServerPlayerEntity sp) {
            // Re-sync all related data
            cn.academy.network.NetworkManager.sendAbilityDataSync(sp, AbilityData.get(player));
            cn.academy.network.NetworkManager.sendCPDataSync(sp, CPData.get(player));
        }
    }

    public int getSlot(int preset, int slot) {
        if (preset < 0 || preset >= PRESET_COUNT || slot < 0 || slot >= SLOT_COUNT) return -1;
        return presets[preset][slot];
    }

    public void setSlot(int preset, int slot, int ctrlID) {
        if (preset >= 0 && preset < PRESET_COUNT && slot >= 0 && slot < SLOT_COUNT) {
            presets[preset][slot] = ctrlID;
        }
    }

    /**
     * Get the Controllable assigned to a slot in the active preset,
     * or null if empty / category doesn't have that ctrl.
     */
    public Controllable getControllable(PlayerEntity player, int slot) {
        AbilityData aData = AbilityData.get(player);
        if (!aData.hasCategory()) return null;
        Category cat = aData.getCategory();
        int ctrlID = presets[activePreset][slot];
        if (ctrlID < 0) return null;
        return cat.getControllable(ctrlID);
    }

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.putInt("active", activePreset);
        NbtCompound presetsTag = new NbtCompound();
        for (int p = 0; p < PRESET_COUNT; p++) {
            NbtCompound presetTag = new NbtCompound();
            for (int s = 0; s < SLOT_COUNT; s++)
                presetTag.putInt("s" + s, presets[p][s]);
            presetsTag.put("p" + p, presetTag);
        }
        tag.put("presets", presetsTag);
        return tag;
    }

    public static PresetData fromNbt(NbtCompound tag) {
        PresetData data = new PresetData();
        data.activePreset = tag.getInt("active");
        NbtCompound presetsTag = tag.getCompound("presets");
        for (int p = 0; p < PRESET_COUNT; p++) {
            NbtCompound presetTag = presetsTag.getCompound("p" + p);
            for (int s = 0; s < SLOT_COUNT; s++)
                data.presets[p][s] = presetTag.contains("s" + s) ? presetTag.getInt("s" + s) : -1;
        }
        return data;
    }
}
