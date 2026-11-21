package cn.lambdalib2.util;

import net.minecraft.item.Item;

/**
 * Item#setTranslationKey of 1.12 (implemented on {@link Item} by ItemMixin): an item with a legacy key has the
 * translation key "item.&lt;key&gt;", and its name is translated from that key + ".name" (1.12's
 * getItemStackDisplayName), so the original lang entries are used as they are.
 */
public interface LegacyTranslationKey {

    void ll2$setTranslationKey(String key);

    String ll2$getLegacyTranslationKey();

    /** Item#setTranslationKey(key) of 1.12. */
    static void set(Item item, String key) {
        ((LegacyTranslationKey) item).ll2$setTranslationKey(key);
    }

    /** Block#setTranslationKey(key) of 1.12 (implemented by BlockMixin: "tile." + key). */
    static void set(net.minecraft.block.Block block, String key) {
        ((LegacyTranslationKey) block).ll2$setTranslationKey(key);
    }

}
