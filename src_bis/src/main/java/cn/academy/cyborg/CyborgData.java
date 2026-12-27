package cn.academy.cyborg;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.s11n.SerializeIncluded;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The cyborg parts of a player, and what they are doing (not part of the original mod, see CYBORG.md). The server owns it
 * (CyborgEffects); it is synced to every client around, which draws the parts and what they do. The parts are saved, and stay
 * after his death.
 */
@RegDataPart(value = PlayerEntity.class)
public class CyborgData extends DataPart<PlayerEntity> {

    /** What the parts do: sent to the clients around, which show it. */
    public enum Act {
        /** The extra arm aims at someone (arg: his entity id), then fires. */
        LANCE,
        /** The railgun arm charges; it fires (arg: the length of its ray in tenths of a block, 0: the skill draws it). */
        CHARGE, SHOT,
        /** The arm of the nitrogen cutter is drawn back; its blade of nitrogen turns (arg: see WaterSlash#pack). */
        WATER, WAVE,
        /** The slash of the ultrasonic blade. */
        SLASH,
        /** The eye that hears: a pulse. */
        ECHO,
        /** The night vision eye is turned on (arg 1) or off. */
        NIGHT,
        /** A short circuit; the heart freezes him; he comes back. */
        SHORT, FREEZE, THAW
    }

    /** What the client does with it (set by CyborgClient). */
    public interface ClientHook {
        void onAct(PlayerEntity player, CyborgData data, Act act, int arg);

        void tick(PlayerEntity player, CyborgData data);
    }

    @Nullable
    public static ClientHook client;

    private static final Act[] ACTS = Act.values();
    private static final String MSG_ACT = "act", MSG_USE = "use", MSG_COOLDOWN = "cooldown";

    @Nullable
    public static CyborgData find(PlayerEntity player) {
        EntityData<PlayerEntity> data = EntityData.get(player);
        return data == null ? null : data.getPart(CyborgData.class);
    }

    @Override
    protected boolean acceptsClientSync() {
        return false;   // only the server changes it
    }

    public static CyborgData get(PlayerEntity player) {
        return EntityData.get(player).getPart(CyborgData.class);
    }

    /** Whether that part works on that player now (he has it, no short circuit, not frozen). */
    public static boolean works(PlayerEntity player, CyborgPart part) {
        CyborgData d = find(player);
        return d != null && d.usable(part);
    }

    // ---- Synced

    /** The part of each slot (its number + 1, 0: none), 6 bits each, five slots in each int. */
    @SerializeIncluded
    public int partsA, partsB;
    /** Ticks left of the short circuit, of his freezing, until the heart can save him again (the clients count them too). */
    @SerializeIncluded
    public int shorted, frozen, heart;
    /** The night vision eye is on; the skin hides him. */
    @SerializeIncluded
    public boolean night, hidden;
    /** The Cyborg Therapy Unit holds him (ticks; the clients only know whether it does). */
    @SerializeIncluded
    public int held;

    // ---- Server

    /** Ticks until each part can be used again. */
    final int[] cooldown = new int[CyborgPart.values().length];
    /** Ticks left before the extra arm fires, at whom; of the railgun's charge; of the blade of nitrogen; before the blade cuts. */
    int lanceIn, lanceTarget = -1, charging, water, slashIn;
    /** Those the blade of nitrogen has already cut (their entity ids). */
    final IntSet cut = new IntOpenHashSet();
    /** The Vector Reflections that stop the blade of nitrogen (their entity ids): nothing behind them is cut. */
    final IntList walls = new IntArrayList();
    /** For how long he has been still and crouching; how long something has been giving him away. */
    int still, revealed;
    /** Where he was, to know whether he moves. */
    double lastX, lastY, lastZ;
    boolean refresh = true, wasShorted, thawing;

    // ---- Both

    /** The cut of his blade of nitrogen, the part of it where it stopped (1: it wasn't stopped). */
    @Nullable
    public WaterSlash slash;
    public float slashEnd = 1;

    // ---- Client

    /** When each act started: the age of the player then (-1000: long ago), and its argument. */
    public final int[] actAge = new int[ACTS.length], actArg = new int[ACTS.length];
    /** The player's own parts: the age at which each can be used again, and how long that takes. */
    public final int[] readyAge = new int[CyborgPart.values().length], readyTime = new int[CyborgPart.values().length];
    /** How far the needles of his Micromanipulator are out (0 to 1). */
    public float needles, prevNeedles;
    /** How far his blade of nitrogen goes at each angle (see EntityWaterSlash). */
    public float[] slashReach = { (float) WaterSlash.RANGE, (float) WaterSlash.RANGE };

