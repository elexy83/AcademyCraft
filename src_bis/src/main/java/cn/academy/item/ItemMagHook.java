package cn.academy.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Magnetic Hook item — launched by Vector Manipulation ability.
 * TODO: spawn EntityMagHook on right-click.
 */
public class ItemMagHook extends Item {
    public ItemMagHook() { super(new Item.Settings().maxCount(16)); }
    public void afterRegistry() {}

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (!world.isClient) {
            // TODO: spawn EntityMagHook
        }
        return TypedActionResult.success(user.getStackInHand(hand));
    }
}
