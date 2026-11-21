package cn.academy.block.tileentity;

import cn.academy.ACItems;
import cn.academy.block.ACTileEntities;
import cn.academy.block.block.ACFluids;
import cn.academy.block.container.ContainerPhaseGen;
import cn.academy.energy.IFConstants;
import cn.academy.item.ItemMatterUnit;
import cn.lambdalib2.fluids.FluidStack;
import cn.lambdalib2.fluids.FluidTank;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: Forge's IFluidHandler (fill / drain) is kept as plain methods over the Forge-like {@link FluidTank}.
 */
public class TilePhaseGen extends TileGeneratorBase {

    // 废话~~~
    public static final int
        SLOT_LIQUID_IN = ContainerPhaseGen.SLOT_LIQUID_IN,
        SLOT_LIQUID_OUT = ContainerPhaseGen.SLOT_LIQUID_OUT,
        SLOT_OUTPUT = ContainerPhaseGen.SLOT_OUTPUT;

    static final int CONSUME_PER_TICK = 100;
    static final double GEN_PER_MB = 0.5;

    int untilSync;

    public TilePhaseGen(BlockPos pos, BlockState state) {
        super(ACTileEntities.PHASE_GEN, pos, state, "phase_gen", 3, 6000, IFConstants.LATENCY_MK1);
    }

    @Override
    public double getGeneration(double required) {
        int maxDrain = (int) Math.min(CONSUME_PER_TICK, required / GEN_PER_MB);
        FluidStack fs = tank.drain(maxDrain, true);
        return fs == null ? 0 : fs.amount * GEN_PER_MB;
    }

    @Override
    public void update() {
        super.update();

        if(!getWorld().isClient) {
            if(++untilSync == 10) {
                untilSync = 0;
                sync();
            }

            ItemStack stack;
            { // Sink in liquid
                stack = getStack(SLOT_LIQUID_IN);

                if(!stack.isEmpty() && isPhaseLiquid(stack) && isOutputSlotAvailable() &&
                        (getTankSize() - getLiquidAmount() > PER_UNIT)) {

                    if(stack.getCount() > 0) {
                        tank.fill(new FluidStack(ACFluids.fluidImagProj, PER_UNIT), true);
                        stack.decrement(1);
                    }

                    ItemStack output = getStack(SLOT_LIQUID_OUT);
                    if(!output.isEmpty()) {
                        output.increment(1);
                    } else {
                        this.setStack(SLOT_LIQUID_OUT,
                            ACItems.matter_unit.create(ItemMatterUnit.MAT_NONE));
                    }
                }
            }

            { // Output energy
                stack = getStack(SLOT_OUTPUT);
                if(!stack.isEmpty())
                    this.tryChargeStack(stack);
            }
        }
    }

    // Fluid handling
    static final int TANK_SIZE = 8000;
    static final int PER_UNIT = 1000;

    protected FluidTank tank = new FluidTank(TANK_SIZE);

    public int getLiquidAmount() {
        return tank.getFluidAmount();
    }

    public int getTankSize() {
        return tank.getCapacity();
    }

    public int fill(FluidStack resource, boolean doFill) {
        if(resource.getFluid() != ACFluids.fluidImagProj) {
            return 0;
        }
        return tank.fill(resource, doFill);
    }

    public FluidStack drain(FluidStack resource,
            boolean doDrain) {
        if (resource.getFluid() != ACFluids.fluidImagProj)
            return null;
        return tank.drain(resource.amount, doDrain);
    }

    public FluidStack drain(int maxDrain, boolean doDrain) {
        return tank.drain(maxDrain, doDrain);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        tank.readFromNBT(tag);
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tank.writeToNBT(tag);
    }

    private void sync() {
        NbtCompound nbt = new NbtCompound();
        writeNbt(nbt, SideUtils.getRegistries());
        NetworkMessage.sendToAllAround(TargetPoints.convert(this, 15), this, "MSG_INFO_SYNC", nbt);
    }

    @NetworkMessage.Listener(channel="MSG_INFO_SYNC", side= Side.CLIENT)
    private void onSync(NbtCompound nbt)
    {
        readNbt(nbt, SideUtils.getRegistries());
    }

    private boolean isPhaseLiquid(ItemStack stack) {
        return stack.getItem() == ACItems.matter_unit &&
                ACItems.matter_unit.getMaterial(stack) == ItemMatterUnit.MAT_PHASE_LIQUID;
    }

    private boolean isOutputSlotAvailable() {
        ItemStack stack = getStack(SLOT_LIQUID_OUT);
        return stack.isEmpty() || (stack.getItem() == ACItems.matter_unit &&
                ACItems.matter_unit.getMaterial(stack) == ItemMatterUnit.MAT_NONE && stack.getCount() < stack.getMaxCount());
    }

}
