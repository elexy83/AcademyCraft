package cn.academy.item;

import cn.academy.terminal.TerminalData;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Terminal Installer — right-click to install/uninstall a terminal app from a player's device.
 * TODO: full terminal system port.
 */
public class ItemTerminalInstaller extends Item {
    public ItemTerminalInstaller() { super(new Item.Settings().maxCount(1)); }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        TerminalData tData = TerminalData.get(user);
        
        if (tData.isTerminalInstalled()) {
            if (!world.isClient) {
                user.sendMessage(Text.translatable("ac.terminal.alrdy_installed"), false);
            }
        } else {
            if (!world.isClient) {
                if (!user.getAbilities().creativeMode) {
                    stack.decrement(1);
                }
                tData.install(user);
                // TODO: trigger advancement and client effect
            }
        }
        return TypedActionResult.success(stack, world.isClient());
    }
}
