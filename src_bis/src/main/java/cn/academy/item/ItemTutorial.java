package cn.academy.item;

import cn.academy.advancements.ACAdvancements;
import cn.academy.client.gui.GuiTutorial;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11nType;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: onItemRightClick was @SideOnly(CLIENT), so a dedicated server kept Item's (nothing): the server side keeps
 * Item's here. (The integrated server also ran it and sent the trigger once more, which changed nothing.)
 * The trigger goes to a static listener: the original sent it to the item instance, which the receiving side
 * rebuilt with the class' constructor (a new item, which 1.21 refuses once the registries are frozen).
 */
@NetworkS11nType
public class ItemTutorial extends Item {

    private static final String MSG_TRIGGER = ".item.tutorial.trigger_advance";

    public ItemTutorial() {
        super(new Item.Settings());
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        if (!world.isClient) {
            return super.use(world, player, hand);
        }
        ItemStack stack = player.getStackInHand(hand);
        GuiTutorial.display();
        NetworkMessage.sendToServer(NetworkMessage.staticCaller(ItemTutorial.class), MSG_TRIGGER, player);
        return TypedActionResult.consume(stack);
    }

    @Listener(channel=MSG_TRIGGER, side = Side.SERVER)
    private static void onTrigger(PlayerEntity player)
    {
        ACAdvancements.trigger(player, ACAdvancements.open_misaka_cloud.ID);
    }

}
