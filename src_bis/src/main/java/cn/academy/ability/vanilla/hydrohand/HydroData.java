package cn.academy.ability.vanilla.hydrohand;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.hydrohand.skill.CoolingFlow;
import cn.academy.ability.vanilla.hydrohand.skill.WaterSerpents;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.s11n.SerializeIncluded;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The water serpents of a Hydro Hand player (not part of the original mod). The server owns the state; it is synced to
 * every client around (rendering, HUD) and saved with the player (the serpents, not what they are doing).
 * <p>
 * The skills reserve serpents (busy) while they use them. The reservations are tagged with the generation of the
 * summon, so that a late release (a projectile landing after the serpents were dismissed and summoned again) never
 * frees serpents of the new summon.
 */
@RegDataPart(value = PlayerEntity.class)
public class HydroData extends DataPart<PlayerEntity> {

    public static HydroData get(PlayerEntity player) {
        return EntityData.get(player).getPart(HydroData.class);
    }

    /** Maximum number of serpents for the given experience of Water Serpents: 1, +1 every 20 % (6 at 100 %). */
    public static int maxSerpents(float exp) {
        return 1 + (int) (exp * 5 + 1e-4f);
    }

    /** Whether the serpents are out. */
    @SerializeIncluded
    public boolean active;
    /** Number of serpents. */
    @SerializeIncluded
    public int total;
    /** Serpents used by a skill. */
    @SerializeIncluded
    public int busy;
    /** What some busy serpents are doing (rendered for every player around). */
    @SerializeIncluded
    public boolean armor, vortex, drill;
    /** Serpents merged in the Hydro Sphere being formed (0: none). */
    @SerializeIncluded
    public int sphere;
    /**
     * Busy serpents that the client draws leaving their place and coming back to it (strikes, the return from the
     * thrown sphere): it keeps them in their places in the orbit, choosing itself when they leave and come back.
     */
    @SerializeIncluded
    public int away;

    // Server only
    private int gen;
    /** Timed reservations: {ticks left, serpents, generation, 1 if away}. */
    private final List<int[]> timed = new ArrayList<>();
    private boolean dirty;
    private int ticker;

    public HydroData() {
        setTick(true);
        setNBTStorage();
        setClientNeedSync();
        setServerSyncRange(64);
    }

    /** Serpents that a skill can use now. */
    public int available() {
        return active ? Math.max(0, total - busy) : 0;
    }

    /** The current summon (server): reservations made with another generation are ignored. */
    public int generation() {
        return gen;
    }

    // ---- Server

    public void summon(int count) {
        clear();
        active = true;
        total = count;
    }

    /** Back to the given number of serpents (a new bucket of water). */
    public void refill(int count) {
        total = Math.max(total, count);
        markDirty();
    }

    /** The serpents are gone (back into the bucket, fallen apart, or all lost). */
    public void clear() {
        ++gen;
        active = false;
        total = busy = sphere = away = 0;
        armor = vortex = drill = false;
        timed.clear();
        markDirty();
    }

    /** The serpents fall apart: the water is lost. */
    public void collapse() {
        if (active) {
            HydroEffects.collapse(getEntity());
        }
        clear();
    }

    /** Reserves n available serpents until released; false (nothing reserved) if there aren't enough. */
    public boolean reserve(int n) {
        if (available() < n) {
            return false;
        }
        busy += n;
        markDirty();
        return true;
    }

    /** Reserves n available serpents for the given ticks. */
    public boolean reserveFor(int n, int ticks) {
        if (!reserve(n)) {
            return false;
        }
        timed.add(new int[] { ticks, n, gen, 0 });
        return true;
    }

    /**
     * Reserves n available serpents for the given ticks, drawn by the client leaving their places and coming back to
     * them (a strike): see away.
     */
    public boolean reserveAway(int n, int ticks) {
        if (!reserve(n)) {
            return false;
        }
        away += n;
        timed.add(new int[] { ticks, n, gen, 1 });
        return true;
    }

