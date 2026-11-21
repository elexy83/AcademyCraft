package cn.academy.worldgen;

import cn.academy.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/**
 * Phase liquid lakes: WorldGenPhaseLiq (the generator) and PhaseLiquidGenerator (its IWorldGenerator: 30% of the
 * overworld chunks) of the original.
 * <p>
 * 1.21: a feature placed once per chunk without placement modifiers (its origin is the chunk's minimum corner); the
 * chance and the position are PhaseLiquidGenerator's. Material checks: isLiquid → a fluid state, isSolid → isSolid.
 * The original's grass / mycelium conversion required the light value of dirt to be positive, so it never ran and
 * isn't ported.
 */
public class WorldGenPhaseLiq extends Feature<DefaultFeatureConfig> {

    private Block theBlock;

    public WorldGenPhaseLiq() {
        super(DefaultFeatureConfig.CODEC);
        this.theBlock = ACBlocks.imag_phase;
    }

    /** PhaseLiquidGenerator#generate */
    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        if (!WorldGenInit.GENERATE_PHASE_LIQUID) {
            return false;
        }
        Random random = context.getRandom();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        if (random.nextDouble() < 0.3) {
            // 1.12 decorated chunk (X, Z) at +8 (the population area of X..X+1, Z..Z+1); 1.21 features stay around the
            // decorated chunk (its 3x3 neighbourhood): the +8 offset is dropped, like vanilla's LakeFeature did
            // (WorldGenLakes of 1.12), so that the lake and its biome lookups stay in the region.
            return generate(context.getWorld(), random,
                new BlockPos(chunk.x * 16 + random.nextInt(16), 5 + random.nextInt(30), chunk.z * 16 + random.nextInt(16))
            );
        }
        return false;
    }

    public boolean generate(StructureWorldAccess world, Random random, BlockPos pos) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (x -= 8, z -= 8; y > 5 && world.isAir(new BlockPos(x, y, z)); --y)
            ; // Find a non-air-block as origin to generate.

        if (y <= 4)
            return false;

        y -= 4;
        boolean[] buffer = new boolean[2048];

        for (int i = 0, loops = random.nextInt(4) + 4; i < loops; ++i) {
            double d0 = random.nextDouble() * 6.0D + 3.0D; // 3~9
            double d1 = random.nextDouble() * 4.0D + 2.0D; // 2~6
            double d2 = random.nextDouble() * 6.0D + 3.0D; // 3~9

            double d3 = random.nextDouble() * (14.0D - d0) + 1.0D + d0 / 2.0D;
            double d4 = random.nextDouble() * (4.0D - d1) + 2.0D + d1 / 2.0D;
            double d5 = random.nextDouble() * (14.0D - d2) + 1.0D + d2 / 2.0D;

            for (int j = 1; j < 15; ++j) {
                for (int k = 1; k < 15; ++k) {
                    for (int l = 1; l < 7; ++l) {
                        double d6 = (j - d3) / (d0 / 2.0D);
                        double d7 = (l - d4) / (d1 / 2.0D);
                        double d8 = (k - d5) / (d2 / 2.0D);
                        double d9 = d6 * d6 + d7 * d7 + d8 * d8;

                        if (d9 < 0.6D) {
                            buffer[(j * 16 + k) * 8 + l] = true;
                        }
                    }
                }
            }
        }

        boolean flag;

        for (int i = 0; i < 16; ++i) {
            for (int j2 = 0; j2 < 16; ++j2) {
                for (int j1 = 0; j1 < 8; ++j1) {
                    flag = !buffer[(i * 16 + j2) * 8 + j1] && (i < 15 && buffer[((i + 1) * 16 + j2) * 8 + j1]
                            || i > 0 && buffer[((i - 1) * 16 + j2) * 8 + j1]
                            || j2 < 15 && buffer[(i * 16 + j2 + 1) * 8 + j1]
                            || j2 > 0 && buffer[(i * 16 + (j2 - 1)) * 8 + j1]
                            || j1 < 7 && buffer[(i * 16 + j2) * 8 + j1 + 1]
                            || j1 > 0 && buffer[(i * 16 + j2) * 8 + (j1 - 1)]);

                    if (flag) {
                        BlockPos bpos = new BlockPos(x+i, y+ j1, z + j2);
                        BlockState ibs = world.getBlockState(bpos);

                        if (j1 >= 4 && !ibs.getFluidState().isEmpty()) {
                            return false;
                        }

                        if (j1 < 4 && !ibs.isSolid() && ibs.getBlock() != this.theBlock) {
                            return false;
                        }
                    }
                }
            }
        }

        for (int i1 = 0; i1 < 16; ++i1) {
            for (int j2 = 0; j2 < 16; ++j2) {
                for (int j1 = 0; j1 < 8; ++j1) {
                    if (buffer[(i1 * 16 + j2) * 8 + j1]) {
                        world.setBlockState(new BlockPos(x + i1, y + j1, z + j2),
                                j1 >= 4 ? Blocks.AIR.getDefaultState() : this.theBlock.getDefaultState(), 2);
                    }
                }
            }
        }

        for (int i1 = 0; i1 < 16; ++i1) {
            for (int j2 = 0; j2 < 16; ++j2) {
                BlockPos bPos = new BlockPos(x + i1, y + 4, z + j2);
                if (world.getBiome(bPos).value().canSetIce(world, bPos)) {
                    world.setBlockState(bPos, Blocks.ICE.getDefaultState(), 2);
                }
            }
        }

        return true;
    }
}
