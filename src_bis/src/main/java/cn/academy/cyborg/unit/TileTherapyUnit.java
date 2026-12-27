package cn.academy.cyborg.unit;

import cn.academy.block.tileentity.TileReceiverBase;
import cn.academy.cyborg.CyborgContent;
import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.CyborgSlot;
import cn.academy.support.EnergyItemHelper;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.Side;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The Cyborg Therapy Unit (not part of the original mod, see CYBORG.md): a 3x3x3 multiblock receiving energy from the wireless
 * network (or from a battery). It installs the part of its tray on the player standing on its platform (the one he had there
 * comes back in the tray), or takes one away. Only the origin block (sub id 0) holds the data.
 */
public class TileTherapyUnit extends TileReceiverBase implements IMultiTile {

    public static final int TRAY = 0, BATTERY = 1;
    /** An operation takes COST (nothing from a patient in creative mode). */
    public static final double CAPACITY = 50_000, BANDWIDTH = 200, COST = 20_000;
    /** An operation: how long it lasts, when the arms begin, when the part is on (or off), when the arms go back (ticks). */
    public static final int DURATION = 140, WORK = 26, SWAP = 88, BACK = 118;
    /** The height of its platform. */
    public static final double FLOOR = 0.5;

    private InfoBlockMulti info = new InfoBlockMulti(this);
    private int syncTicker;

    /** The entity id of the player on the platform (-1: nobody). */
    public int patient = -1;
    /** Ticks since the operation began (-1: none), where on his body, whether it takes a part away. */
    public int progress = -1;
    public CyborgSlot slot = CyborgSlot.BRAIN;
    public boolean removing;

    /** Client only: its loop sound; whether its arms have their tools for the right side of the patient. */
    @Nullable
    public Object sound;
    public boolean mirrored;

    /** Every tick on the client (set by CyborgClient). */
    @Nullable
    public static Consumer<TileTherapyUnit> clientTick;

    public TileTherapyUnit(BlockPos pos, BlockState state) {
        super(CyborgContent.THERAPY_UNIT_TILE, pos, state, "cyborg_therapy_unit", 2, CAPACITY, BANDWIDTH);
    }

    public boolean isOrigin() {
        return info != null && info.getSubID() == 0;
    }

    public boolean isWorking() {
        return progress >= 0;
    }

    /** Where the patient stands. */
    public Vec3d platform() {
        return new Vec3d(pos.getX() + 0.5, pos.getY() + FLOOR, pos.getZ() + 0.5);
    }

    @Nullable
    public PlayerEntity getPatient() {
        return patient >= 0 && getWorld() != null && getWorld().getEntityById(patient) instanceof PlayerEntity p && p.isAlive() ? p : null;
    }

    /** The part in the tray. */
    @Nullable
    public CyborgPart getPart() {
        return CyborgPart.of(getStack(TRAY));
    }

    /** Why it can't operate on that slot (the end of a translation key), null if it can. Both sides. */
    @Nullable
    public String refusal(CyborgSlot where, boolean remove) {
        PlayerEntity p = getPatient();
        if (isWorking()) {
            return "working";
        }
        if (p == null) {
            return "no_patient";
        }
        CyborgData d = CyborgData.find(p);
        if (d == null) {
            return "no_patient";
        }
        CyborgPart part = getPart(), old = d.get(where);
        if (remove) {
            if (old == null) {
                return "nothing";
            }
            if (!getStack(TRAY).isEmpty()) {
                return "tray_full";
            }
        } else {
            if (part == null) {
                return "no_part";
            }
            if (!part.fits(where)) {
                return "wrong_slot";
            }
            if (old == part || part.isEye() && d.has(part)) {
                return "already";
            }
        }
        return energy < COST && !p.isCreative() ? "no_energy" : null;
    }

    /** Client: asks for an operation. */
    public void ask(CyborgSlot where, boolean remove) {
        NetworkMessage.sendToServer(this, "operate", where.ordinal(), remove);
    }

