package cn.academy.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Coin item — thrown to trigger Railgun QTE.
 * Right-click spawns an EntityCoinThrowing.
 *
 * Port notes:
 * - EntityCoinThrowing needs to be ported as a custom entity (TODO).
 */
public class ItemCoin extends Item {

    public ItemCoin() {
        super(new Item.Settings().maxCount(64));
    }

    /** Called after registration to set up any post-init hooks. */
    public void afterRegistry() {}

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient) {
            // TODO: spawn EntityCoinThrowing
            // world.spawnEntity(new EntityCoinThrowing(world, user));
            if (!user.getAbilities().creativeMode) stack.decrement(1);
        }
        return TypedActionResult.success(stack);
    }
}
