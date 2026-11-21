package cn.lambdalib2.multiblock;

import cn.lambdalib2.multiblock.BlockMulti.SubBlockPos;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.List;

/**
 * Port of LambdaLib2 ItemBlockMulti: places a BlockMulti only if every sub block position is replaceable.
 */
public class ItemBlockMulti extends BlockItem {

    public ItemBlockMulti(Block block) {
        super(block, new Item.Settings());
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        PlayerEntity player = context.getPlayer();
        World world = context.getWorld();
        ItemPlacementContext placement = new ItemPlacementContext(context);
        BlockPos pos = placement.getBlockPos();

        if (player != null) {
            BlockMulti bm = (BlockMulti) this.getBlock();
            int l = MathHelper.floor(player.getYaw() * 4.0F / 360.0F + 0.5D) & 3;
            List<SubBlockPos> list = bm.buffer[bm.getRotation(l).ordinal()];
            for (SubBlockPos s : list) {
                BlockPos npos = pos.add(s.dx, s.dy, s.dz);
                BlockState t = world.getBlockState(npos);
                if (!t.isReplaceable()) {
                    return ActionResult.FAIL;
                }
            }
        }

        return super.useOnBlock(context);
    }

}
