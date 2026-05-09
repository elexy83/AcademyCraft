package cn.academy.item;

import cn.academy.util.ItemNbtHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/**
 * Media Item — stores a media record (type: 0=empty, 1=music, 2=image).
 * Used by the Terminal Media Player app.
 */
public class MediaItem extends Item {
    public MediaItem() { super(new Item.Settings().maxCount(1)); }

    public int getMediaType(ItemStack stack) {
        NbtCompound tag = ItemNbtHelper.getOrNull(stack);
        return tag != null ? tag.getInt("mediaType") : 0;
    }
}
