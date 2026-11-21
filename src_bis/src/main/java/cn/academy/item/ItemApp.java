package cn.academy.item;

import cn.academy.terminal.App;
import cn.academy.terminal.AppRegistry;
import cn.academy.terminal.TerminalData;
import cn.lambdalib2.util.Debug;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The app item: installs its app in the data terminal.
 * @author WeAthFolD
 */
public class ItemApp extends Item {

    private static final Map<String, ItemApp> items = new HashMap<>();

    public static ItemApp getItemForApp(App app) {
        return items.get(app.getName());
    }

    private final String _appName;

    private App _app;

    public ItemApp(String name) { // Ctor is called during class construction, so we can't get app at that time.
        super(new Item.Settings());
        _appName = name;

        items.put(_appName, this);
    }

    private App getApp() {
        if (_app == null) {
            _app = Debug.assertNotNull(AppRegistry.getByName(_appName), () -> "App not found: " + _appName);
        }
        return _app;
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        App app = getApp();
        if(!world.isClient) {
            TerminalData terminalData = TerminalData.get(player);
            if(!terminalData.isTerminalInstalled()) {
                player.sendMessage(Text.translatable("ac.terminal.notinstalled"), false);
            } else if(terminalData.isInstalled(app)) {
                player.sendMessage(
                    Text.translatable("ac.terminal.app_alrdy_installed", Text.translatable(app.getDisplayKey())), false
                );
            } else {
                if(!player.getAbilities().creativeMode)
                    stack.decrement(1);
                terminalData.installApp(app);
                player.sendMessage(
                    Text.translatable("ac.terminal.app_installed", Text.translatable(app.getDisplayKey())), false
                );
            }
        }
        return TypedActionResult.consume(stack);
    }

    /** addInformation of 1.12 */
    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> list, TooltipType type) {
        list.add(Text.literal(getApp().getDisplayName()));
    }

}
