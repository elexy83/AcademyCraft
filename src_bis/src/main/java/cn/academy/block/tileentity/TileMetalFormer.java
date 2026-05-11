package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.AcademyCraft;
import cn.academy.block.screen.MetalFormerScreenHandler;
import cn.academy.crafting.MetalFormerRecipes;
import cn.academy.crafting.MetalFormerRecipes.Mode;
import cn.academy.crafting.MetalFormerRecipes.RecipeObject;
import cn.academy.energy.api.block.ImagEnergyItem;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Metal Former tile entity — 4-mode metal-processing machine.
 * Port of TileMetalFormer.java (Forge 1.12.2).
 * Slots: 0=IN, 1=OUT, 2=BATTERY
 * Energy: pulled from SLOT_BATTERY each tick; wireless TODO.
 */
public class TileMetalFormer extends BlockEntity
        implements Inventory, ExtendedScreenHandlerFactory<BlockPos> {

    public static final int SLOT_IN      = 0;
    public static final int SLOT_OUT     = 1;
    public static final int SLOT_BATTERY = 2;

    public static final int    WORK_TICKS       = 60;
    public static final double CONSUME_PER_TICK = 13.3;
    public static final double MAX_ENERGY       = 3000.0;

    private final DefaultedList<ItemStack> items = DefaultedList.ofSize(3, ItemStack.EMPTY);

    public Mode         mode        = Mode.PLATE;
    public int          workCounter = 0;
    public double       energy      = 0;
    @Nullable
    public RecipeObject current     = null;

    private int checkCooldown = 0;

    /** Syncs workCounter, mode ordinal, and energy (truncated) to open screens. */
    public final PropertyDelegate delegate = new PropertyDelegate() {
        @Override public int get(int i) {
            return switch (i) {
                case 0 -> workCounter;
                case 1 -> mode.ordinal();
                case 2 -> (int) energy;
                default -> 0;
            };
        }
        @Override public void set(int i, int v) {
            switch (i) {
                case 0 -> workCounter = v;
                case 1 -> { int c = Mode.values().length; mode = Mode.values()[((v % c) + c) % c]; }
                case 2 -> energy = v;
            }
        }
        @Override public int size() { return 3; }
    };

    public TileMetalFormer(BlockPos pos, BlockState state) {
        super(ACBlockEntities.METAL_FORMER, pos, state);
    }

    // ---- Server tick (called from BlockMetalFormer.getTicker) ----

    public static void serverTick(World world, BlockPos pos, BlockState state, TileMetalFormer self) {
        // Drain energy from battery item
        ItemStack bat = self.items.get(SLOT_BATTERY);
        if (cn.academy.energy.api.IFItemManager.instance.isSupported(bat)) {
            double space = MAX_ENERGY - self.energy;
            self.energy += cn.academy.energy.api.IFItemManager.instance.pull(bat, space, false);
        }

        if (self.current != null) {
            if (self.canProcess() && self.energy >= CONSUME_PER_TICK) {
                self.energy -= CONSUME_PER_TICK;
                if (++self.workCounter >= WORK_TICKS) self.finishWork();
            } else {
                self.current = null;
                self.workCounter = 0;
            }
        } else {
            if (++self.checkCooldown >= 5) {
                self.checkCooldown = 0;
                self.current = MetalFormerRecipes.INSTANCE.getRecipe(self.items.get(SLOT_IN), self.mode);
            }
        }
        self.markDirty();
    }

    private boolean canProcess() {
        if (current == null) return false;
        ItemStack in = items.get(SLOT_IN), out = items.get(SLOT_OUT);
        if (!current.accepts(in, mode)) return false;
        if (out.isEmpty()) return true;
        return out.getItem() == current.output.getItem()
                && out.getCount() + current.output.getCount() <= out.getMaxCount();
    }

    private void finishWork() {
        ItemStack in = items.get(SLOT_IN);
        in.decrement(current.input.getCount());
        if (in.isEmpty()) items.set(SLOT_IN, ItemStack.EMPTY);

        ItemStack out = items.get(SLOT_OUT);
        if (out.isEmpty()) items.set(SLOT_OUT, current.output.copy());
        else out.increment(current.output.getCount());

        current = null;
        workCounter = 0;
    }

    /** Called from server via screen handler button click (id 0 = forward, 1 = backward). */
    public void cycleMode(int delta) {
        int n = Mode.values().length;
        mode = Mode.values()[((mode.ordinal() + delta) % n + n) % n];
        current = null;
        workCounter = 0;
        markDirty();
    }

    public double getWorkProgress() {
        return canProcess() ? (double) workCounter / WORK_TICKS : 0;
    }

    // ---- ExtendedScreenHandlerFactory ----

    @Override
    public BlockPos getScreenOpeningData(ServerPlayerEntity player) { return getPos(); }

    @Override
    public Text getDisplayName() {
        return Text.translatable("block." + AcademyCraft.MOD_ID + ".metal_former");
    }

    @Override
    public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
        return new MetalFormerScreenHandler(syncId, inv, this);
    }

    // ---- Inventory ----

    @Override public int size()  { return items.size(); }
    @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }
    @Override public ItemStack getStack(int slot)              { return items.get(slot); }
    @Override public ItemStack removeStack(int slot, int amt)  { markDirty(); return Inventories.splitStack(items, slot, amt); }
    @Override public ItemStack removeStack(int slot)           { markDirty(); return Inventories.removeStack(items, slot); }
    @Override public void setStack(int slot, ItemStack stack)  { items.set(slot, stack); if (stack.getCount() > getMaxCountPerStack()) stack.setCount(getMaxCountPerStack()); markDirty(); }
    @Override public boolean canPlayerUse(PlayerEntity player) { return true; }
    @Override public void clear()                              { items.clear(); markDirty(); }

    @Override
    public boolean isValid(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_IN      -> !stack.isEmpty();
            case SLOT_OUT     -> false;
            case SLOT_BATTERY -> stack.getItem() instanceof ImagEnergyItem;
            default           -> false;
        };
    }

    // ---- NBT ----

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup reg) {
        super.writeNbt(tag, reg);
        Inventories.writeNbt(tag, items, reg);
        tag.putInt("mode",        mode.ordinal());
        tag.putInt("workCounter", workCounter);
        tag.putDouble("energy",   energy);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup reg) {
        super.readNbt(tag, reg);
        Inventories.readNbt(tag, items, reg);
        int m = tag.getInt("mode");
        mode        = Mode.values()[Math.max(0, Math.min(m, Mode.values().length - 1))];
        workCounter = tag.getInt("workCounter");
        energy      = tag.getDouble("energy");
    }

    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup reg) {
        return createNbt(reg);
    }
}
