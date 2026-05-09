package cn.academy.item;

import cn.academy.ability.develop.DeveloperType;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Portable Ability Developer item.
 * Right-click opens the developer GUI (portable version = PORTABLE tier).
 */
public class ItemDeveloper extends Item {

    public static final DeveloperType TYPE = DeveloperType.PORTABLE;

    public ItemDeveloper() {
        super(new Item.Settings().maxCount(1));
    }

    public void afterRegistry() {}

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) {
            openScreen();
        }
        return TypedActionResult.success(user.getStackInHand(hand));
    }

    @Environment(EnvType.CLIENT)
    private static void openScreen() {
        net.minecraft.client.MinecraftClient.getInstance()
            .setScreen(new cn.academy.client.screen.DeveloperScreen());
    }
}
