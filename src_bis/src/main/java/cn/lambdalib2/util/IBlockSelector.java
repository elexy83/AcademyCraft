package cn.lambdalib2.util;

import net.minecraft.block.Block;
import net.minecraft.world.World;

/**
 * Port of LambdaLib2 IBlockSelector.
 */
public interface IBlockSelector {

    boolean accepts(World world, int x, int y, int z, Block block);

}
