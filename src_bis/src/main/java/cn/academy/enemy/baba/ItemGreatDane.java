package cn.academy.enemy.baba;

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
 * A Type: Great Dane built from its blueprint, as an item (not part of the original mod): used on a block, it places
 * the robot dog, owned by the player. Its durability is the dog's health (kept when it is picked up), its custom name
 * the dog's name.
 */
public class ItemGreatDane extends Item {

    public static final int MAX_HEALTH = 30;

    public ItemGreatDane() {
        super(new Item.Settings().maxCount(1).maxDamage(MAX_HEALTH));
    }

    /** The item of a dog being picked up: its health and name. */
    public static ItemStack of(EntityGreatDane dog) {
        ItemStack stack = new ItemStack(BabaContent.GREAT_DANE);
        stack.setDamage(MathHelper.clamp(Math.round(dog.getMaxHealth() - dog.getHealth()), 0, MAX_HEALTH - 1));
        if (dog.hasCustomName()) {
            stack.set(DataComponentTypes.CUSTOM_NAME, dog.getCustomName());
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
        EntityGreatDane dog = ACEntities.GREAT_DANE.create(world);
        if (dog == null) {
            return ActionResult.FAIL;
        }
        PlayerEntity player = context.getPlayer();
        float yaw = player != null ? MathHelper.wrapDegrees(player.getYaw() + 180) : 0;
        dog.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        dog.setHeadYaw(yaw);
        dog.setBodyYaw(yaw);
        if (!world.isSpaceEmpty(dog)) {
            return ActionResult.FAIL;
        }
        if (player != null) {
            dog.setTamed(true, true);
            dog.setOwnerUuid(player.getUuid());
        }
        dog.setPersistent();
        ItemStack stack = context.getStack();
        dog.setHealth(Math.max(1, dog.getMaxHealth() - stack.getDamage()));
        if (stack.contains(DataComponentTypes.CUSTOM_NAME)) {
            dog.setCustomName(stack.getName());
        }
        world.spawnEntity(dog);
        world.playSound(null, dog.getX(), dog.getY(), dog.getZ(), SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.NEUTRAL,
                0.6f, 1.6f);
        stack.decrementUnlessCreative(1, player);
        return ActionResult.CONSUME;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        for (int i = 1; i <= 3; ++i) {
            tooltip.add(Text.translatable("item.ac_great_dane.desc" + i).formatted(Formatting.GRAY));
        }
    }

}
