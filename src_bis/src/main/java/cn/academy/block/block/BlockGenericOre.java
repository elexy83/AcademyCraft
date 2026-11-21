package cn.academy.block.block;

import cn.lambdalib2.util.RandUtils;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.random.Random;

import java.util.Collections;
import java.util.List;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: BlockOre (rock, stone map color, no experience for these ores) is a plain block. The pickaxe harvest level is
 * in the block tags (mineable/pickaxe + needs_stone_tool / needs_iron_tool). The drops are computed here like 1.12's
 * BlockOre (silk touch: the block; else quantityDropped, multiplied by the fortune bonus when the dropped item isn't
 * the block), instead of a loot table, so that setDropData keeps working.
 */
public class BlockGenericOre extends Block {

    private int rangeFrom = 1, rangeTo = 2;
    private Item itemDropped;

    public BlockGenericOre(float hardness, int harvestLevel) {
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(hardness));
        // setHarvestLevel("pickaxe", harvestLevel): block tags
    }

    public BlockGenericOre setDropData(Item item) {
        itemDropped = item;

        return this;
    }

    public BlockGenericOre setDropData(Item item, int from, int to) {
        itemDropped = item;
        rangeFrom = from;
        rangeTo = to;

        return this;
    }

    public int quantityDropped(Random r) {
        return RandUtils.rangei(rangeFrom, rangeTo);
    }

    public Item getItemDropped() {
        if(itemDropped == null)
            itemDropped = this.asItem();
        return itemDropped;
    }

    @Override
    protected List<ItemStack> getDroppedStacks(BlockState state, LootContextParameterSet.Builder builder) {
        ItemStack tool = builder.getOptional(LootContextParameters.TOOL);
        RegistryEntry<Enchantment> silkTouch = enchantment(builder, Enchantments.SILK_TOUCH);
        RegistryEntry<Enchantment> fortune = enchantment(builder, Enchantments.FORTUNE);
        int silk = tool == null || silkTouch == null ? 0 : EnchantmentHelper.getLevel(silkTouch, tool);
        if (silk > 0) {
            // canSilkHarvest: the block itself
            return Collections.singletonList(new ItemStack(this));
        }

        Random random = builder.getWorld().getRandom();
        int fortuneLevel = tool == null || fortune == null ? 0 : EnchantmentHelper.getLevel(fortune, tool);
        Item item = getItemDropped();
        int count;
        // BlockOre#quantityDroppedWithBonus
        if (fortuneLevel > 0 && this.asItem() != item) {
            int i = random.nextInt(fortuneLevel + 2) - 1;
            if (i < 0)
                i = 0;
            count = this.quantityDropped(random) * (i + 1);
        } else {
            count = this.quantityDropped(random);
        }
        return count <= 0 ? Collections.emptyList() : Collections.singletonList(new ItemStack(item, count));
    }

    private static RegistryEntry<Enchantment> enchantment(LootContextParameterSet.Builder builder,
                                                          net.minecraft.registry.RegistryKey<Enchantment> key) {
        return builder.getWorld().getRegistryManager().get(RegistryKeys.ENCHANTMENT).getEntry(key).orElse(null);
    }
}