    @Listener(channel = "operate", side = Side.SERVER)
    private void hOperate(int where, boolean remove) {
        CyborgSlot s = CyborgSlot.of(where);
        if (!isOrigin() || refusal(s, remove) != null) {
            return;
        }
        slot = s;
        removing = remove;
        progress = 0;
        sound(SoundEvents.BLOCK_BEACON_ACTIVATE, 0.7f, 1.6f);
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
            if (progress >= 0) {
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
        ServerPlayerEntity p = findPatient(world);
        int id = p == null ? -1 : p.getId();
        boolean changed = id != patient;
        patient = id;
        if (isWorking()) {
            changed |= operate(p);
        }
        if (changed || ++syncTicker >= (isWorking() ? 10 : 20)) {
            syncTicker = 0;
            sync();
        }
    }

    /** The player standing in the middle of the platform. */
    @Nullable
    private ServerPlayerEntity findPatient(World world) {
        Vec3d at = platform();
        double reach = isWorking() ? 1.1 : 0.75;
        ServerPlayerEntity best = null;
        double nearest = reach * reach;
        for (PlayerEntity p : world.getPlayers()) {
            double dx = p.getX() - at.x, dz = p.getZ() - at.z, d = dx * dx + dz * dz;
            if (d < nearest && Math.abs(p.getY() - at.y) < 0.9 && p.isAlive() && !p.isSpectator() && p instanceof ServerPlayerEntity sp) {
                nearest = d;
                best = sp;
            }
        }
        return best;
    }

    /** One tick of the operation. Returns whether the clients must know now. */
    private boolean operate(@Nullable ServerPlayerEntity p) {
        if (p == null) {   // he is gone
            progress = -1;
            sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.4f);
            return true;
        }
        CyborgData d = CyborgData.get(p);
        d.hold(4);
        if (!p.isCreative()) {
            energy = Math.max(0, energy - COST / DURATION);
        }
        markDirty();
        if (++progress == 1) {
            Vec3d at = platform();
            p.stopRiding();
            p.networkHandler.requestTeleport(at.x, at.y, at.z, info.getDir().asRotation(), 0);
        }
        if (progress == SWAP) {
            swap(d);
            return true;
        }
        if (progress >= DURATION) {
            progress = -1;
            sound(SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.8f);
            return true;
        }
        return false;
    }

    /** The part of the tray goes on his body, the old one in the tray. */
    private void swap(CyborgData d) {
        ItemStack tray = getStack(TRAY);
        CyborgPart part = CyborgPart.of(tray), old = d.get(slot);
        if (removing ? old == null || !tray.isEmpty() : part == null || !part.fits(slot) || part.isEye() && d.has(part)) {
            return;   // somebody touched the tray meanwhile
        }
        d.set(slot, removing ? null : part);
        setStack(TRAY, old == null ? ItemStack.EMPTY : new ItemStack(old.item));
        sound(SoundEvents.BLOCK_SMITHING_TABLE_USE, 0.8f, 1.3f);
    }

    private void sound(SoundEvent s, float volume, float pitch) {
        World w = getWorld();
        if (w != null) {
            w.playSound(null, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, s, SoundCategory.BLOCKS, volume, pitch);
        }
    }

    /** Sends the data to the players around (also done every second). */
    public void sync() {
        World world = getWorld();
        if (world != null && !world.isClient) {
            NetworkMessage.sendToAllAround(TargetPoints.convert(this, 48), this, ".tile.sync",
                    createNbt(world.getRegistryManager()));
        }
    }

    // Only the origin is a real receiver (and has an inventory); the machine never gives energy back

    @Override
    public boolean isValid(int index, ItemStack stack) {
        return isOrigin() && (index == TRAY ? CyborgPart.of(stack) != null && getStack(TRAY).isEmpty() && !isWorking() :
                EnergyItemHelper.isSupported(stack));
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

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        info = new InfoBlockMulti(this, nbt);
        int at = nbt.contains("progress") ? nbt.getInt("progress") : -1;
        boolean client = getWorld() != null && getWorld().isClient;
        if (!client || at < 0 || progress < 0 || Math.abs(at - progress) > 4) {   // (the client counts too: no jerks)
            progress = at;
        }
        slot = CyborgSlot.of(nbt.getInt("slot"));
        removing = nbt.getBoolean("removing");
        patient = client && nbt.contains("patient") ? nbt.getInt("patient") : -1;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        info.save(nbt);
        nbt.putInt("progress", progress);
        nbt.putInt("slot", slot.ordinal());
        nbt.putBoolean("removing", removing);
        nbt.putInt("patient", patient);
    }

}
