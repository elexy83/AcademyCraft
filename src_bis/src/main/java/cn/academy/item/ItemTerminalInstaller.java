package cn.academy.item;

import cn.academy.datapart.AbilityData;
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
}
