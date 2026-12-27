package cn.academy.ability.vanilla.darkmatter.machine;

import cn.academy.ACBlocks;
import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.multiblock.ItemBlockMulti;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** The blocks of Dark Matter (not part of the original mod): the matter fabricator; and the beetle's attributes. */
public final class DarkMatterContent {

    private DarkMatterContent() {}

    public static final BlockMatterFabricator MATTER_FABRICATOR = new BlockMatterFabricator();
    public static final ItemBlockMulti MATTER_FABRICATOR_ITEM = new ItemBlockMulti(MATTER_FABRICATOR) {
        @Override
        public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
            super.appendTooltip(stack, context, tooltip, type);
            for (int i = 1; i <= 3; ++i) {
                tooltip.add(Text.translatable("tile.ac_matter_fabricator.desc" + i).formatted(Formatting.GRAY));
            }
        }
    };
    public static final BlockEntityType<TileMatterFabricator> MATTER_FABRICATOR_TILE =
            BlockEntityType.Builder.create(TileMatterFabricator::new, MATTER_FABRICATOR).build(null);

    /** Called after the original blocks, items and tile entities are registered. */
    public static void register() {
        ACBlocks.registerExtra("matter_fabricator", MATTER_FABRICATOR, MATTER_FABRICATOR_ITEM);
        Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("matter_fabricator"), MATTER_FABRICATOR_TILE);
        FabricDefaultAttributeRegistry.register(ACEntities.WHITE_BEETLE, EntityWhiteBeetle.createAttributes());
    }

}
