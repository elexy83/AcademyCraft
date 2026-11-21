package cn.academy.block.tileentity;

import cn.academy.block.ACTileEntities;
import cn.academy.client.sound.MachineSounds;
import cn.academy.crafting.MetalFormerRecipes;
import cn.academy.crafting.MetalFormerRecipes.RecipeObject;
import cn.academy.energy.IFConstants;
import cn.academy.item.ItemMeta;
import cn.academy.support.EnergyItemHelper;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkMessage.NullablePar;
import cn.lambdalib2.s11n.network.NetworkS11nType;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.Side;
import net.minecraft.block.BlockState;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 */
public class TileMetalFormer extends TileReceiverBase implements SidedInventory {

    @Override
    public int[] getAvailableSlots(Direction side) {
        switch(side) {
            case DOWN:
                return new int[]{SLOT_OUT, SLOT_BATTERY};
            case UP:
                return new int[]{SLOT_IN};
            default:
                return new int[]{SLOT_BATTERY};
        }
    }

    @Override
    public boolean canInsert(int index, ItemStack itemStackIn, Direction direction) {
        return isValid(index, itemStackIn);
    }

    @Override
    public boolean canExtract(int index, ItemStack stack, Direction direction) {
        return direction.getId() == 0;
    }

    @NetworkS11nType
    public enum Mode {
        PLATE, INCISE, ETCH, REFINE;

        public final Identifier texture;
        Mode() {
            texture = Identifier.of(
                    "academy:textures/guis/icons/icon_former_" +
                    this.toString().toLowerCase() + ".png");
        }
    };

    public static final int
        SLOT_IN = 0,
        SLOT_OUT = 1,
        SLOT_BATTERY = 2;

    public static final int
        WORK_TICKS = 60;

    public static final double
        CONSUME_PER_TICK = 13.3;

    // Available in both sides.
    public Mode mode = Mode.PLATE;
    public RecipeObject current;

    public int workCounter;
    public int updateCounter;

    public TileMetalFormer(BlockPos pos, BlockState state) {
        super(ACTileEntities.METAL_FORMER, pos, state, "metal_former", 3, 3000, IFConstants.LATENCY_MK1);
    }

    @Override
    public void update() {
        super.update();

        World world = getWorld();
        if(!world.isClient) {
            if(current != null) {
                // Process recipe
                if(!isActionBlocked() && this.pullEnergy(CONSUME_PER_TICK) == CONSUME_PER_TICK) {
                    ++workCounter;
                    if(workCounter == WORK_TICKS) { // Finish the job.
                        ItemStack inputSlot = this.getStack(SLOT_IN);
                        ItemStack outputSlot = this.getStack(SLOT_OUT);
                        inputSlot.decrement(current.input.getCount());
                        if(inputSlot.getCount() == 0)
                            this.setStack(SLOT_IN, ItemStack.EMPTY);

                        if(!outputSlot.isEmpty())
                            outputSlot.increment(current.output.getCount());
                        else
                            this.setStack(SLOT_OUT, current.output.copy());

                        current = null;
                        workCounter = 0;
                    }
                } else {
                    current = null;
                    workCounter = 0;
                }
            } else {
                if(++workCounter == 5) {
                    current = MetalFormerRecipes.INSTANCE.getRecipe(this.getStack(SLOT_IN), mode);
                    workCounter = 0;
                }
            }

            /* Process energy in/out */ {
                ItemStack stack = this.getStack(SLOT_BATTERY);
                if(!stack.isEmpty() && EnergyItemHelper.isSupported(stack)) {
                    double gain = EnergyItemHelper
                            .pull(stack, Math.min(getMaxEnergy() - getEnergy(), getBandwidth()), false);
                    this.injectEnergy(gain);
                }
            }

            if(++updateCounter == 10) {
                updateCounter = 0;
                sync();
            }
        } else {
            updateSounds();
        }
    }

    // Cycle the mode. should be only called in SERVER.
    public void cycleMode(int delta) {
        int nextOrd = mode.ordinal() + delta;
        if (nextOrd >= Mode.values().length) nextOrd = 0;
        else if (nextOrd < 0) nextOrd = Mode.values().length - 1;

        mode = Mode.values()[nextOrd];
        sync();
    }

    // SERVER only
    private void sync() {
        NetworkMessage.sendToAllAround(
                TargetPoints.convert(this, 12),
                this, "sync",
                workCounter, current, mode
        );
    }

    private boolean isActionBlocked() {
        if(current == null) {
            return true;
        }

        ItemStack inputSlot = this.getStack(SLOT_IN), outputSlot = this.getStack(SLOT_OUT);
        return !(current.accepts(inputSlot, mode) &&
            (outputSlot.isEmpty() ||
            (outputSlot.getItem() == current.output.getItem() &&
            ItemMeta.get(outputSlot) == ItemMeta.get(current.output) &&
            outputSlot.getCount() + current.output.getCount() <= outputSlot.getMaxCount())));
    }

    public boolean isWorkInProgress() {
        return current != null && !isActionBlocked();
    }

    public double getWorkProgress() {
        return isWorkInProgress() ? (double) workCounter / WORK_TICKS : 0;
    }

    @Listener(channel="sync", side=Side.CLIENT)
    private void syncData(int counter, @NullablePar RecipeObject recipe, Mode mode) {
        this.workCounter = counter;
        this.current = recipe;
        this.mode = mode;
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        mode = Mode.values()[nbt.getInt("mode")];
        super.readNbt(nbt, registries);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        nbt.putInt("mode", mode.ordinal());
        super.writeNbt(nbt, registries);
    }

    // --- CLIENT EFFECTS

    private Object sound;

    private void updateSounds() {
        sound = MachineSounds.update(this, sound, isWorkInProgress(), "machine.machine_work", .6f);
    }

}
