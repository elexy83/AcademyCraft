package cn.lambdalib2.multiblock;

import cn.lambdalib2.util.Debug;
import cn.lambdalib2.util.ITickable;
import cn.lambdalib2.util.SideUtils;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.util.math.Direction.*;

/**
 * Port of LambdaLib2 BlockMulti: a block made of several sub blocks (each with its own block entity), placed facing
 * the player. The block is invisible; the origin's block entity renderer draws the whole structure.
 */
public abstract class BlockMulti extends Block implements BlockEntityProvider {

    private final List<SubBlockPos> subList = new ArrayList<>();
    List<SubBlockPos>[] buffer;
    private Box[] renderBB = new Box[8];

    // client only
    double[][] rotCenters;

    boolean init = false;

    public static class SubBlockPos {
        public final int dx, dy, dz;

        public SubBlockPos(int _dx, int _dy, int _dz) {
            dx = _dx;
            dy = _dy;
            dz = _dz;
        }
    }

    /**
     * @param settings 1.12 took a Material; isOpaqueCube=false is applied here (nonOpaque).
     */
    public BlockMulti(Settings settings) {
        super(settings.nonOpaque());
        addSubBlock(0, 0, 0);
    }

    public void addSubBlock(int dx, int dy, int dz) {
        if (init) {
            throw new RuntimeException("Trying to add a sub block after block init finished");
        }
        subList.add(new SubBlockPos(dx, dy, dz));
    }

    public void addSubBlock(int[][] data) {
        for (int[] s : data) {
            addSubBlock(s[0], s[1], s[2]);
        }
    }

    public Box getRenderBB(BlockPos pos, Direction dir) {
        if (renderBB[dir.ordinal()] == null) {
            Vec3d[] vecs = new Vec3d[subList.size() * 2];
            for (int i = 0; i < subList.size(); ++i) {
                SubBlockPos rot = rotate(subList.get(i), dir);
                vecs[i * 2] = new Vec3d(rot.dx, rot.dy, rot.dz);
                vecs[i * 2 + 1] = new Vec3d(rot.dx + 1, rot.dy + 1, rot.dz + 1);
            }
            renderBB[dir.ordinal()] = WorldUtils.minimumBounds(vecs);
        }
        Box box = renderBB[dir.ordinal()];
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        return new Box(box.minX + x, box.minY + y, box.minZ + z, box.maxX + x, box.maxY + y,
                box.maxZ + z);
    }

    @SuppressWarnings("unchecked")
    public void finishInit() {
        buffer = new ArrayList[6];
        for (int i = 2; i <= 5; ++i) {
            Direction dir = Direction.values()[i];
            buffer[i] = new ArrayList<>();
            for (SubBlockPos s : subList) {
                buffer[i].add(rotate(s, dir));
            }
        }
        if (SideUtils.isClientEnvironment()) {
            double[] arr = getRotCenter();
            rotCenters = new double[][] { {}, {}, { arr[0], arr[1], arr[2] }, { -arr[0], arr[1], -arr[2] },
                    { arr[2], arr[1], -arr[0] }, { -arr[2], arr[1], arr[0] } };
        }

        init = true;
    }

    private static final Direction[] rotMap = {
        NORTH, // -Z,
        EAST, // +X,
        SOUTH, // +Z,
        WEST // -X
    };

    private static final double[] drMap = { 0, 0, 180, 0, -90, 90 };

    private static final double[][] offsetMap = { { 0, 0 }, // placeholder
            { 0, 0 }, // placeholder
            { 0, 0 }, { 1, 1 }, { 0, 1 }, { 1, 0 } };

    public double[] getPivotOffset(InfoBlockMulti info) {
        return getPivotOffset(info.dir);
    }

    public Direction getRotation(int l) {
        return rotMap[l];
    }

    public double[] getPivotOffset(Direction dir) {
        return offsetMap[dir.ordinal()];
    }

    /** client only */
    public abstract double[] getRotCenter();

