package cn.academy.assembly;

import cn.academy.ACBlocks;
import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.darkmatter.machine.DarkMatterContent;
import cn.academy.ability.vanilla.mentalout.vat.MentalOutContent;
import cn.academy.assembly.AssemblyRecipe.Part;
import cn.academy.assembly.unit.BlockAssemblyUnit;
import cn.academy.assembly.unit.TileAssemblyUnit;
import cn.academy.cyborg.CyborgPart;
import cn.academy.robot.SecurityRobotContent;
import cn.lambdalib2.multiblock.ItemBlockMulti;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;

import java.util.ArrayList;
import java.util.List;

/**
 * The Precision Assembly Unit, which makes everything very technical, the components it needs, what the enemies leave for it, the
 * plans (not part of the original mod, see ASSEMBLY_UNIT.md).
 */
public final class AssemblyContent {

    private AssemblyContent() {}

    /** Made by the machine, without a plan. */
    public static final Item SERVOMOTOR = item("servomotor", Rarity.COMMON), ARTIFICIAL_MUSCLE = item("artificial_muscle", Rarity.COMMON),
            NEURAL_INTERFACE = item("neural_interface", Rarity.COMMON), SILICORUNDUM_PROCESSOR = item("silicorundum_processor", Rarity.COMMON);
    /** Left by the HsPS-15, by the Type: Mantis, by Sogiita Gunha. */
    public static final Item SUIT_ACTUATOR = item("suit_actuator", Rarity.UNCOMMON), MANTIS_BLADE = item("mantis_blade", Rarity.UNCOMMON),
            SHADOW_METAL = item("shadow_metal", Rarity.RARE);
    public static final ItemPlan PLAN = new ItemPlan(null), DANE_PLAN = new ItemPlan("great_dane");

    public static final BlockAssemblyUnit UNIT = new BlockAssemblyUnit();
    public static final ItemBlockMulti UNIT_ITEM = new ItemBlockMulti(UNIT) {
        @Override
        public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
            super.appendTooltip(stack, context, tooltip, type);
            for (int i = 1; i <= 3; ++i) {
                tooltip.add(Text.translatable("tile.ac_assembly_unit.desc" + i).formatted(Formatting.GRAY));
            }
        }
    };
    public static final BlockEntityType<TileAssemblyUnit> UNIT_TILE = BlockEntityType.Builder.create(TileAssemblyUnit::new, UNIT).build(null);

    private static Item item(String id, Rarity rarity) {
        Item.Settings s = new Item.Settings().rarity(rarity);
        return new Item(rarity == Rarity.RARE ? s.fireproof() : s) {
            @Override
            public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
                super.appendTooltip(stack, context, tooltip, type);
                tooltip.add(Text.translatable("item.ac_" + id + ".desc").formatted(Formatting.GRAY));
            }
        };
    }

    /** Called after the other blocks and items are registered (the dog's plan: by BabaContent). */
    public static void register() {
        Registry.register(Registries.DATA_COMPONENT_TYPE, AcademyCraft.id("plan"), ItemPlan.OBJECT);
        Registry.register(Registries.RECIPE_TYPE, AcademyCraft.id("assembly"), AssemblyRecipe.TYPE);
        Registry.register(Registries.RECIPE_SERIALIZER, AcademyCraft.id("assembly"), AssemblyRecipe.SERIALIZER);
        ACBlocks.registerExtra("assembly_unit", UNIT, UNIT_ITEM);
        Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("assembly_unit"), UNIT_TILE);
        ACItems.registerExtra("servomotor", SERVOMOTOR);
        ACItems.registerExtra("artificial_muscle", ARTIFICIAL_MUSCLE);
        ACItems.registerExtra("neural_interface", NEURAL_INTERFACE);
        ACItems.registerExtra("silicorundum_processor", SILICORUNDUM_PROCESSOR);
        ACItems.registerExtra("suit_actuator", SUIT_ACTUATOR);
        ACItems.registerExtra("mantis_blade", MANTIS_BLADE);
        ACItems.registerExtra("shadow_metal", SHADOW_METAL);
        ACItems.registerExtra("assembly_plan", PLAN);
    }

    /** Everything that needs a plan, besides the Great Dane (its blueprint is an item of its own). */
    static List<Item> planned() {
        List<Item> l = new ArrayList<>();
        for (CyborgPart p : CyborgPart.values()) {
            l.add(p.item);
        }
        l.addAll(List.of(SecurityRobotContent.SECURITY_ROBOT, SecurityRobotContent.CLEANING_ROBOT, DarkMatterContent.MATTER_FABRICATOR_ITEM,
                MentalOutContent.EXTERIOR_VAT_ITEM));
        return l;
    }

    /** What the copy of a plan takes: its energy, its time (ticks). */
    public static final int COPY_ENERGY = 1000, COPY_TIME = 60;

    public static List<Part> copyParts() {
        return List.of(new Part(Ingredient.ofItems(ACItems.reinforced_iron_plate), 4), new Part(Ingredient.ofItems(ACItems.data_chip), 1));
    }

}
