package cn.lambdalib2.fluids;

import net.minecraft.fluid.Fluid;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Stand-in for Forge 1.12's net.minecraftforge.fluids.FluidStack: a fluid and an amount in mB (1000 per bucket).
 * The fluid is the still fluid of 1.21 (Forge's Fluid object).
 */
public class FluidStack {

    private final Fluid fluid;
    public int amount;

    public FluidStack(Fluid fluid, int amount) {
        this.fluid = fluid;
        this.amount = amount;
    }

    public FluidStack(FluidStack stack, int amount) {
        this(stack.fluid, amount);
    }

    public Fluid getFluid() {
        return fluid;
    }

    /** Same fluid (Forge also compared the stack tags, never used by AcademyCraft). */
    public boolean isFluidEqual(FluidStack other) {
        return other != null && fluid == other.fluid;
    }

    public FluidStack copy() {
        return new FluidStack(fluid, amount);
    }

    public NbtCompound writeToNBT(NbtCompound nbt) {
        nbt.putString("FluidName", Registries.FLUID.getId(fluid).toString());
        nbt.putInt("Amount", amount);
        return nbt;
    }

    /** @return the stack, or null if the tag has no (known) fluid */
    public static FluidStack loadFluidStackFromNBT(NbtCompound nbt) {
        if (nbt == null) {
            return null;
        }
        if (!nbt.contains("FluidName", NbtElement.STRING_TYPE)) {
            return null;
        }
        Identifier id = Identifier.tryParse(nbt.getString("FluidName"));
        if (id == null || !Registries.FLUID.containsId(id)) {
            return null;
        }
        return new FluidStack(Registries.FLUID.get(id), nbt.getInt("Amount"));
    }

}
