package cn.lambdalib2.util;

import cn.academy.item.ItemMeta;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

/**
 * Port of LambdaLib2 PlayerUtils.
 */
public class PlayerUtils {

    /**
     * Merge the stack into the player's main inventory (armor slots excluded).
     * @return how many items are left
     */
    public static int mergeStackable(PlayerInventory inv, ItemStack stack) {
        for (int i = 0; i < inv.main.size() && stack.getCount() > 0; ++i) {
            ItemStack is = inv.getStack(i);
            if (is != null && !is.isEmpty() && StackUtils.isStackDataEqual(stack, is) && ItemMeta.get(is) == ItemMeta.get(stack)) {
                is.increment(stack.getCount());
                int left = Math.max(0, is.getCount() - is.getMaxCount());
                stack.setCount(left);
                is.decrement(left);
            }
        }
        if (stack.getCount() > 0) {
            int id = inv.getEmptySlot();
            if (id == -1) {
                return stack.getCount();
            }
            inv.setStack(id, stack.copy());
            return 0;
        }
        return 0;
    }

    public static int getSlotByStack(ItemStack item, PlayerEntity player) {
        return player.getInventory().getSlotWithStack(item);
    }

    public static void sendChat(PlayerEntity ics, String message, Object... pars) {
        ics.sendMessage(Text.translatable(message, pars));
    }

    /** ICommandSender#sendMessage of 1.12: sent to the sender whatever the sendCommandFeedback game rule. */
    public static void sendChat(ServerCommandSource ics, String message, Object... pars) {
        ics.sendMessage(Text.translatable(message, pars));
    }

}
