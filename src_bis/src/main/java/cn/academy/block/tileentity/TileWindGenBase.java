package cn.academy.block.tileentity;

import cn.academy.ACBlocks;
import cn.academy.block.ACTileEntities;
import cn.academy.block.WindGeneratorConsts;
import cn.academy.energy.IFConstants;
import cn.academy.energy.api.IFItemManager;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.TickScheduler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: getRenderBoundingBox (the multi block's bounds) is replaced by RenderBlockMulti#rendersOutsideBoundingBox.
 */
public class TileWindGenBase extends TileGeneratorBase implements IMultiTile {

    public static double MAX_GENERATION_SPEED = 15;

    public enum Completeness {
        BASE_ONLY, NO_TOP, COMPLETE, COMPLETE_NOT_WORKING
    }

    private static final IFItemManager itemManager = IFItemManager.instance;

    // CLIENT STATES
    private TileWindGenMain mainTile;
    private boolean noObstacle;
    private Completeness completeness = Completeness.BASE_ONLY;

    private TickScheduler scheduler = new TickScheduler();

    {
        scheduler.every(10).run(() -> {
            updateMainTile();
            noObstacle = (mainTile != null && mainTile.noObstacle);
        });
    }

    public TileWindGenBase(BlockPos pos, BlockState state) {
        super(ACTileEntities.WINDGEN_BASE, pos, state, "windgen_base", 1, 20000, IFConstants.LATENCY_MK3);
    }

    @Override
    public double getGeneration(double required) {
        double sim = getSimulatedGeneration();
        return Math.min(required, sim);
    }

    // TODO: Improve the fomula?
    public double getSimulatedGeneration() {
        if(shouldGenerate()) {
            int y = mainTile.getPos().getY();
            double heightFactor = MathUtils.lerp(0.5, 1,
                MathUtils.clampd(0, 1, (y - 70.0) / 90.0));
            return heightFactor * MAX_GENERATION_SPEED;
        } else {
            return 0.0;
        }
    }

    private void updateChargeOut() {
        ItemStack stack = this.getStack(0);
        if (stack != null) {
            tryChargeStack(stack);
        }
    }

    // InfoBlockMulti delegates
    private InfoBlockMulti info = new InfoBlockMulti(this);

    @Override
    public void update() {
        super.update();
        info.update();
        scheduler.runTick();
        updateChargeOut();
    }

    public boolean isComplete() {
        return completeness == Completeness.COMPLETE;
    }

    public Completeness getCompleteness() {
        if (completeness == Completeness.COMPLETE) {
            return shouldGenerate() ? Completeness.COMPLETE : Completeness.COMPLETE_NOT_WORKING;
        } else {
            return completeness;
        }
    }

    private boolean shouldGenerate() {
        return completeness == Completeness.COMPLETE && mainTile.noObstacle && mainTile.isFanInstalled();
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

    private void updateMainTile() {
        int pillars = 0;

        TileWindGenMain mainTile;
        Completeness comp;

        BlockPos p = getPos();
        for(int y = getPos().getY() + 2; ; ++y) {
            BlockPos pos = new BlockPos(p.getX(), y, p.getZ());
            BlockEntity te = world.getBlockEntity(pos);
            Block block = world.getBlockState(pos).getBlock();

            if(block == ACBlocks.windgen_pillar) {
                ++pillars;
                if(pillars > WindGeneratorConsts.MAX_PILLARS) {
                    comp = Completeness.NO_TOP;
                    mainTile = null;
                    break;
                }
            } else if(te instanceof TileWindGenMain) {
                TileWindGenMain gen = (TileWindGenMain) te;
                if(gen.getBlockInfo().getSubID() == 0 && pillars >= WindGeneratorConsts.MIN_PILLARS) {
                    mainTile = gen;
                    comp = Completeness.COMPLETE;
                    break;
                } else {
                    comp = Completeness.NO_TOP;
                    mainTile = null;
                    break;
                }
            } else {
                comp = pillars < WindGeneratorConsts.MIN_PILLARS ? Completeness.BASE_ONLY : Completeness.NO_TOP;
                mainTile = null;
                break;
            }
        }

        this.mainTile = mainTile;
        this.completeness = comp;
    }
}
