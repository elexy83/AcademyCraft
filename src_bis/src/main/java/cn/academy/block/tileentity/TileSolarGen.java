package cn.academy.block.tileentity;

import cn.academy.block.ACTileEntities;
import cn.academy.energy.IFConstants;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: getRenderBoundingBox (the multi block's bounds) is replaced by RenderBlockMulti#rendersOutsideBoundingBox.
 */
public class TileSolarGen extends TileGeneratorBase implements IMultiTile {

    public static final int SLOT_BATTERY = 0;

    public enum SolarStatus {
        STOPPED, WEAK, STRONG
    }

    public TileSolarGen(BlockPos pos, BlockState state) {
        super(ACTileEntities.SOLAR_GEN, pos, state, "solar_generator", 1, 1000, IFConstants.LATENCY_MK2);
    }

    @Override
    public double getGeneration(double required) {
        World world = this.getWorld();
        double brightLev =  canGenerate() ? 1.0 : 0.0;
        brightLev *= world.isRaining() ? 0.2 : 1.0;

        return Math.min(required, brightLev * 3.0);
    }

    public SolarStatus getStatus() {
        World world = getWorld();
        if (canGenerate()) {
            return world.isRaining() ? SolarStatus.WEAK : SolarStatus.STRONG;
        } else {
            return SolarStatus.STOPPED;
        }
    }

    private boolean canGenerate() {
        World world = getWorld();
        long time = world.getTimeOfDay() % 24000;
        boolean isDay = time >= 0 && time <= 12500;
        return isDay && world.isSkyVisible(getPos().add(0, 1, 0));
    }

    // InfoBlockMulti delegates
    InfoBlockMulti info = new InfoBlockMulti(this);

    @Override
    public void update() {
        super.update();
        info.update();

        ItemStack battery = getStack(SLOT_BATTERY);
        if (battery != null) {
            tryChargeStack(battery);
        }
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        info = new InfoBlockMulti(this, tag);
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        info.save(tag);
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
