package cn.academy.robot;

import cn.academy.entity.ACEntities;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/**
 * A cleaning robot as an item (not part of the original mod): used on a block, it places the robot there (its cleaning
 * zone), owned by the player. Its custom name is the robot's name.
 */
public class ItemCleaningRobot extends Item {

    public ItemCleaningRobot() {
        super(new Item.Settings().maxCount(16));
    }

    /** The item of a robot being picked up (its name). */
    public static ItemStack of(EntityCleaningRobot robot) {
        ItemStack stack = new ItemStack(SecurityRobotContent.CLEANING_ROBOT);
        if (robot.hasCustomName()) {
            stack.set(DataComponentTypes.CUSTOM_NAME, robot.getCustomName());
        }
        return stack;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (!(context.getWorld() instanceof ServerWorld world)) {
            return ActionResult.SUCCESS;
        }
        BlockPos pos = context.getBlockPos();
        BlockPos at = world.getBlockState(pos).getCollisionShape(world, pos).isEmpty() ? pos : pos.offset(context.getSide());
        EntityCleaningRobot robot = ACEntities.CLEANING_ROBOT.create(world);
        if (robot == null) {
            return ActionResult.FAIL;
        }
        PlayerEntity player = context.getPlayer();
        float yaw = player != null ? MathHelper.wrapDegrees(player.getYaw() + 180) : 0;
        robot.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        robot.setHeadYaw(yaw);
        robot.setBodyYaw(yaw);
        if (!world.isSpaceEmpty(robot)) {
            return ActionResult.FAIL;
        }
        robot.place(player);
        ItemStack stack = context.getStack();
        if (stack.contains(DataComponentTypes.CUSTOM_NAME)) {
            robot.setCustomName(stack.getName());
        }
        world.spawnEntity(robot);
        world.playSound(null, robot.getX(), robot.getY(), robot.getZ(), SoundEvents.BLOCK_METAL_PLACE,
                SoundCategory.NEUTRAL, 0.8f, 1.2f);
        stack.decrementUnlessCreative(1, player);
        return ActionResult.CONSUME;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        for (int i = 1; i <= 3; ++i) {
            tooltip.add(Text.translatable("item.ac_cleaning_robot.desc" + i).formatted(Formatting.GRAY));
        }
    }

}