    public CyborgData() {
        setTick(true);
        setNBTStorage();
        setClientNeedSync();
        setServerSyncRange(64);
        java.util.Arrays.fill(actAge, -1000);
    }

    // ---- The parts

    private static int shift(CyborgSlot slot) {
        return slot.ordinal() % 5 * 6;
    }

    @Nullable
    public CyborgPart get(CyborgSlot slot) {
        int bits = slot.ordinal() < 5 ? partsA : partsB;
        return CyborgPart.of((bits >> shift(slot) & 63) - 1);
    }

    /** Installs a part (null: takes it away). Server. */
    public void set(CyborgSlot slot, @Nullable CyborgPart part) {
        int clear = ~(63 << shift(slot)), value = (part == null ? 0 : part.ordinal() + 1) << shift(slot);
        if (slot.ordinal() < 5) {
            partsA = partsA & clear | value;
        } else {
            partsB = partsB & clear | value;
        }
        refresh = true;
        sync();
    }

    public boolean any() {
        return (partsA | partsB) != 0;
    }

    public boolean has(CyborgPart part) {
        for (int i = 0; i < part.slots.size(); ++i) {
            if (get(part.slots.get(i)) == part) {
                return true;
            }
        }
        return false;
    }

    public boolean usable(CyborgPart part) {
        return any() && shorted == 0 && frozen == 0 && has(part);
    }

    // ---- What they do

    /** Server: tells the clients around, the player's own included. */
    void act(Act act, int arg) {
        sendMessage(MSG_ACT, act.ordinal(), arg);
    }

    @Listener(channel = MSG_ACT, side = Side.CLIENT)
    private void hAct(int act, int arg) {
        if (act >= 0 && act < ACTS.length) {
            actAge[act] = getEntity().age;
            actArg[act] = arg;
            if (client != null) {
                client.onAct(getEntity(), this, ACTS[act], arg);
            }
        }
    }

    /** Client: ticks since an act started (a lot, if it was long ago). */
    public float since(Act act, float tickDelta) {
        return getEntity().age - actAge[act.ordinal()] + tickDelta;
    }

    public int arg(Act act) {
        return actArg[act.ordinal()];
    }

    /** Server: a part must rest; its player sees it on his screen. */
    void cool(CyborgPart part, int ticks) {
        cooldown[part.ordinal()] = ticks;
        sendToLocal(MSG_COOLDOWN, part.ordinal(), ticks);
    }

    @Listener(channel = MSG_COOLDOWN, side = Side.CLIENT)
    private void hCooldown(int part, int ticks) {
        if (part >= 0 && part < readyAge.length) {
            readyAge[part] = getEntity().age + ticks;
            readyTime[part] = ticks;
        }
    }

    /** Client: how much of its rest a part still has (1: just used, 0: ready). */
    public float resting(CyborgPart part, float tickDelta) {
        int i = part.ordinal();
        return readyTime[i] <= 0 ? 0 : Math.clamp((readyAge[i] - getEntity().age - tickDelta) / readyTime[i], 0f, 1f);
    }

    /** Client, its own player: the key of a slot is pressed. */
    public void use(CyborgSlot slot) {
        sendMessage(MSG_USE, slot.ordinal());
    }

    @Listener(channel = MSG_USE, side = Side.SERVER)
    private void hUse(int slot) {
        if (getEntity() instanceof ServerPlayerEntity p) {
            CyborgEffects.use(p, this, CyborgSlot.of(slot));
        }
    }

    /** Server: the Cyborg Therapy Unit works on him, he can't move. */
    public void hold(int ticks) {
        boolean start = held == 0;
        held = ticks;
        if (start && getEntity() instanceof ServerPlayerEntity p) {
            refresh = true;
            CyborgEffects.interfere(p, this);
            sync();
        }
    }

    @Override
    public void tick() {
        shorted = Math.max(0, shorted - 1);
        frozen = Math.max(0, frozen - 1);
        heart = Math.max(0, heart - 1);
        if (getEntity() instanceof ServerPlayerEntity p) {
            CyborgEffects.tick(p, this);
        } else if (isClient() && client != null) {
            client.tick(getEntity(), this);
        }
    }

    @Override
    public void onPlayerDead() {
        shorted = frozen = lanceIn = charging = water = slashIn = still = held = 0;
        hidden = false;
        if (!isClient()) {
            sync();
        }
    }

    @Override
    public void toNBT(NbtCompound tag) {
        tag.putInt("partsA", partsA);
        tag.putInt("partsB", partsB);
        tag.putInt("heart", heart);
        tag.putBoolean("night", night);
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        partsA = tag.getInt("partsA");
        partsB = tag.getInt("partsB");
        heart = tag.getInt("heart");
        night = tag.getBoolean("night");
        refresh = true;
    }

}
