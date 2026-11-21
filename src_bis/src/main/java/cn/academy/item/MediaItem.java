package cn.academy.item;

import cn.academy.misc.media.Media;
import cn.academy.misc.media.MediaAcquireData;
import cn.academy.misc.media.MediaApp;
import cn.academy.misc.media.MediaManager;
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
import java.util.function.Consumer;

/**
 * A media (music of the media player app); its metadata ({@link ItemMeta}) is its index in MediaManager.allMedias.
 */
public class MediaItem extends Item implements ISubItems
{
    public MediaItem()
    {
        // setMaxStackSize(1); hasSubtypes = true
        super(new Item.Settings().maxCount(1));
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand)
    {
        ItemStack stack = player.getStackInHand(hand);
        if (!world.isClient)
        {
            MediaAcquireData acquireData = MediaAcquireData.get(player);
            TerminalData tData = TerminalData.get(player);

            Media media = getMedia(ItemMeta.get(stack));

            if (!tData.isInstalled(MediaApp.INSTANCE))
            {
                player.sendMessage(Text.translatable("ac.media.notinstalled"), false);
            }
            else if (acquireData.isInstalled(media))
            {
                player.sendMessage(Text.translatable("ac.media.haveone", media.name()), false);
            }
            else
            {
                acquireData.install(media);
                if (!player.getAbilities().creativeMode)
                {
                    stack.decrement(1);
                }
                player.sendMessage(Text.translatable("ac.media.acquired", media.name()), false);
            }
        }

        return TypedActionResult.consume(stack);
    }

    /** getItemStackDisplayName of 1.12 */
    @Override
    public Text getName(ItemStack stack)
    {
        return Text.literal(getMedia(ItemMeta.get(stack)).name());
    }

    /** addInformation of 1.12 */
    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type)
    {
        tooltip.add(Text.literal(getMedia(ItemMeta.get(stack)).desc()));
    }

    /** getSubItems of 1.12 (in the AcademyCraft tab) */
    @Override
    public void getSubItems(Consumer<ItemStack> items)
    {
        List<Media> medias = MediaManager.internalMedias();
        for (int i = 0; i < medias.size(); i++)
        {
            items.accept(ItemMeta.stack(this, 1, i));
        }
    }

    private Media getMedia(int damage)
    {
        return MediaManager.allMedias().get(damage);
    }
}
