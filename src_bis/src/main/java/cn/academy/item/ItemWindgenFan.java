package cn.academy.item;

import net.minecraft.item.Item;

/** Wind Generator Fan blade item. Max stack 1, has 100 durability. */
public class ItemWindgenFan extends Item {
    public ItemWindgenFan() { super(new Item.Settings().maxCount(1).maxDamage(100)); }
}
