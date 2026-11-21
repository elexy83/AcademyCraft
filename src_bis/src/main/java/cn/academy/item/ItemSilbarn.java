package cn.academy.item;

import cn.academy.entity.EntitySilbarn;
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
 * 1.21: the rendering (initClient / onModelBake of the original) is in ItemSilbarnClient.
 */
public class ItemSilbarn extends Item {

    public ItemSilbarn() {
        super(new Item.Settings());
    }

    public void afterRegistry() {
        if (SideUtils.isClient())
            ItemSilbarnClient.initClient(this);
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        world.playSound(
            player, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_EGG_THROW,
            SoundCategory.PLAYERS,
            0.5F,
            0.4F / (world.getRandom().nextFloat() * 0.4F + 0.8F)
        );
        if(!world.isClient) {
            world.spawnEntity(new EntitySilbarn(player));
        }
        if(!player.getAbilities().creativeMode)
            stack.setCount(stack.getCount()-1);
        return TypedActionResult.consume(stack);
    }

}
