package cn.academy.enemy.baba.world;

import cn.academy.enemy.baba.BabaContent;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Optional;

/**
 * A hideout of Baba Yoshio (not part of the original mod): a fenced container terminal around his truck, guarded by the
 * Type: Mantis and Great Danes (one piece, {@link BabaHideoutPiece}). It sits on fairly flat dry land; the terrain is
 * adapted around it (beard_box in its structure JSON, which also keeps the monsters of the night out of it).
 */
public class BabaHideoutStructure extends Structure {

    public static final MapCodec<BabaHideoutStructure> CODEC = createCodec(BabaHideoutStructure::new);

    public BabaHideoutStructure(Config config) {
        super(config);
    }

    @Override
    protected Optional<StructurePosition> getStructurePosition(Context context) {
        ChunkPos cp = context.chunkPos();
        int size = BabaHideoutPiece.SIZE;
        int x = cp.getCenterX() - size / 2, z = cp.getCenterZ() - size / 2;
        ChunkGenerator gen = context.chunkGenerator();
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int i = 0; i < 9; ++i) {   // its corners, the middles of its sides, its middle
            int px = x + i % 3 * (size / 2), pz = z + i / 3 * (size / 2);
            int h = gen.getHeightOnGround(px, pz, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
            int floor = gen.getHeightOnGround(px, pz, Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig());
            if (h - floor > 1) {
                return Optional.empty(); // water
            }
            min = Math.min(min, h);
            max = Math.max(max, h);
        }
        if (max - min > 7 || min <= gen.getSeaLevel()) {
            return Optional.empty();
        }
        int y = getAverageCornerHeights(context, x, size, z, size) - 1;
        Direction facing = Direction.Type.HORIZONTAL.random(context.random());
        BlockPos pos = new BlockPos(x, y, z);
        return Optional.of(new StructurePosition(pos, collector -> collector.addPiece(new BabaHideoutPiece(x, y, z, facing))));
    }

    @Override
    public StructureType<?> getType() {
        return BabaContent.HIDEOUT_TYPE;
    }

}
