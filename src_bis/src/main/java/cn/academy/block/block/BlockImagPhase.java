package cn.academy.block.block;

import cn.academy.block.tileentity.TileImagPhase;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.math.BlockPos;

/**
 * TODO Implement particle and fog effect
 * @author WeAthFolD
 * <p>
 * 1.21: BlockFluidClassic(fluidImagProj, Material.WATER) → FluidBlock (see ACFluids); setQuantaPerBlock(3) is the
 * fluid's level decrease. The original also registered a PlayerInteractEvent.RightClickBlock handler setting a held
 * matter unit to phase liquid when this block was right clicked; a fluid block is never the target of a right click
 * (the player's ray ignores fluids), so it never ran and isn't ported.
 */
public class BlockImagPhase extends FluidBlock implements BlockEntityProvider {

    public BlockImagPhase() {
        // Forge fluid block: water-like block settings, light value of the fluid's luminosity (8)
        super(ACFluids.STILL, AbstractBlock.Settings.create().mapColor(MapColor.WATER_BLUE).replaceable().noCollision()
                .strength(100.0F).pistonBehavior(PistonBehavior.DESTROY).dropsNothing().liquid()
                .sounds(BlockSoundGroup.INTENTIONALLY_EMPTY).luminance(state -> 8));
    }

    @Override
    public MapCodec<FluidBlock> getCodec() {
        return MapCodec.unit(this);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileImagPhase(pos, state);
    }

}
