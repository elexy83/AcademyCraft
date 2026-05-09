package cn.academy.datapart;

import cn.academy.ability.Skill;
import com.mojang.serialization.Codec;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

import java.util.HashMap;
import java.util.Map;

/**
 * Tracks cooldown timers for individual skills.
 *
 * Port notes: Fabric AttachmentType replacement for LambdaLib2 DataPart.
 */
public class CooldownData {

    public static final Codec<CooldownData> CODEC = Codec.unit(CooldownData::new);

    /** Maps skill full name → remaining cooldown ticks. */
    private final Map<String, Integer> cooldowns = new HashMap<>();

    public CooldownData() {}

    public static CooldownData get(PlayerEntity player) {
        return player.getAttachedOrCreate(ACDataAttachments.COOLDOWN_DATA);
    }

    public static CooldownData of(PlayerEntity player) { return get(player); }

    public void set(Skill skill, int ticks) { setCooldown(skill, ticks); }

    public boolean isCoolingDown(Skill skill) {
        return getCooldown(skill) > 0;
    }

    public int getCooldown(Skill skill) {
        return cooldowns.getOrDefault(skill.getFullName(), 0);
    }

    public void setCooldown(Skill skill, int ticks) {
        if (ticks <= 0) cooldowns.remove(skill.getFullName());
        else cooldowns.put(skill.getFullName(), ticks);
    }

    /** Called each server tick. */
    public void tick() {
        cooldowns.replaceAll((k, v) -> v - 1);
        cooldowns.entrySet().removeIf(e -> e.getValue() <= 0);
    }

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        NbtCompound cdTag = new NbtCompound();
        cooldowns.forEach((k, v) -> cdTag.putInt(k, v));
        tag.put("cooldowns", cdTag);
        return tag;
    }

    public static CooldownData fromNbt(NbtCompound tag) {
        CooldownData data = new CooldownData();
        NbtCompound cdTag = tag.getCompound("cooldowns");
        for (String key : cdTag.getKeys())
            data.cooldowns.put(key, cdTag.getInt(key));
        return data;
    }
}
