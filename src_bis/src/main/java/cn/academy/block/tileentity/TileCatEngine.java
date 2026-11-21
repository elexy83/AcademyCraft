package cn.academy.block.tileentity;

import cn.academy.block.ACTileEntities;
import cn.lambdalib2.util.TickScheduler;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * Cat Engine!
 * @author WeAthFolD
 */
public class TileCatEngine extends TileGeneratorBase {

    private final TickScheduler scheduler = new TickScheduler();

    // Sync
    int syncTicker;

    // Intrusive render parameters
    public double thisTickGen;
    public double rotation;
    public long lastRender;

    public TileCatEngine(BlockPos pos, BlockState state) {
        super(ACTileEntities.CAT_ENGINE, pos, state, "infinite_generator", 0, 2000, 200);
    }

    @Override
    public void update() {
        super.update();
        scheduler.runTick();
    }

    @Override
    public double getGeneration(double required) {
        return (thisTickGen = Math.min(required, 500));
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries)
    {
        super.writeNbt(tag, registries);
        tag.putDouble("tickGen", thisTickGen);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries)
    {
        super.readNbt(tag, registries);
        thisTickGen = tag.getDouble("tickGen");
    }
}
