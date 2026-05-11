package cn.academy.datapart;

import cn.academy.ability.vanilla.generic.GenericSkills;
import cn.academy.event.ability.*;
import com.mojang.serialization.Codec;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Stores player CP (Calculation Point), overload, and activation state.
 *
 * Port notes:
 * - Replaces LambdaLib2 DataPart/EntityData with Fabric AttachmentType.
 * - NetworkMessage @Listener replaced with Fabric networking (see NetworkManager).
 * - MinecraftForge.EVENT_BUS.post() replaced with ACEvents.post() or Fabric callbacks.
 * - setTick/setNBTStorage/setClientNeedSync: Ticking done by ServerTickEvents in
 *   AcademyCraft.onInitialize; NBT via CODEC; client sync via explicit packets.
 *
 * Usage:
 *   CPData data = player.getAttachedOrCreate(ACDataAttachments.CP_DATA);
 */
public class CPData {

    public static final Codec<CPData> CODEC =
            net.minecraft.nbt.NbtCompound.CODEC.xmap(CPData::fromNbt, CPData::toNbt);

    public interface IInterfSource {
        /** @return Whether the interference is still active. If false, it will be removed. */
        boolean interfering();
    }

    private final Map<String, IInterfSource> interfSources = new HashMap<>();

    private boolean activated = false;
    private float curCP = 0;
    private float maxCP = 100.0f;
    private float addMaxCP = 0;
    private float curOverload = 0;
    private float maxOverload = 100.0f;
    private float addMaxOverload = 0;
    private boolean overloadFine = true;
    private boolean interfering = false;
    private int untilRecover = 0;
    private int untilOverloadRecover = 0;

    private boolean dataDirty = false;
    private int tickSync = 0;

    public CPData() {}

    public static CPData get(PlayerEntity player) {
        return player.getAttachedOrCreate(ACDataAttachments.CP_DATA);
    }

    // ---- Tick (called by server tick event) ----

    public void tick(PlayerEntity player) {
        AbilityData aData = AbilityData.get(player);
        boolean remote = player.getWorld().isClient;

        if (aData.hasCategory()) {
            // CP recovery
            if (untilRecover == 0) {
                float recover = getCPRecoverSpeed(player) * GenericSkills.getCPRecoverMultiplier(player);
                curCP = Math.min(getMaxCP(), curCP + recover);
            } else {
                untilRecover--;
            }

            // Overload recovery
            if (untilOverloadRecover == 0) {
                float recover = getOverloadRecoverSpeed(player);
                curOverload -= recover;
                if (curOverload <= 0) {
                    overloadFine = true;
                    curOverload = 0;
                }
            } else {
                untilOverloadRecover--;
            }

            // Interference update (server only)
            if (!remote) {
                Iterator<Map.Entry<String, IInterfSource>> iter = interfSources.entrySet().iterator();
                while (iter.hasNext()) {
                    if (!iter.next().getValue().interfering()) iter.remove();
                }
                boolean newInterf = !interfSources.isEmpty();
                if (newInterf != interfering) dataDirty = true;
                interfering = newInterf;

                // Periodic sync to client
                int interval = (activated ? 1 : 3) * (dataDirty ? 4 : 10);
                if (++tickSync >= interval) {
                    dataDirty = false;
                    tickSync = 0;
                    syncToClient(player);
                }
            }
        }
    }

    private void syncToClient(PlayerEntity player) {
        if (player instanceof ServerPlayerEntity sp) {
            cn.academy.network.NetworkManager.sendCPDataSync(sp, this);
        }
    }

    // ---- Queries ----

    public boolean isActivated() {
        return activated;
    }

    public boolean canUseAbility() {
        return activated && overloadFine && !interfering;
    }

