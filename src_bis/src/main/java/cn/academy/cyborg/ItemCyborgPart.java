package cn.academy.cyborg;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;

import java.util.List;

/** A cyborg part, to be installed by the Cyborg Therapy Unit (not part of the original mod). */
public class ItemCyborgPart extends Item {

    /** The name of the key that uses the part of a slot (set by the client, see CyborgKeys). */
    public interface KeyNames {
        String of(CyborgSlot slot);
    }

    public static KeyNames keyNames = slot -> "?";

    public final CyborgPart part;

    public ItemCyborgPart(CyborgPart part) {
        super(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON));
        this.part = part;
        part.item = this;
    }

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
        super.appendTooltip(stack, context, tooltip, type);
        MutableText where = Text.empty();
        for (CyborgSlot s : part.slots) {
            if (s != part.slots.getFirst()) {
                where.append(" / ");
            }
            where.append(s.getName());
        }
        tooltip.add(where.formatted(Formatting.AQUA));
        tooltip.add(Text.translatable("item.ac_" + part.id + ".desc").formatted(Formatting.GRAY));
        Object[] keys = part.slots.stream().map(s -> keyNames.of(s)).toArray();
        Text use = Text.translatableWithFallback("item.ac_" + part.id + ".use", "", keys);
        if (!use.getString().isEmpty()) {
            tooltip.add(use.copy().formatted(Formatting.YELLOW));
        }
        tooltip.add(Text.translatable("ac.cyborg.install").formatted(Formatting.DARK_GRAY));
    }

}
