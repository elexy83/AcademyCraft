package cn.academy.assembly.unit;

import cn.academy.assembly.AssemblyContent;
import cn.academy.block.tileentity.TileReceiverBase;
import cn.academy.support.EnergyItemHelper;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.TargetPoints;
import net.minecraft.block.BlockState;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * The Precision Assembly Unit (not part of the original mod, see ASSEMBLY_UNIT.md): a 3x3x3 multiblock receiving energy from the
 * wireless network (or from a battery). It makes what its screen asks for (ContainerAssemblyUnit), one thing after the other: the
 * ingredients are taken at once, the energy little by little, what is finished stays on its table until it is taken or until the
 * table is needed. Only the origin block (sub id 0) holds the data.
 */
public class TileAssemblyUnit extends TileReceiverBase implements IMultiTile, SidedInventory {

    /** Its reserve (the first slots), its battery, its table. */
    public static final int RESERVE = 18, BATTERY = RESERVE, OUTPUT = RESERVE + 1;
    public static final double CAPACITY = 40_000, BANDWIDTH = 200;
    /** How many things can wait, the one it makes included. */
    public static final int QUEUE = 9;

    /**
     * Something to make.
     *
     * @param parts what it is made of, already taken (free: only what its arms show, nobody gave it)
     */
    public record Job(ItemStack making, List<ItemStack> parts, int energy, int time, boolean free) {

        NbtCompound write(RegistryWrapper.WrapperLookup registries) {
            NbtCompound nbt = new NbtCompound();
            nbt.put("making", making.encodeAllowEmpty(registries));
            NbtList l = new NbtList();
            for (ItemStack s : parts) {
                l.add(s.encodeAllowEmpty(registries));
            }
            nbt.put("parts", l);
            nbt.putInt("energy", energy);
            nbt.putInt("time", time);
            nbt.putBoolean("free", free);
            return nbt;
        }

