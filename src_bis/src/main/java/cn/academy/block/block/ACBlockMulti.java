package cn.academy.block.block;

import cn.lambdalib2.multiblock.BlockMulti;
import cn.lambdalib2.util.StackUtils;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 */
public abstract class ACBlockMulti extends BlockMulti {

    public ACBlockMulti(Settings settings) {
        super(settings);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, BlockState state) {
        if(!world.isClient) {
            BlockEntity te = world.getBlockEntity(pos);
            if(te instanceof Inventory) {
                StackUtils.dropItems(world, pos, (Inventory) te);
            }
        }
        super.breakBlock(world, pos, state);
    }

}