    public void setMultiBlock(World world, BlockPos pos, Direction dir) {
        world.setBlockState(pos, Blocks.AIR.getDefaultState());
        BlockState state = this.getDefaultState();
        world.setBlockState(pos, state);
        updateDirInfo(world, pos, dir);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        int l = placer == null ? 0 : MathHelper.floor(placer.getYaw() * 4.0F / 360.0F + 0.5D) & 3;
        Direction dir = rotMap[l];
        updateDirInfo(world, pos, dir);
    }

    private void updateDirInfo(World world, BlockPos pos, Direction dir) {
        BlockEntity te = world.getBlockEntity(pos);
        trySetBlockInfo(te, new InfoBlockMulti(te, dir, 0));

        List<SubBlockPos> rotatedList = buffer[dir.ordinal()];
        for (int i = 1; i < rotatedList.size(); ++i) {
            SubBlockPos sub = rotatedList.get(i);
            BlockPos npos = pos.add(sub.dx, sub.dy, sub.dz);
            world.setBlockState(npos, getDefaultState());
            te = world.getBlockEntity(npos);
            trySetBlockInfo(te, new InfoBlockMulti(te, dir, i));
        }
    }

    private void trySetBlockInfo(BlockEntity te, InfoBlockMulti info) {
        if (te instanceof IMultiTile) {
            info.setLoaded();
            ((IMultiTile) te).setBlockInfo(info);
        }
    }

    /**
     * breakBlock of 1.12: called when this block is removed / replaced.
     */
    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock())) {
            breakBlock(world, pos, state);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    public void breakBlock(World world, BlockPos pos, BlockState state) {
        if (world.isClient)
            return;

        BlockEntity te = world.getBlockEntity(pos);
        if (!(te instanceof IMultiTile)) {
            Debug.error("Didn't find correct tile when breaking a BlockMulti.");
            return;
        }
        InfoBlockMulti info = ((IMultiTile) te).getBlockInfo();
        BlockPos origin = getOrigin(te);
        if (origin == null)
            return;

        List<SubBlockPos> rotatedList = buffer[info.dir.ordinal()];
        for (SubBlockPos sbp : rotatedList) {
            BlockPos p = origin.add(sbp.dx, sbp.dy, sbp.dz);
            if (world.getBlockState(p).isOf(this)) {
                world.setBlockState(p, Blocks.AIR.getDefaultState());
            }
        }
    }

    /**
     * Get the origin TileEntity(position) of a multi block, or null if failed.
     */
    public BlockPos getOrigin(World world, BlockPos pos) {
        return getOrigin(world.getBlockEntity(pos));
    }

    public BlockPos getOrigin(BlockEntity te) {
        BlockEntity ret = getOriginTile(te);
        return ret == null ? null : ret.getPos();
    }

    public BlockEntity getOriginTile(World world, BlockPos pos) {
        BlockEntity now = world.getBlockEntity(pos);
        return getOriginTile(now);
    }

    public BlockEntity getOriginTile(BlockEntity now) {
        if (!(now instanceof IMultiTile)) {
            return null;
        }
        InfoBlockMulti info = ((IMultiTile) now).getBlockInfo();
        if (info == null || !info.isLoaded())
            return null;
        SubBlockPos sbp = buffer[info.dir.ordinal()].get(info.subID);
        return validate(now.getWorld().getBlockEntity(now.getPos().add(-sbp.dx, -sbp.dy, -sbp.dz)));
    }

    public static final SubBlockPos rotate(SubBlockPos s, Direction dir) {
        switch (dir) {
            case EAST:
                return new SubBlockPos(-s.dz, s.dy, s.dx);
            case WEST:
                return new SubBlockPos(s.dz, s.dy, -s.dx);
            case SOUTH:
                return new SubBlockPos(-s.dx, s.dy, -s.dz);
            case NORTH:
                return new SubBlockPos(s.dx, s.dy, s.dz);
            default:
                throw new RuntimeException("Invalid rotate direction");
        }
    }

    double getRotation(InfoBlockMulti info) {
        return drMap[info.dir.ordinal()];
    }

    private BlockEntity validate(BlockEntity te) {
        return te instanceof IMultiTile ? te : null;
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return ITickable.ticker();
    }

}