    public float getCP()              { return curCP; }
    public float getMaxCP()           { return maxCP + addMaxCP; }
    public float getRawMaxCP()        { return maxCP; }
    public float getAddMaxCP()        { return addMaxCP; }
    public float getOverload()        { return curOverload; }
    public float getMaxOverload()     { return maxOverload + addMaxOverload; }
    public float getRawMaxOverload()  { return maxOverload; }
    public float getAddMaxOverload()  { return addMaxOverload; }
    public boolean isOverloadRecovering() { return !overloadFine; }
    public boolean isOverloaded()     { return !overloadFine && untilOverloadRecover > 0; }
    public boolean isInterfering()    { return interfering; }

    // ---- Mutations ----

    public void setActivateState(PlayerEntity player, boolean state) {
        if (activated == state) return;
        activated = state;
        dataDirty = true;
        // TODO: fire ability activate/deactivate event
    }

    public void setCP(float cp) {
        curCP = Math.max(0, Math.min(getMaxCP(), cp));
        dataDirty = true;
    }

    public void setOverload(float overload) {
        curOverload = Math.max(0, Math.min(getMaxOverload(), overload));
        dataDirty = true;
    }

    public void setAddMaxCP(PlayerEntity player, float value) {
        AbilityData aData = AbilityData.get(player);
        float max = getMaxAddCP(aData.getLevel());
        addMaxCP = Math.min(max, value);
        dataDirty = true;
    }

    /**
     * Attempt to perform a skill action: consume CP and add overload.
     * @return false if not enough CP or overloaded
     */
    public boolean perform(PlayerEntity player, float overloadToAdd, float cpToAdd) {
        return performInternal(player, overloadToAdd, cpToAdd, false);
    }

    public void performWithForce(PlayerEntity player, float overload, float cp) {
        performInternal(player, overload, cp, true);
    }

    private boolean performInternal(PlayerEntity player, float overload, float cp, boolean force) {
        if (player.getAbilities().creativeMode) return true;
        if (!consumeCP(cp, force)) return false;
        addOverload(player, overload);
        addMaxCP(player, cp);
        addMaxOverloadValue(player, overload);
        return true;
    }

    public boolean canPerform(PlayerEntity player, float cp) {
        return player.getAbilities().creativeMode || curCP >= cp;
    }

    /** Convenience: no player reference needed (skips creative check). Used by direct skill code. */
    public boolean perform(float overload, float cp) {
        if (curCP < cp) return false;
        curCP = Math.max(0, curCP - cp);
        untilRecover = getCPRecoverCooldown();
        if (overload > 0) {
            curOverload = Math.min(getMaxOverload(), curOverload + overload);
            untilOverloadRecover = getOverloadRecoverCooldown();
            if (curOverload >= getMaxOverload()) overloadFine = false;
        }
        dataDirty = true;
        return true;
    }

    /** Convenience: no player reference needed. */
    public boolean canPerform(float cp) {
        return curCP >= cp;
    }

    private boolean consumeCP(float amt, boolean force) {
        if (!force && curCP < amt) return false;
        curCP = Math.max(0, curCP - amt);
        untilRecover = getCPRecoverCooldown();
        dataDirty = true;
        return true;
    }

    private void addOverload(PlayerEntity player, float amt) {
        if (player.getAbilities().creativeMode) return;
        curOverload = Math.min(getMaxOverload(), curOverload + amt);
        untilOverloadRecover = getOverloadRecoverCooldown();
        if (curOverload >= getMaxOverload()) {
            overloadFine = false;
            // TODO: fire OverloadEvent
        }
        dataDirty = true;
    }

    private void addMaxCP(PlayerEntity player, float consumedCP) {
        setAddMaxCP(player, addMaxCP + consumedCP * 0.001f); // TODO: from config
    }

    private void addMaxOverloadValue(PlayerEntity player, float overload) {
        AbilityData aData = AbilityData.get(player);
        float max = getMaxAddOverload(aData.getLevel());
        float add = Math.max(0, Math.min(10, overload * 0.01f)); // TODO: from config
        addMaxOverload += add;
        if (addMaxOverload > max) addMaxOverload = max;
    }

