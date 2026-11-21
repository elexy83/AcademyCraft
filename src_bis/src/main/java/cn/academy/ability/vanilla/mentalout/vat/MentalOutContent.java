package cn.academy.ability.vanilla.mentalout.vat;

import cn.academy.ACBlocks;
import cn.academy.AcademyCraft;
import cn.lambdalib2.multiblock.ItemBlockMulti;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** The blocks of Mental Out (not part of the original mod): Exterior, the brain vat. */
public final class MentalOutContent {

    private MentalOutContent() {}

    public static final BlockExteriorVat EXTERIOR_VAT = new BlockExteriorVat();
    public static final ItemBlockMulti EXTERIOR_VAT_ITEM = new ItemBlockMulti(EXTERIOR_VAT) {
        @Override
        public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
            super.appendTooltip(stack, context, tooltip, type);
            for (int i = 1; i <= 3; ++i) {
                tooltip.add(Text.translatable("tile.ac_exterior_vat.desc" + i).formatted(Formatting.GRAY));
            }
        }
    };
    public static final BlockEntityType<TileExteriorVat> EXTERIOR_VAT_TILE =
            BlockEntityType.Builder.create(TileExteriorVat::new, EXTERIOR_VAT).build(null);

    /** Called after the original blocks, items and tile entities are registered. */
    public static void register() {
        ACBlocks.registerExtra("exterior_vat", EXTERIOR_VAT, EXTERIOR_VAT_ITEM);
        Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("exterior_vat"), EXTERIOR_VAT_TILE);
    }

}