        static Job read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
            List<ItemStack> parts = new ArrayList<>();
            for (NbtElement e : nbt.getList("parts", NbtElement.COMPOUND_TYPE)) {
                parts.add(ItemStack.fromNbtOrEmpty(registries, (NbtCompound) e));
            }
            return new Job(ItemStack.fromNbtOrEmpty(registries, nbt.getCompound("making")), parts, nbt.getInt("energy"),
                    Math.max(1, nbt.getInt("time")), nbt.getBoolean("free"));
        }
    }

    private InfoBlockMulti info = new InfoBlockMulti(this);
    private int syncTicker;

    private final Deque<Job> jobs = new ArrayDeque<>();
    /** Client: how many things wait (it only knows the first one). */
    private int queued;
    /** Ticks since it began to make the first one (-1: it hasn't). */
    public int progress = -1;
    /** It lacks energy; its table is full, and its reserve too. */
    private boolean starving, blocked;

    /** Client only: its loop sound; the angle of its table (radians); how open its dome is (-1: not known yet). */
    @Nullable
    public Object sound;
    public float turn, prevTurn, dome = -1, prevDome;

    /** Every tick on the client (set by AssemblyClient). */
    @Nullable
    public static Consumer<TileAssemblyUnit> clientTick;

    public TileAssemblyUnit(BlockPos pos, BlockState state) {
        super(AssemblyContent.UNIT_TILE, pos, state, "assembly_unit", RESERVE + 2, CAPACITY, BANDWIDTH);
    }

    public boolean isOrigin() {
        return info != null && info.getSubID() == 0;
    }

    // ---- What it is doing (both sides)

    /** What it is making, or will make next. */
    @Nullable
    public Job job() {
        return jobs.peek();
    }

    /** How many things wait, the one it makes included. */
    public int queued() {
        World w = getWorld();
        return w != null && w.isClient ? queued : jobs.size();
    }

    public boolean isWorking() {
        return progress >= 0 && job() != null;
    }

    public boolean isStarving() {
        return starving;
    }

    /** It can't begin: nothing can be put away. */
    public boolean isBlocked() {
        return blocked;
    }

    // ---- Server

    /** Adds something to make, whose ingredients were taken. */
    void order(Job job) {
        jobs.add(job);
        markDirty();
        sync();
    }

    @Override
    public void update() {
        if (info != null) {
            info.update();
            if (info.getSubID() != 0) {
                return;
            }
        }
        World world = getWorld();
        if (world == null) {
            return;
        }
        if (world.isClient) {
            Job j = job();
            if (j != null && progress >= 0 && !starving && progress < j.time) {
                ++progress;
            }
            if (clientTick != null) {
                clientTick.accept(this);
            }
            return;
        }
        ItemStack battery = getStack(BATTERY);
        if (!battery.isEmpty() && EnergyItemHelper.isSupported(battery)) {
            injectEnergy(EnergyItemHelper.pull(battery, Math.min(getMaxEnergy() - getEnergy(), getBandwidth()), false));
        }
        boolean changed = work();
        if (changed || ++syncTicker >= 20) {
            syncTicker = 0;
            sync();
        }
    }

    /** One tick of work. Returns whether the clients must know now. */
    private boolean work() {
        boolean wasStarving = starving, wasBlocked = blocked;
        starving = blocked = false;
        Job j = job();
        if (j == null) {
            progress = -1;
            return wasStarving || wasBlocked;
        }
        if (progress < 0) {
            blocked = !clearTable();
            if (blocked) {
                return !wasBlocked;
            }
            progress = 0;
            sound(SoundEvents.BLOCK_PISTON_EXTEND, 0.35f, 1.7f);
            markDirty();
            return true;
        }
        double cost = j.free ? 0 : (double) j.energy / j.time;
        starving = energy < cost;
        if (starving) {
            return !wasStarving;
        }
        energy -= cost;
        markDirty();
        if (++progress >= j.time) {
            jobs.poll();
            progress = -1;
            setStack(OUTPUT, j.making.copy());
            sound(SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.6f, 1.9f);
            return true;
        }
        return wasStarving;
    }

    /** Puts what lies on its table in its reserve. Returns whether the table is free. */
    private boolean clearTable() {
        ItemStack s = getStack(OUTPUT);
        for (int pass = 0; pass < 2 && !s.isEmpty(); ++pass) {   // with the same things first
            for (int i = 0; i < RESERVE && !s.isEmpty(); ++i) {
                ItemStack t = getStack(i);
                if (pass == 1 && t.isEmpty()) {
                    setStack(i, s);
                    s = ItemStack.EMPTY;
                } else if (pass == 0 && !t.isEmpty() && ItemStack.areItemsAndComponentsEqual(s, t)) {
                    int n = Math.min(s.getCount(), t.getMaxCount() - t.getCount());
                    if (n > 0) {
                        t.increment(n);
                        s.decrement(n);
                    }
                }
            }
        }
        setStack(OUTPUT, s.isEmpty() ? ItemStack.EMPTY : s);
        return s.isEmpty();
    }

    /** The machine is broken: what was taken for the things it hasn't made falls. */
    void giveBack(World world) {
        for (Job j : jobs) {
            if (!j.free) {
                for (ItemStack s : j.parts) {
                    ItemScatterer.spawn(world, pos.getX(), pos.getY(), pos.getZ(), s.copy());
                }
            }
        }
        jobs.clear();
    }

    private void sound(SoundEvent s, float volume, float pitch) {
        World w = getWorld();
        if (w != null) {
            w.playSound(null, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, s, SoundCategory.BLOCKS, volume, pitch);
        }
    }

    /** Sends what they see of it to the players around (also done every second). */
    public void sync() {
        World world = getWorld();
        if (world != null && !world.isClient) {
            NetworkMessage.sendToAllAround(TargetPoints.convert(this, 48), this, ".tile.sync", view(world.getRegistryManager()));
        }
    }

    /** What the clients know: not its reserve (its screen gives it), only the first thing to make. */
    private NbtCompound view(RegistryWrapper.WrapperLookup registries) {
        NbtCompound nbt = new NbtCompound(), inv = new NbtCompound();
        info.save(nbt);
        nbt.putDouble("energy", energy);
        inv.put("" + OUTPUT, getStack(OUTPUT).encodeAllowEmpty(registries));
        nbt.put("inventory", inv);
        state(nbt, registries, 1);
        nbt.putInt("queued", jobs.size());
        return nbt;
    }

    private void state(NbtCompound nbt, RegistryWrapper.WrapperLookup registries, int most) {
        NbtList l = new NbtList();
        for (Job j : jobs) {
            if (l.size() < most) {
                l.add(j.write(registries));
            }
        }
        nbt.put("jobs", l);
        nbt.putInt("progress", progress);
        nbt.putBoolean("starving", starving);
        nbt.putBoolean("blocked", blocked);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return view(registries);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        info = new InfoBlockMulti(this, nbt);
        boolean client = getWorld() != null && getWorld().isClient;
        Job before = job();
        jobs.clear();
        for (NbtElement e : nbt.getList("jobs", NbtElement.COMPOUND_TYPE)) {
            jobs.add(Job.read((NbtCompound) e, registries));
        }
        queued = nbt.getInt("queued");
        starving = nbt.getBoolean("starving");
        blocked = nbt.getBoolean("blocked");
        int at = nbt.contains("progress") ? nbt.getInt("progress") : -1;
        Job now = job();
        boolean same = client && before != null && now != null && ItemStack.areItemsAndComponentsEqual(before.making, now.making);
        if (!same || at < 0 || progress < 0 || Math.abs(at - progress) > 4) {   // (the client counts too: no jerks)
            progress = at;
        }
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        info.save(nbt);
        state(nbt, registries, QUEUE);
    }

    // ---- Only the origin is a real receiver (and has an inventory); the machine never gives energy back

    @Override
    public boolean isValid(int index, ItemStack stack) {
        return isOrigin() && index != OUTPUT && (index != BATTERY || EnergyItemHelper.isSupported(stack));
    }

    private static final int[] ALL = IntStream.range(0, RESERVE + 2).toArray();

    /** A hopper fills its reserve, takes what is on its table. */
    @Override
    public int[] getAvailableSlots(Direction side) {
        return ALL;
    }

    @Override
    public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) {
        return slot < RESERVE && isValid(slot, stack);
    }

    @Override
    public boolean canExtract(int slot, ItemStack stack, Direction dir) {
        return slot == OUTPUT;
    }

    @Override
    public double getRequiredEnergy() {
        return isOrigin() ? super.getRequiredEnergy() : 0;
    }

    @Override
    public double injectEnergy(double amt) {
        return isOrigin() ? super.injectEnergy(amt) : amt;
    }

    @Override
    public double pullEnergy(double amt) {
        return 0;
    }

    @Override
    public InfoBlockMulti getBlockInfo() {
        return info;
    }

    @Override
    public void setBlockInfo(InfoBlockMulti i) {
        info = i;
    }

}
