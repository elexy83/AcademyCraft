package cn.academy.item;

import cn.academy.advancements.ACAdvancements;
import cn.academy.client.auxgui.TerminalInstallEffect;
import cn.academy.terminal.TerminalData;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11nType;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 */
@NetworkS11nType
public class ItemTerminalInstaller extends Item  {

    public ItemTerminalInstaller() {
        // bFull3D = true; maxStackSize = 1
        super(new Item.Settings().maxCount(1));
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        TerminalData tData = TerminalData.get(player);
        if(tData.isTerminalInstalled()) {
            if(!world.isClient)
                player.sendMessage(Text.translatable("ac.terminal.alrdy_installed"), false);
        } else {
            if(!world.isClient) {
                if(!player.getAbilities().creativeMode)
                    stack.setCount(stack.getCount() - 1);
                tData.install();
                ACAdvancements.trigger(player, ACAdvancements.terminal_installed.ID);
                NetworkMessage.sendTo(player, NetworkMessage.staticCaller(ItemTerminalInstaller.class), "install");
            }
        }
        return TypedActionResult.consume(stack);
    }

    @Listener(channel="install", side=Side.CLIENT)
    private static void install() {
        TerminalInstallEffect.play();
    }

}
