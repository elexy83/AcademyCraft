package cn.academy.block.block;

import cn.academy.ACBlocks;
import cn.academy.AcademyCraft;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.state.StateManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

/**
 * The phase liquid ("imagproj" Forge fluid).
 * <p>
 * 1.21: a FlowableFluid. The Forge fluid's properties: BlockFluidClassic with quantaPerBlock 3 (flows 2 blocks: level
 * decrease 3), viscosity 6000 (tick rate 6000 / 200), no source creation, luminosity 8 (block light), Material.WATER
 * (the fluids are in the minecraft:water fluid tag: swimming, drowning, sponges, lava mixing... like 1.12's
 * Material.WATER checks; 1.12's vanilla bucket picked it up as a water bucket, kept).
 */
public class ACFluids {

    public static final FlowableFluid STILL = new ImagProjFluid.Still();
    public static final FlowableFluid FLOWING = new ImagProjFluid.Flowing();

    // Note: All render effects are implemented by RenderImagPhaseLiquid (the fluid itself is drawn with
    //  "academy:blocks/black", registered client side)
    public static final Fluid fluidImagProj = STILL;

    public static void register() {
        Registry.register(Registries.FLUID, AcademyCraft.id("imagproj"), STILL);
        Registry.register(Registries.FLUID, AcademyCraft.id("flowing_imagproj"), FLOWING);
    }

    public static abstract class ImagProjFluid extends FlowableFluid {

        @Override
        public Fluid getFlowing() {
            return FLOWING;
        }

        @Override
        public Fluid getStill() {
            return STILL;
        }

        @Override
        protected boolean isInfinite(World world) {
            return false;
        }

        @Override
        protected void beforeBreakingBlock(WorldAccess world, BlockPos pos, BlockState state) {
            BlockEntity blockEntity = state.hasBlockEntity() ? world.getBlockEntity(pos) : null;
            Block.dropStacks(state, world, pos, blockEntity);
        }

        @Override
        protected int getMaxFlowDistance(WorldView world) {
            return 4;
        }

        @Override
        protected int getLevelDecreasePerBlock(WorldView world) {
            return 3;
        }

        @Override
        public int getTickRate(WorldView world) {
            return 6000 / 200;
        }

        @Override
        protected float getBlastResistance() {
            return 100.0F;
        }

        @Override
        public Item getBucketItem() {
            return Items.WATER_BUCKET;
        }

        @Override
        protected boolean canBeReplacedWith(FluidState state, BlockView world, BlockPos pos, Fluid fluid,
                                            Direction direction) {
            return direction == Direction.DOWN && !fluid.isIn(FluidTags.WATER);
        }

        @Override
        protected BlockState toBlockState(FluidState state) {
            return ACBlocks.imag_phase.getDefaultState().with(FluidBlock.LEVEL, getBlockStateLevel(state));
        }

        @Override
        public boolean matchesType(Fluid fluid) {
            return fluid == STILL || fluid == FLOWING;
        }

        public static class Still extends ImagProjFluid {
            @Override
            public int getLevel(FluidState state) {
                return 8;
            }

            @Override
            public boolean isStill(FluidState state) {
                return true;
            }
        }

        public static class Flowing extends ImagProjFluid {
            @Override
            protected void appendProperties(StateManager.Builder<Fluid, FluidState> builder) {
                super.appendProperties(builder);
                builder.add(LEVEL);
            }

            @Override
            public int getLevel(FluidState state) {
                return state.get(LEVEL);
            }

            @Override
            public boolean isStill(FluidState state) {
                return false;
            }
        }
    }

}
