/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.util;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;

/**
 * Port of LambdaLib2 BlockSelectors.
 */
public class BlockSelectors {

    public static final IBlockSelector
    filNothing = (world, x, y, z, block) -> block != Blocks.AIR,

    // 1.12: collision box != NULL_AABB && canCollideCheck(state, false)
    // 1.21: non-empty collision shape (fluids/air have none)
    filNormal = (world, x, y, z, block) -> {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = world.getBlockState(pos);
        return !state.getCollisionShape(world, pos).isEmpty();
    },

    filEverything = (world, x, y, z, block) -> false,

    filReplacable = (world, x, y, z, block) -> !world.getBlockState(new BlockPos(x, y, z)).isReplaceable();

}
