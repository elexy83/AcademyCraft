package cn.academy.item;

import cn.academy.terminal.App;
import cn.academy.terminal.AppRegistry;
import cn.academy.terminal.TerminalData;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

/**
 * Terminal application item.
 * Right-click installs a specific terminal app.
 */
public class ItemApp extends Item {

    public final String appName;
    private App cachedApp;

    public ItemApp(String appName) {
        super(new Item.Settings().maxCount(1));
        this.appName = appName;
    }

    private App getApp() {
        if (cachedApp == null) {
            cachedApp = AppRegistry.getByName(appName);
        }
        return cachedApp;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        App app = getApp();
        
        if (app == null) {
            return TypedActionResult.pass(stack);
        }

        if (!world.isClient) {
            TerminalData terminalData = TerminalData.get(user);
            if (!terminalData.isTerminalInstalled()) {
                user.sendMessage(Text.translatable("ac.terminal.notinstalled"), false);
            } else if (terminalData.isInstalled(app)) {
                user.sendMessage(Text.translatable("ac.terminal.app_alrdy_installed", app.getDisplayName()), false);
            } else {
                if (!user.getAbilities().creativeMode) {
                    stack.decrement(1);
                }
                terminalData.installApp(user, app);
                user.sendMessage(Text.translatable("ac.terminal.app_installed", app.getDisplayName()), false);
            }
        }
        return TypedActionResult.success(stack, world.isClient());
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        App app = getApp();
        if (app != null) {
            tooltip.add(app.getDisplayName());
        }
    }
}
