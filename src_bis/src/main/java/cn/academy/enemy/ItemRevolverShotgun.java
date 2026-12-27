package cn.academy.enemy;

import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;
import java.util.function.Supplier;

/**
 * The anti-barrier revolver shotgun of the HsPS-15 (not part of the original mod), dropped by them: right click
 * fires a very powerful shell (6 in its drum). The reload key (R, see client.RevolverShotgunKey) fills the drum at
 * any time with anti-barrier shells from the inventory; empty, or sneaking, right click does it too. The bar under
 * it shows the shells left in the drum.
 */
public class ItemRevolverShotgun extends Item {

    public static final int DRUM = 6;
    private static final float DAMAGE = 14;
    /** Cooldowns (ticks): between two shots, and the time a reload takes. */
    private static final int SHOT_TICKS = 12, RELOAD_TICKS = 40;

    private static final String MSG_RELOAD = "reload";

    /** The name of the reload key shown in the tooltip (set by the client, where the key can be changed). */
    public static Supplier<String> reloadKeyName = () -> "R";

    public ItemRevolverShotgun() {
        super(new Item.Settings().maxCount(1));
    }

    public static int getDrum(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt().getInt("Drum");
    }

    public static void setDrum(ItemStack stack, int drum) {
        setDrum(stack, drum, false);
    }

    private static void setDrum(ItemStack stack, int drum, boolean reloaded) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, nbt -> {
            nbt.putInt("Drum", drum);
            if (reloaded) {
                nbt.putBoolean("Reloaded", true);
            } else {
                nbt.remove("Reloaded");
            }
        });
    }

    /** Whether it was reloaded since its last shot: its cooldown is then the one of the reload (for its animation). */
    public static boolean wasReloaded(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt().getBoolean("Reloaded");
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        int drum = getDrum(stack);
        if (drum <= 0 || player.isSneaking() && drum < DRUM) {
            return reload(player, stack) ? TypedActionResult.consume(stack) : TypedActionResult.fail(stack);
        }
        Vec3d look = player.getRotationVec(1);
        if (!world.isClient) {
            EntitySuitShell shell = new EntitySuitShell(world, player, DAMAGE);
            shell.setPosition(player.getEyePos().add(look.multiply(0.6)).add(0, -0.12, 0));
            shell.setVelocity(player, player.getPitch(), player.getYaw(), 0, 3.2f, 0.4f);
            world.spawnEntity(shell);
        } else {
            // the recoil
            player.addVelocity(-look.x * 0.25, 0.04, -look.z * 0.25);
            player.setPitch(player.getPitch() - 4);
        }
        world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
                SoundCategory.PLAYERS, 0.7f, 1.8f);
        setDrum(stack, drum - 1);
        player.getItemCooldownManager().set(this, SHOT_TICKS);
        return TypedActionResult.consume(stack);
    }

    /**
     * The reload key: fills the drum of the gun held (the main hand first), at any time, even right after a shot.
     * Like a use of the item, it is done on the client at once (the drum spins without waiting), then on the server.
     */
    public static void reloadHeld(PlayerEntity player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        ItemStack gun = hasRoom(player.getMainHandStack()) ? player.getMainHandStack() : player.getOffHandStack();
        if (player.getWorld().isClient) {
            if (hasRoom(gun)) {
                reload(player, gun);
                NetworkMessage.sendToServer(NetworkMessage.staticCaller(ItemRevolverShotgun.class), MSG_RELOAD, player);
            }
        } else if (!hasRoom(gun) || !reload(player, gun)) {
            player.currentScreenHandler.syncState(); // in case the client thought it could
        }
    }

    /** Whether the stack is such a gun, with room in its drum. */
    private static boolean hasRoom(ItemStack stack) {
        return stack.getItem() instanceof ItemRevolverShotgun && getDrum(stack) < DRUM;
    }

    @Listener(channel = MSG_RELOAD, side = Side.SERVER)
    private static void onReloadKey(PlayerEntity player) {
        reloadHeld(player);
    }

    /**
     * Fills the drum with shells from the inventory (any number in creative).
     * @return false without any shell to put in
     */
    private static boolean reload(PlayerEntity player, ItemStack stack) {
        World world = player.getWorld();
        int drum = getDrum(stack), need = DRUM - drum, taken = 0;
        if (player.isCreative()) {
            taken = need;
        } else {
            PlayerInventory inv = player.getInventory();
            for (int i = 0; i < inv.size() && taken < need; ++i) {
                ItemStack s = inv.getStack(i);
                if (s.isOf(EnemyContent.SHELL)) {
                    int n = Math.min(need - taken, s.getCount());
                    s.decrement(n);
                    taken += n;
                }
            }
        }
        if (taken <= 0) {
            world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLOCK_DISPENSER_FAIL,
                    SoundCategory.PLAYERS, 0.8f, 1.4f);
            player.sendMessage(Text.translatable("item.ac_revolver_shotgun.no_shells"), true);
            return false;
        }
        setDrum(stack, drum + taken, true);
        world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_CROSSBOW_LOADING_END.value(),
                SoundCategory.PLAYERS, 1.0f, 0.8f);
        player.getItemCooldownManager().set(stack.getItem(), RELOAD_TICKS);
        return true;
    }

    @Override
    public boolean isItemBarVisible(ItemStack stack) {
        return getDrum(stack) < DRUM;
    }

    @Override
    public int getItemBarStep(ItemStack stack) {
        return Math.round(13f * getDrum(stack) / DRUM);
    }

    @Override
    public int getItemBarColor(ItemStack stack) {
        return 0xE0B040;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.ac_revolver_shotgun.drum", getDrum(stack), DRUM).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("item.ac_revolver_shotgun.desc", reloadKeyName.get()).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("item.ac_revolver_shotgun.desc2").formatted(Formatting.GRAY));
    }

}
