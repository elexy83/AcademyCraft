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
 * A security robot as an item (not part of the original mod): used on a block, it places the robot, owned by the
 * player. Its durability is the robot's health (kept when it is picked up), its custom name the robot's name.
 */
public class ItemSecurityRobot extends Item {

    public static final int MAX_HEALTH = 40;

    public ItemSecurityRobot() {
        super(new Item.Settings().maxCount(1).maxDamage(MAX_HEALTH));
    }

    /** The item of a robot being picked up: its health and name. */
    public static ItemStack of(EntitySecurityRobot robot) {
        ItemStack stack = new ItemStack(SecurityRobotContent.SECURITY_ROBOT);
        stack.setDamage(MathHelper.clamp(Math.round(robot.getMaxHealth() - robot.getHealth()), 0, MAX_HEALTH - 1));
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
        EntitySecurityRobot robot = ACEntities.SECURITY_ROBOT.create(world);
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
        if (player != null) {
            robot.setTamed(true, true);
            robot.setOwnerUuid(player.getUuid());
        }
        robot.setPersistent();
        ItemStack stack = context.getStack();
        robot.setHealth(Math.max(1, robot.getMaxHealth() - stack.getDamage()));
        if (stack.contains(DataComponentTypes.CUSTOM_NAME)) {
            robot.setCustomName(stack.getName());
        }
        world.spawnEntity(robot);
        world.playSound(null, robot.getX(), robot.getY(), robot.getZ(), SoundEvents.BLOCK_PISTON_CONTRACT,
                SoundCategory.NEUTRAL, 0.6f, 1.6f);
        stack.decrementUnlessCreative(1, player);
        return ActionResult.CONSUME;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        for (int i = 1; i <= 3; ++i) {
            tooltip.add(Text.translatable("item.ac_security_robot.desc" + i).formatted(Formatting.GRAY));
        }
    }

}
