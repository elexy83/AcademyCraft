package cn.academy.item;

import cn.academy.Resources;
import cn.academy.entity.EntityCoinThrowing;
import cn.academy.event.CoinThrowEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.TickEvent.PlayerTickEvent;
import cn.lambdalib2.util.SideUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author KSkun
 */
public class ItemCoin extends Item {

    // Key: PlayerName
    private static Map<String, EntityCoinThrowing> client = new HashMap<>(), server = new HashMap<>();

    public ItemCoin() {
        super(new Item.Settings());
        MinecraftForge.EVENT_BUS.register(this);
    }

    public void afterRegistry() {
        if (SideUtils.isClient())
            ItemCoinClient.initClient(this);
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent event) {
        PlayerEntity player = event.player;
        Map<String, EntityCoinThrowing> map = getMap(player);
        EntityCoinThrowing etc = getPlayerCoin(player);
        if (etc != null) {
            if (etc.isRemoved() ||
                    !etc.getWorld().getRegistryKey().equals(player.getWorld().getRegistryKey())) {
                map.remove(player.getName().getString());
            }
        }
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);

        if (getPlayerCoin(player) != null) {
            return new TypedActionResult<>(net.minecraft.util.ActionResult.PASS, stack);
        }

        EntityCoinThrowing etc = new EntityCoinThrowing(player, stack);

        world.spawnEntity(etc);
        player.playSound(Resources.sound("entity.flipcoin"), 0.5f, 1.0f);
        setPlayerCoin(player, etc);

        MinecraftForge.EVENT_BUS.post(new CoinThrowEvent(player, etc));
        if (!player.getAbilities().creativeMode) {
            stack.setCount(stack.getCount() - 1);
        }
        return new TypedActionResult<>(net.minecraft.util.ActionResult.SUCCESS, stack);
    }

    public static EntityCoinThrowing getPlayerCoin(PlayerEntity player) {
        EntityCoinThrowing etc = getMap(player).get(player.getName().getString());
        if (etc != null && !etc.isRemoved())
            return etc;
        return null;
    }

    public static void setPlayerCoin(PlayerEntity player, EntityCoinThrowing etc) {
        Map<String, EntityCoinThrowing> map = getMap(player);
        map.put(player.getName().getString(), etc);
    }

    private static Map<String, EntityCoinThrowing> getMap(PlayerEntity player) {
        return player.getWorld().isClient ? client : server;
    }

}