    /** Releases n serpents reserved during the given generation. */
    public void release(int n, int generation) {
        if (active && generation == gen) {
            busy = Math.max(0, busy - n);
            markDirty();
        }
    }

    /** Releases n serpents reserved during the given generation, after some ticks. */
    public void releaseLater(int n, int ticks, int generation) {
        if (active && generation == gen) {
            timed.add(new int[] { ticks, n, generation, 0 });
        }
    }

    /**
     * Releases n reserved serpents after some ticks, drawn meanwhile by the client coming back to their places (from
     * the thrown sphere): see away.
     */
    public void releaseLaterAway(int n, int ticks, int generation) {
        if (active && generation == gen) {
            away += n;
            timed.add(new int[] { ticks, n, generation, 1 });
            markDirty();
        }
    }

    /**
     * n serpents are lost for good (reserved ones if reserved is true). Without serpent left, the summon ends: the
     * water went with them.
     */
    public void lose(int n, boolean reserved, int generation) {
        if (!active || generation != gen) {
            return;
        }
        total -= n;
        if (reserved) {
            busy = Math.max(0, busy - n);
        }
        if (total <= 0) {
            clear();
        }
        markDirty();
    }

    public void setArmor(boolean value) {
        armor = value;
        markDirty();
    }

    public void setVortex(boolean value) {
        vortex = value;
        markDirty();
    }

    public void setDrill(boolean value) {
        drill = value;
        markDirty();
    }

    public void setSphere(int serpents) {
        sphere = serpents;
        markDirty();
    }

    private void markDirty() {
        dirty = true;
    }

    @Override
    public void tick() {
        if (isClient()) {
            return;
        }
        PlayerEntity player = getEntity();
        if (active) {
            AbilityData aData = AbilityData.get(player);
            if (aData.getCategoryNullable() != VanillaCategories.hydroHand) {
                clear(); // the ability changed: the serpents are gone
            } else {
                serverTick(player, aData);
            }
        }
        ++ticker;
        if (dirty || ticker % 100 == 0) {
            dirty = false;
            sync();
        }
    }

    private void serverTick(PlayerEntity player, AbilityData aData) {
        for (Iterator<int[]> it = timed.iterator(); it.hasNext(); ) {
            int[] t = it.next();
            if (--t[0] <= 0) {
                it.remove();
                if (t[3] == 1 && active && t[2] == gen) {
                    away = Math.max(0, away - t[1]);
                }
                release(t[1], t[2]);
            }
        }
        CPData cpData = CPData.get(player);
        if (!cpData.isActivated()) {
            return; // the upkeep waits while the ability mode is off
        }
        // Upkeep: (5 -> 3) + 0.5 per serpent CP per second; out of CP, the water is lost
        float exp = aData.getSkillExp(WaterSerpents.INSTANCE);
        float perSecond = MathUtils.lerpf(5, 3, exp) + 0.5f * total;
        if (!cpData.consumeUpkeep(perSecond / 20)) {
            HydroHelper.fail(player, "collapsed");
            collapse();
            return;
        }
        if (ticker % 20 == 0) {
            AbilityContext.of(player, WaterSerpents.INSTANCE).addSkillExp(0.0001f);
            if (available() > 0 && aData.isSkillLearned(CoolingFlow.INSTANCE)) {
                AbilityContext.of(player, CoolingFlow.INSTANCE).addSkillExp(0.00015f);
            }
        }
    }

    @Override
    public void onPlayerDead() {
        if (!isClient() && active) {
            collapse();
        }
    }

    @Override
    public void toNBT(NbtCompound tag) {
        tag.putBoolean("Active", active);
        tag.putInt("Total", total);
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        total = tag.getInt("Total");
        active = tag.getBoolean("Active") && total > 0;
        busy = sphere = away = 0;
        armor = vortex = drill = false;
        timed.clear();
    }

}
