package cn.academy.item;

import cn.academy.entity.EntityMagHook;
import cn.lambdalib2.util.SideUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Elec Move Support Hook
 * @author WeathFolD
 * <p>
 * 1.21: the rendering (initClient / onModelBake of the original) is in ItemMagHookClient.
 */
public class ItemMagHook extends Item {

    public ItemMagHook() {
        super(new Item.Settings());
    }

    public void afterRegistry() {
        if (SideUtils.isClient())
            ItemMagHookClient.initClient(this);
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        world.playSound(
            player,
            player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_EGG_THROW,
            SoundCategory.PLAYERS,
            0.5F,
            0.4F / (world.getRandom().nextFloat() * 0.4F + 0.8F)
        );
        if(!world.isClient) {
            world.spawnEntity(new EntityMagHook(player));
            if(!player.getAbilities().creativeMode)
                stack.decrement(1);
        }
        return TypedActionResult.consume(stack);
    }

}
