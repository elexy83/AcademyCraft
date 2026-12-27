package cn.academy.enemy.baba.world;

import cn.academy.enemy.baba.BabaContent;
import cn.academy.enemy.baba.EntityMantis;
import cn.academy.entity.ACEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.ShiftableStructurePiece;
import net.minecraft.structure.StructureContext;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;

/**
 * The hideout of Baba Yoshio, like the container terminal where Misaka Mikoto destroyed the Type: Mantis (Railgun T, ep. 6): puts a
 * {@link HideoutYard} in the world, on a stone foundation, with those who live there: the Mantis in the middle of the yard and three Great Danes
 * before the truck. The rear door of the truck opens when the Mantis is destroyed, and Baba appears in the trailer then (see EntityMantis).
 */
public class BabaHideoutPiece extends ShiftableStructurePiece {

    public static final int SIZE = HideoutYard.SIZE;

    private static final BlockState AIR = Blocks.AIR.getDefaultState(), FOUNDATION = Blocks.STONE.getDefaultState();

    public BabaHideoutPiece(int x, int y, int z, Direction facing) {
        super(BabaContent.HIDEOUT_PIECE, x, y, z, SIZE, HideoutYard.HEIGHT, SIZE, facing);
    }

    public BabaHideoutPiece(NbtCompound nbt) {
        super(BabaContent.HIDEOUT_PIECE, nbt);
    }

    @Override
    protected void writeNbt(StructureContext context, NbtCompound nbt) {
        super.writeNbt(context, nbt);
    }

    @Override
    public void generate(StructureWorldAccess world, StructureAccessor accessor, ChunkGenerator gen, Random random, BlockBox box,
                         ChunkPos chunkPos, BlockPos pivot) {
        // (a hideout that the world knew before the terminal keeps its size, and its yard)
        HideoutYard yard = width == HideoutYard.FIRST_SIZE ? HideoutYard.first() : HideoutYard.terminal();
        for (int x = 0; x < yard.size; ++x) {
            for (int z = 0; z < yard.size; ++z) {
                BlockPos foot = offsetPos(x, 0, z).toImmutable();
                if (!box.contains(foot)) {
                    continue;   // in another chunk
                }
                BlockState above = AIR;
                for (int y = yard.height - 1; y >= 0; --y) {
                    BlockState s = joined(yard, world, foot.up(y), above, x, y, z);
                    // in the states of a piece, the north is on the side of the larger z
                    addBlock(world, s.mirror(BlockMirror.LEFT_RIGHT), x, y, z, box);
                    above = s;
                }
                fillDownwards(world, FOUNDATION, x, -1, z, box);
            }
        }
        // ---- its guards and its master
        ServerWorld sw = world.toServerWorld();
        for (BlockPos p : yard.dogs) {
            spawn(world, box, () -> ACEntities.GREAT_DANE.create(sw), p);
        }
        // Baba Yoshio only appears in his truck when the Mantis is destroyed (see EntityMantis)
        BlockPos home = offset(yard.home), door = offset(yard.door), baba = offset(yard.baba);
        spawn(world, box, () -> {
            EntityMantis mantis = ACEntities.MANTIS.create(sw);
            if (mantis != null) {
                mantis.setHome(home, door, baba);
            }
            return mantis;
        }, yard.home);
    }

    /**
     * Bars and walls reach what stands next to them in the yard, as in the game (it would only join them later, and the world can't tell yet: the
     * next chunk may be empty). above: what is on it, joined.
     */
    private static BlockState joined(HideoutYard yard, StructureWorldAccess world, BlockPos at, BlockState above, int x, int y, int z) {
        BlockState s = yard.get(x, y, z);
        if (s.getBlock() instanceof PaneBlock || s.getBlock() instanceof WallBlock) {
            for (Direction d : Direction.Type.HORIZONTAL) {
                s = s.getStateForNeighborUpdate(d, yard.get(x + d.getOffsetX(), y, z + d.getOffsetZ()), world, at, at.offset(d));
            }
            s = s.getStateForNeighborUpdate(Direction.UP, above, world, at, at.up());
        }
        return s;
    }

    private BlockPos offset(BlockPos local) {
        return offsetPos(local.getX(), local.getY(), local.getZ()).toImmutable();
    }

    /** Spawns a mob of the hideout (persistent) at a local position, in the chunk that holds it. */
    private void spawn(StructureWorldAccess world, BlockBox box, java.util.function.Supplier<? extends MobEntity> create, BlockPos local) {
        BlockPos pos = offset(local);
        if (!box.contains(pos)) {
            return;
        }
        MobEntity mob = create.get();
        if (mob == null) {
            return;
        }
        mob.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, world.getRandom().nextFloat() * 360, 0);
        mob.initialize(world, world.getLocalDifficulty(pos), SpawnReason.STRUCTURE, null);
        mob.setPersistent();
        world.spawnEntityAndPassengers(mob);
    }

}