    public void recalcMaxValue(PlayerEntity player) {
        AbilityData data = AbilityData.get(player);
        
        float initCP = getInitCP(data.getLevel()) + GenericSkills.getBonusMaxCP(player);
        maxCP = new cn.academy.event.ability.CalcEvent.MaxCP(player, initCP).calc();
        
        float initOverload = getInitOverload(data.getLevel()) + GenericSkills.getBonusMaxOverload(player);
        maxOverload = new cn.academy.event.ability.CalcEvent.MaxOverload(player, initOverload).calc();
        
        curCP = getMaxCP();
        curOverload = 0;
        syncToClient(player);
    }

    public void recoverAll(PlayerEntity player) {
        curCP = getMaxCP();
        curOverload = 0;
        overloadFine = true;
        syncToClient(player);
    }

    // ---- Interference API ----

    public void addInterf(String id, IInterfSource source) {
        interfSources.put(id, source);
    }

    public void removeInterf() { interfSources.clear(); }

    public void removeInterf(String name) { interfSources.remove(name); }

    public boolean hasInterfSource(String name) { return interfSources.containsKey(name); }

    // ---- Config values (TODO: connect to TOML config) ----

    public float getInitCP(int level) {
        float[] table = {0, 100, 200, 350, 550, 800};
        return level < table.length ? table[level] : 100;
    }

    public float getInitOverload(int level) {
        float[] table = {0, 100, 150, 200, 250, 300};
        return level < table.length ? table[level] : 100;
    }

    public float getMaxAddCP(int level) {
        float[] table = {0, 50, 100, 150, 200, 250};
        return level < table.length ? table[level] : 50;
    }

    public float getMaxAddOverload(int level) {
        float[] table = {0, 50, 75, 100, 125, 150};
        return level < table.length ? table[level] : 50;
    }

    private float getCPRecoverSpeed(PlayerEntity player) {
        float base = 0.0003f * maxCP * (1 + curCP / maxCP);
        return new cn.academy.event.ability.CalcEvent.CPRecoverSpeed(player, base).calc();
    }

    private float getOverloadRecoverSpeed(PlayerEntity player) {
        float base = Math.max(0.002f * maxOverload,
                0.007f * maxOverload * (1 - curOverload / maxOverload / 2));
        return new cn.academy.event.ability.CalcEvent.OverloadRecoverSpeed(player, base).calc();
    }

    private int getCPRecoverCooldown()       { return 60; }  // TODO: from config
    private int getOverloadRecoverCooldown() { return 200; } // TODO: from config

    // ---- NBT ----

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.putBoolean("activated", activated);
        tag.putFloat("curCP", curCP);
        tag.putFloat("maxCP", maxCP);
        tag.putFloat("addMaxCP", addMaxCP);
        tag.putFloat("curOverload", curOverload);
        tag.putFloat("maxOverload", maxOverload);
        tag.putFloat("addMaxOverload", addMaxOverload);
        tag.putBoolean("overloadFine", overloadFine);
        tag.putBoolean("interfering", interfering);
        tag.putInt("untilRecover", untilRecover);
        tag.putInt("untilOverloadRecover", untilOverloadRecover);
        return tag;
    }

    public static CPData fromNbt(NbtCompound tag) {
        CPData data = new CPData();
        data.activated = tag.getBoolean("activated");
        data.curCP = tag.getFloat("curCP");
        data.maxCP = tag.getFloat("maxCP");
        data.addMaxCP = tag.getFloat("addMaxCP");
        data.curOverload = tag.getFloat("curOverload");
        data.maxOverload = tag.getFloat("maxOverload");
        data.addMaxOverload = tag.getFloat("addMaxOverload");
        data.overloadFine = tag.getBoolean("overloadFine");
        data.interfering = tag.getBoolean("interfering");
        data.untilRecover = tag.getInt("untilRecover");
        data.untilOverloadRecover = tag.getInt("untilOverloadRecover");
        return data;
    }
}
