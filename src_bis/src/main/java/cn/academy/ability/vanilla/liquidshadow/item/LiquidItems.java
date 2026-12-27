package cn.academy.ability.vanilla.liquidshadow.item;

import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.crafting.ImagFusorRecipes;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.block.Block;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.ToolComponent;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MiningToolItem;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.EnumMap;
import java.util.List;

/**
 * The items of Liquid Shadow (not part of the original mod): the capsules of liquid metal, and the sword, pickaxe and
 * armor the skills make of it. The made items are unbreakable; their strength is set when they are made, from the
 * skill's experience (from iron to beyond netherite).
 */
public final class LiquidItems {

    private LiquidItems() {}

    private static Item.Settings unbreakable() {
        return new Item.Settings().maxCount(1).component(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(false));
    }

    private static void tooltip(List<Text> tooltip, String key) {
        tooltip.add(Text.translatable(key).formatted(Formatting.GRAY));
    }

    public static final Item LIQUID_CAPSULE = new Item(new Item.Settings()) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip(tooltip, "item.ac_liquid_capsule.desc");
        }
    };

    /** The sword of Liquid Blade. */
    public static final SwordItem LIQUID_SWORD = new SwordItem(ToolMaterials.IRON,
            unbreakable().attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.IRON, 3, -2.4f))) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip(tooltip, "item.ac_liquid_sword.desc");
        }
    };

    /** The pickaxe of Liquid Pick. */
    public static final PickaxeItem LIQUID_PICKAXE = new PickaxeItem(ToolMaterials.IRON,
            unbreakable().attributeModifiers(MiningToolItem.createAttributeModifiers(ToolMaterials.IRON, 1, -2.8f))) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip(tooltip, "item.ac_liquid_pickaxe.desc");
        }
    };

    /** The armor material of Liquid Armor (the values of each piece are set when it is made). */
    public static final RegistryEntry<ArmorMaterial> LIQUID_METAL = Registry.registerReference(Registries.ARMOR_MATERIAL,
            AcademyCraft.id("liquid_metal"), new ArmorMaterial(defense(), 15, SoundEvents.ITEM_ARMOR_EQUIP_IRON,
                    () -> Ingredient.ofItems(LIQUID_CAPSULE), List.of(new ArmorMaterial.Layer(AcademyCraft.id("liquid_metal"))),
                    0, 0));

    private static EnumMap<ArmorItem.Type, Integer> defense() {
        EnumMap<ArmorItem.Type, Integer> map = new EnumMap<>(ArmorItem.Type.class);
        map.put(ArmorItem.Type.HELMET, 2);
        map.put(ArmorItem.Type.CHESTPLATE, 6);
        map.put(ArmorItem.Type.LEGGINGS, 5);
        map.put(ArmorItem.Type.BOOTS, 2);
        map.put(ArmorItem.Type.BODY, 5);
        return map;
    }

    private static ArmorItem armor(ArmorItem.Type type) {
        return new ArmorItem(LIQUID_METAL, type, unbreakable()) {
            @Override
            public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType t) {
                tooltip(tooltip, "item.ac_liquid_armor.desc");
            }
        };
    }

    public static final ArmorItem LIQUID_HELMET = armor(ArmorItem.Type.HELMET);
    public static final ArmorItem LIQUID_CHESTPLATE = armor(ArmorItem.Type.CHESTPLATE);
    public static final ArmorItem LIQUID_LEGGINGS = armor(ArmorItem.Type.LEGGINGS);
    public static final ArmorItem LIQUID_BOOTS = armor(ArmorItem.Type.BOOTS);
    /** Helmet, chestplate, leggings, boots. */
    public static final ArmorItem[] ARMOR = { LIQUID_HELMET, LIQUID_CHESTPLATE, LIQUID_LEGGINGS, LIQUID_BOOTS };

    public static boolean isLiquidArmor(ItemStack stack) {
        for (ArmorItem item : ARMOR) {
            if (stack.isOf(item)) {
                return true;
            }
        }
        return false;
    }

    // ---- making them

    /** Marks a tool just made (the world's time): it takes shape in the hand (LiquidItemRender). */
    public static void markFormed(ItemStack stack, long time) {
        NbtCompound nbt = new NbtCompound();
        nbt.putLong("LSFormed", time);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
    }

    /** The world's time when the tool was made, -1 if unknown. */
    public static long formedAt(ItemStack stack) {
        NbtComponent c = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (c == null || !c.contains("LSFormed")) {
            return -1;
        }
        return c.copyNbt().getLong("LSFormed");
    }

    /** A sword: total damage 6 (iron) at 0 % to 10 (beyond netherite) at 100 %. */
    public static ItemStack sword(float exp) {
        ItemStack stack = new ItemStack(LIQUID_SWORD);
        float damage = MathUtils.lerpf(6, 10, exp);
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder()
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
                        damage - 1, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .add(EntityAttributes.GENERIC_ATTACK_SPEED, new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
                        -2.4, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .build());
        return stack;
    }

    /** A pickaxe: iron (0 %), diamond (40 %), netherite (70 %); speed 6 to 12; damage 4 to 6. */
    public static ItemStack pickaxe(float exp) {
        ItemStack stack = new ItemStack(LIQUID_PICKAXE);
        TagKey<Block> incorrect = exp < 0.4f ? BlockTags.INCORRECT_FOR_IRON_TOOL :
                exp < 0.7f ? BlockTags.INCORRECT_FOR_DIAMOND_TOOL : BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
        stack.set(DataComponentTypes.TOOL, new ToolComponent(List.of(ToolComponent.Rule.ofNeverDropping(incorrect),
                ToolComponent.Rule.ofAlwaysDropping(BlockTags.PICKAXE_MINEABLE, MathUtils.lerpf(6, 12, exp))), 1.0f, 1));
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder()
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
                        MathUtils.lerpf(4, 6, exp) - 1, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .add(EntityAttributes.GENERIC_ATTACK_SPEED, new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
                        -2.8, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .build());
        return stack;
    }

    /** An armor piece: from iron (15 armor for the set) to beyond netherite (24, toughness 4). */
    public static ItemStack armor(ArmorItem item, float exp) {
        ItemStack stack = new ItemStack(item);
        ArmorItem.Type type = item.getType();
        int[] lo = { 2, 6, 5, 2 }, hi = { 4, 9, 7, 4 };
        int i = type == ArmorItem.Type.HELMET ? 0 : type == ArmorItem.Type.CHESTPLATE ? 1 :
                type == ArmorItem.Type.LEGGINGS ? 2 : 3;
        AttributeModifierSlot slot = AttributeModifierSlot.forEquipmentSlot(type.getEquipmentSlot());
        String name = "liquid_armor." + type.getName();
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder()
                .add(EntityAttributes.GENERIC_ARMOR, new EntityAttributeModifier(AcademyCraft.id(name),
                        Math.round(MathUtils.lerpf(lo[i], hi[i], exp)), EntityAttributeModifier.Operation.ADD_VALUE), slot)
                .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, new EntityAttributeModifier(AcademyCraft.id(name + ".toughness"),
                        4 * exp, EntityAttributeModifier.Operation.ADD_VALUE), slot)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, new EntityAttributeModifier(AcademyCraft.id(name + ".kb"),
                        0.1 * exp, EntityAttributeModifier.Operation.ADD_VALUE), slot)
                .build());
        return stack;
    }

    /** Registered with the content of the port. */
    public static void register() {
        ACItems.registerExtra("liquid_capsule", LIQUID_CAPSULE);
        ACItems.registerExtra("liquid_sword", LIQUID_SWORD);
        ACItems.registerExtra("liquid_pickaxe", LIQUID_PICKAXE);
        ACItems.registerExtra("liquid_helmet", LIQUID_HELMET);
        ACItems.registerExtra("liquid_chestplate", LIQUID_CHESTPLATE);
        ACItems.registerExtra("liquid_leggings", LIQUID_LEGGINGS);
        ACItems.registerExtra("liquid_boots", LIQUID_BOOTS);
    }

    /** Imag Fusor: a constraint metal ingot and 1000 mB of imaginary phase liquid give 2 capsules. */
    public static void addRecipes() {
        ImagFusorRecipes.INSTANCE.addRecipe(new ItemStack(ACItems.constraint_ingot), 1000, new ItemStack(LIQUID_CAPSULE, 2));
    }

}
