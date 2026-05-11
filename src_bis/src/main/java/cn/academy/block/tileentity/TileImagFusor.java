package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.block.screen.ImagFusorScreenHandler;
import cn.academy.crafting.ImagFusorRecipes;
import cn.academy.crafting.ImagFusorRecipes.IFRecipe;
import cn.academy.energy.api.block.ImagEnergyItem;
import cn.academy.item.ItemMatterUnit;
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
 * Imaginary Fusor tile entity — combines items with ImagProj liquid.
 * Port of TileImagFusor.java (Forge 1.12.2).
 * Slots: 0=INPUT, 1=OUTPUT, 2=IMAG_INPUT, 3=ENERGY_INPUT, 4=IMAG_OUTPUT
 * ImagProj liquid is stored as an integer (1 MatterUnit = 1000 units, max 8000).
 */
public class TileImagFusor extends BlockEntity
        implements Inventory, ExtendedScreenHandlerFactory<BlockPos> {

    public static final int SLOT_INPUT        = 0;
    public static final int SLOT_OUTPUT       = 1;
    public static final int SLOT_IMAG_INPUT   = 2;
    public static final int SLOT_ENERGY_INPUT = 3;
    public static final int SLOT_IMAG_OUTPUT  = 4;

    public static final int    TANK_SIZE        = 8000;
    public static final int    PER_UNIT         = 1000;
    public static final double WORK_TICKS       = 120.0;
    public static final double CONSUME_PER_TICK = 12.0;
    public static final double MAX_ENERGY       = 2000.0;

    private final DefaultedList<ItemStack> items = DefaultedList.ofSize(5, ItemStack.EMPTY);

    public int      liquidAmount = 0;
    public double   workProgress = 0.0;
    public double   energy       = 0.0;
    @Nullable
    public IFRecipe currentRecipe = null;

    private int checkCooldown = 10;

    /** Syncs workProgress (×10000 as int), liquidAmount, energy to open screens. */
    public final PropertyDelegate delegate = new PropertyDelegate() {
        @Override public int get(int i) {
            return switch (i) {
                case 0 -> (int)(workProgress * 10000);
                case 1 -> liquidAmount;
                case 2 -> (int) energy;
                default -> 0;
            };
        }
        @Override public void set(int i, int v) {
            switch (i) {
                case 0 -> workProgress = v / 10000.0;
                case 1 -> liquidAmount = v;
                case 2 -> energy = v;
            }
        }
        @Override public int size() { return 3; }
    };

    public TileImagFusor(BlockPos pos, BlockState state) {
        super(ACBlockEntities.IMAG_FUSOR, pos, state);
    }

    // ---- Server tick ----

    public static void serverTick(World world, BlockPos pos, BlockState state, TileImagFusor self) {
        // Drain energy from battery item
        ItemStack bat = self.items.get(SLOT_ENERGY_INPUT);
        if (cn.academy.energy.api.IFItemManager.instance.isSupported(bat)) {
            double space = MAX_ENERGY - self.energy;
            self.energy += cn.academy.energy.api.IFItemManager.instance.pull(bat, space, false);
        }

        // Convert MatterUnit (phase liquid) from IMAG_INPUT into internal liquid
        self.tryConvertMatterUnit();

        // Crafting
        if (self.currentRecipe == null) {
            if (--self.checkCooldown <= 0) {
                self.checkCooldown = 10;
                ItemStack input = self.items.get(SLOT_INPUT);
                if (!input.isEmpty()) {
                    IFRecipe recipe = ImagFusorRecipes.INSTANCE.getRecipe(input);
                    if (recipe != null) self.currentRecipe = recipe;
                }
            }
        }

        if (self.currentRecipe != null) {
            if (self.canProcess() && self.energy >= CONSUME_PER_TICK) {
                self.energy -= CONSUME_PER_TICK;
                self.workProgress += 1.0 / WORK_TICKS;
                if (self.workProgress >= 1.0) self.finishWork();
            } else {
                self.currentRecipe = null;
                self.workProgress = 0;
            }
        }

        self.markDirty();
    }

    private void tryConvertMatterUnit() {
        ItemStack imagIn = items.get(SLOT_IMAG_INPUT);
        if (imagIn.isEmpty()) return;
        if (!(imagIn.getItem() instanceof ItemMatterUnit mu)) return;
        if (!mu.hasPhaseLiquid(imagIn)) return;
        if (liquidAmount + PER_UNIT > TANK_SIZE) return;

        // Accept one matter unit → add 1000 liquid, output empty unit
        liquidAmount += PER_UNIT;
        imagIn.decrement(1);
        if (imagIn.isEmpty()) items.set(SLOT_IMAG_INPUT, ItemStack.EMPTY);

        // Output an empty matter unit
        ItemStack out = items.get(SLOT_IMAG_OUTPUT);
        if (out.isEmpty()) {
            items.set(SLOT_IMAG_OUTPUT, new ItemStack(ACItems.MATTER_UNIT));
        } else if (out.getItem() == ACItems.MATTER_UNIT && out.getCount() < out.getMaxCount()) {
            out.increment(1);
        }
    }

    private boolean canProcess() {
        if (currentRecipe == null) return false;
        ItemStack in = items.get(SLOT_INPUT);
        if (in.isEmpty() || in.getItem() != currentRecipe.consumeType.getItem()) return false;
        if (liquidAmount < currentRecipe.consumeLiquid) return false;
        ItemStack out = items.get(SLOT_OUTPUT);
        if (out.isEmpty()) return true;
        return out.getItem() == currentRecipe.output.getItem()
                && out.getCount() + currentRecipe.output.getCount() <= out.getMaxCount();
    }

    private void finishWork() {
        liquidAmount -= currentRecipe.consumeLiquid;

        ItemStack in = items.get(SLOT_INPUT);
        in.decrement(currentRecipe.consumeType.getCount());
        if (in.isEmpty()) items.set(SLOT_INPUT, ItemStack.EMPTY);

        ItemStack out = items.get(SLOT_OUTPUT);
        if (out.isEmpty()) items.set(SLOT_OUTPUT, currentRecipe.output.copy());
        else out.increment(currentRecipe.output.getCount());

        workProgress  = 0;
        currentRecipe = null;
        checkCooldown = 0;
    }

    public boolean isWorking() { return currentRecipe != null; }

    // ---- ExtendedScreenHandlerFactory ----

    @Override
    public BlockPos getScreenOpeningData(ServerPlayerEntity player) { return getPos(); }

    @Override
    public Text getDisplayName() {
        return Text.translatable("block." + AcademyCraft.MOD_ID + ".imag_fusor");
    }

    @Override
    public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
        return new ImagFusorScreenHandler(syncId, inv, this);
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
            case SLOT_INPUT        -> ImagFusorRecipes.INSTANCE.getRecipe(stack) != null;
            case SLOT_OUTPUT       -> false;
            case SLOT_IMAG_INPUT   -> stack.getItem() instanceof ItemMatterUnit mu && mu.hasPhaseLiquid(stack);
            case SLOT_ENERGY_INPUT -> stack.getItem() instanceof ImagEnergyItem;
            case SLOT_IMAG_OUTPUT  -> false;
            default                -> false;
        };
    }

    // ---- NBT ----

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup reg) {
        super.writeNbt(tag, reg);
        Inventories.writeNbt(tag, items, reg);
        tag.putInt("liquid",       liquidAmount);
        tag.putDouble("progress",  workProgress);
        tag.putDouble("energy",    energy);
        // -1 means no active recipe
        tag.putInt("recipe", currentRecipe == null ? -1
                : ImagFusorRecipes.INSTANCE.getAllRecipes().indexOf(currentRecipe));
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup reg) {
        super.readNbt(tag, reg);
        Inventories.readNbt(tag, items, reg);
        liquidAmount = tag.getInt("liquid");
        workProgress = tag.getDouble("progress");
        energy       = tag.getDouble("energy");
        int idx = tag.getInt("recipe");
        var all = ImagFusorRecipes.INSTANCE.getAllRecipes();
        currentRecipe = (idx >= 0 && idx < all.size()) ? all.get(idx) : null;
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
