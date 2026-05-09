package cn.academy.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Tutorial item — opens the tutorial screen on right-click. TODO: tutorial GUI port. */
public class ItemTutorial extends Item {
    public ItemTutorial() { super(new Item.Settings().maxCount(1)); }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) { /* TODO open tutorial screen */ }
        return TypedActionResult.success(user.getStackInHand(hand));
    }
}
