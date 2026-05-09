package cn.academy.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Terminal application item.
 * Right-click opens a specific terminal app screen.
 * The app is identified by name (e.g. "skill_tree", "freq_transmitter", "media_player").
 *
 * Port notes:
 * - Original used LambdaLib2's terminal/app system with its own GUI framework.
 * - TODO: re-implement terminal GUI using vanilla Screen system.
 */
public class ItemApp extends Item {

    public final String appName;

    public ItemApp(String appName) {
        super(new Item.Settings().maxCount(1));
        this.appName = appName;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) {
            // TODO: open terminal app screen
            // MinecraftClient.getInstance().setScreen(new TerminalAppScreen(appName));
        }
        return TypedActionResult.success(user.getStackInHand(hand));
    }
}
