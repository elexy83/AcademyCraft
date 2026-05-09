package cn.academy.datapart;

import cn.academy.ability.Category;
import cn.academy.ability.CategoryManager;
import cn.academy.ability.Skill;
import cn.academy.event.ability.CategoryChangeEvent;
import cn.academy.event.ability.LevelChangeEvent;
import cn.academy.event.ability.SkillExpChangedEvent;
import cn.academy.event.ability.SkillLearnEvent;
import com.google.common.collect.ImmutableList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Stores player ability data: category, learned skills, skill exps, level.
 *
 * Port notes:
 * - Replaces LambdaLib2 DataPart with Fabric AttachmentType (see ACDataAttachments).
 * - @SerializeIncluded + NBTS11n replaced with a manual NBT codec.
 * - LambdaLib2 NetworkMessage @Listener replaced with direct method calls
 *   + fabric event dispatch.
 * - DataPart.setTick/setNBTStorage/setClientNeedSync replaced by:
 *   - Ticking via ServerTickEvents
 *   - NBT via the AttachmentType codec
 *   - Client sync via explicit network packets (see NetworkManager)
 *
 * Usage:
 *   AbilityData data = player.getAttachedOrCreate(ACDataAttachments.ABILITY_DATA);
 */
public class AbilityData {

    // Persistence codec: round-trips through NbtCompound using toNbt/fromNbt.
    public static final Codec<AbilityData> CODEC =
            NbtCompound.CODEC.xmap(AbilityData::fromNbt, AbilityData::toNbt);

    private int catID = -1;
    private BitSet learnedSkills = new BitSet(32);
    private float[] skillExps = new float[32];
    private int level = 0;
    private float expAddedThisLevel = 0;

    private int updateTicker = 0;

    public AbilityData() {}

    public static AbilityData get(PlayerEntity player) {
        return player.getAttachedOrCreate(ACDataAttachments.ABILITY_DATA);
    }

    // ---- Category ----

    /** Server only. Change player's ability category. */
    public void setCategory(PlayerEntity player, Category c) {
        int id = (c == null) ? -1 : c.getCategoryID();
        if (id == catID) return;
        catID = id;
        if (catID != -1 && level == 0) level = 1;
        if (catID == -1 && level != 0) level = 0;
        Arrays.fill(skillExps, 0.0f);
        learnedSkills.set(0, learnedSkills.size(), false);
        // Fire event
        ACEvents.post(new CategoryChangeEvent(player));
    }

    public Category getCategory() {
        if (catID < 0) throw new IllegalStateException("Player has no category");
        return CategoryManager.INSTANCE.getCategory(catID);
    }

    public Category getCategoryNullable() {
        return hasCategory() ? getCategory() : null;
    }

    public boolean hasCategory() { return catID >= 0; }

    // ---- Level ----

    public int getLevel() { return level; }

    public void setLevel(PlayerEntity player, int lv) {
        if (level != lv) {
            level = lv;
            expAddedThisLevel = 0;
            ACEvents.post(new LevelChangeEvent(player));
        }
    }

    public void maxOutLevelProgress() {
        expAddedThisLevel = 100;
    }

    // ---- Skills ----

    public List<Skill> getLearnedSkillList() {
        return getSkillListFiltered(this::isSkillLearned);
    }

    public List<Skill> getControllableSkillList() {
        return getSkillListFiltered(s -> s.canControl() && isSkillLearned(s));
    }

    public void learnSkill(PlayerEntity player, Skill s) {
        checkSkill(s);
        setSkillLearnState(player, s, true);
    }

    public void setSkillLearnState(PlayerEntity player, Skill s, boolean value) {
        checkSkill(s);
        int id = s.getID();
        boolean prevState = learnedSkills.get(id);
        learnedSkills.set(id, value);
        if (!prevState && value) {
            ACEvents.post(new SkillLearnEvent(player, s));
        }
    }

    public float getSkillExp(Skill skill) {
        if (!checkSkillSoft(skill)) return 0.0f;
        return skill.expCustomized ? skill.getSkillExp(this) : skillExps[skill.getID()];
    }

    public void addSkillExp(PlayerEntity player, Skill skill, float amt) {
        checkSkill(skill);
        learnSkill(player, skill);
        int id = skill.getID();
        float added = Math.min(1.0f - skillExps[id], amt);
        skillExps[id] += added;
        addLevelProgress(player, amt);
        ACEvents.post(new SkillExpChangedEvent(player, skill));
        scheduleUpdate(25);
    }

    public float getLevelProgress() {
        float threshold = getLevelTotalExp() * (level == 4 ? 1.333f : 0.666f);
        return threshold == 0 ? 1 : Math.min(1, expAddedThisLevel / threshold);
    }

    public boolean canLevelUp() {
        return getLevel() < 5 && getLevelProgress() >= 1.0f;
    }

    public void setSkillExp(Skill skill, float exp) {
        checkSkill(skill);
        if (isSkillLearned(skill)) {
            skillExps[skill.getID()] = exp;
        }
    }

    public void learnAllSkills() {
        if (hasCategory())
            learnedSkills.set(0, getCategory().getSkillCount(), true);
    }

    public boolean isSkillLearned(Skill s) {
        return checkSkillSoft(s) && learnedSkills.get(s.getID());
    }

    // ---- NBT ----

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.putInt("catID", catID);
        tag.putInt("level", level);
        tag.putFloat("expAdded", expAddedThisLevel);
        // BitSet
        byte[] bits = learnedSkills.toByteArray();
        tag.putByteArray("learnedSkills", bits);
        // Skill exps
        tag.putInt("expLen", skillExps.length);
        for (int i = 0; i < skillExps.length; i++)
            tag.putFloat("exp_" + i, skillExps[i]);
        return tag;
    }

    public static AbilityData fromNbt(NbtCompound tag) {
        AbilityData data = new AbilityData();
        data.catID = tag.getInt("catID");
        data.level = tag.getInt("level");
        data.expAddedThisLevel = tag.getFloat("expAdded");
        data.learnedSkills = BitSet.valueOf(tag.getByteArray("learnedSkills"));
        int expLen = tag.contains("expLen") ? tag.getInt("expLen") : 32;
        data.skillExps = new float[Math.max(32, expLen)];
        for (int i = 0; i < expLen; i++)
            data.skillExps[i] = tag.getFloat("exp_" + i);
        return data;
    }

    // ---- Internals ----

    private void scheduleUpdate(int ticks) {
        if (updateTicker == 0) updateTicker = ticks;
        else if (updateTicker != 1) updateTicker -= 1;
    }

    private void checkSkill(Skill s) {
        if (!checkSkillSoft(s))
            throw new IllegalStateException("Skill " + s + " not in category #" + catID);
    }

    private boolean checkSkillSoft(Skill s) {
        return s.getCategory().getCategoryID() == catID;
    }

    private List<Skill> getSkillListFiltered(Predicate<Skill> predicate) {
        if (!hasCategory()) return Collections.emptyList();
        return getCategory().getSkillList().stream().filter(predicate).collect(Collectors.toList());
    }

    private float getLevelTotalExp() {
        if (!hasCategory()) return 0;
        return getCategory().getSkillList().stream()
                .filter(s -> s.canControl() && s.getLevel() == getLevel())
                .count();
    }

    private void addLevelProgress(PlayerEntity player, float consumedExp) {
        float mul0 = hasCategory() ? getCategory().getProgIncrRate() : 1.0f;
        float mul1 = 1.0f; // TODO: read from config
        expAddedThisLevel += consumedExp * mul0 * mul1;
    }
}
