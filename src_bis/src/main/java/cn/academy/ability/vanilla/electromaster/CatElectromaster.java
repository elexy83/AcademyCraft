package cn.academy.ability.vanilla.electromaster;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.electromaster.skill.*;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashSet;
import java.util.Set;

/**
 * Electromaster ability category.
 * The power to control electricity and magnetism.
 *
 * Port notes:
 * - Scala companion object skills → singleton Java classes.
 * - OreDictionary → vanilla Tags (minecraft:is_ore tag).
 * - FMLInitializationEvent for metal block setup → done in constructor + register().
 * - Config metal blocks → TODO: load from TOML config.
 */
public class CatElectromaster extends Category {

    public static final Skill
            ARC_GEN         = new ArcGen(),
            CURRENT_CHARGING= new CurrentCharging(),
            BODY_INTENSIFY  = new BodyIntensify(),
            MINE_DETECT     = new MineDetect(),
            MAG_MOVEMENT    = new MagMovement(),
            MAG_MANIP       = new MagManip(),
            THUNDER_BOLT    = new ThunderBolt(),
            RAILGUN         = new Railgun(),
            THUNDER_CLAP    = new ThunderClap();

    private static final Set<Block> NORMAL_METAL_BLOCKS = new HashSet<>();
    private static final Set<Block> WEAK_METAL_BLOCKS   = new HashSet<>();

    public CatElectromaster() {
        super("electromaster");
        setColorStyle(20, 113, 208, 100);

        // Tree layout positions
        ARC_GEN.setPosition(24, 46);
        CURRENT_CHARGING.setPosition(55, 18);
        BODY_INTENSIFY.setPosition(97, 15);
        MINE_DETECT.setPosition(225, 12);
        MAG_MOVEMENT.setPosition(137, 35);
        THUNDER_BOLT.setPosition(86, 67);
        RAILGUN.setPosition(164, 59);
        THUNDER_CLAP.setPosition(204, 80);
        MAG_MANIP.setPosition(204, 33);

        addSkill(ARC_GEN);
        addSkill(CURRENT_CHARGING);
        addSkill(MAG_MOVEMENT);
        addSkill(MAG_MANIP);
        addSkill(MINE_DETECT);
        addSkill(BODY_INTENSIFY);
        addSkill(THUNDER_BOLT);
        addSkill(RAILGUN);
        addSkill(THUNDER_CLAP);

        VanillaCategories.addGenericSkills(this);

        // Skill dependencies
        CURRENT_CHARGING.setParent(ARC_GEN, 0.3f);
        MAG_MOVEMENT.setParent(ARC_GEN);
        MAG_MOVEMENT.addSkillDep(CURRENT_CHARGING, 0.7f);
        MAG_MANIP.setParent(MAG_MOVEMENT, 0.5f);
        BODY_INTENSIFY.setParent(ARC_GEN, 1.0f);
        BODY_INTENSIFY.addSkillDep(CURRENT_CHARGING, 1.0f);
        MINE_DETECT.setParent(MAG_MANIP, 1.0f);
        THUNDER_BOLT.setParent(ARC_GEN);
        THUNDER_BOLT.addSkillDep(CURRENT_CHARGING, 0.7f);
        RAILGUN.setParent(THUNDER_BOLT, 0.3f);
        RAILGUN.addSkillDep(MAG_MANIP, 1.0f);
        THUNDER_CLAP.setParent(THUNDER_BOLT, 1.0f);

        initMetalBlocks();
    }

    private static void initMetalBlocks() {
        // Default normal metal blocks
        String[] normalNames = {"rail","iron_bars","iron_block","activator_rail",
                "detector_rail","golden_rail","sticky_piston","piston"};
        for (String name : normalNames) {
            Block b = Registries.BLOCK.get(Identifier.ofVanilla(name));
            if (b != null) NORMAL_METAL_BLOCKS.add(b);
        }
        // Default weak metal blocks
        String[] weakNames = {"dispenser","hopper","iron_ore","deepslate_iron_ore"};
        for (String name : weakNames) {
            Block b = Registries.BLOCK.get(Identifier.ofVanilla(name));
            if (b != null) WEAK_METAL_BLOCKS.add(b);
        }
    }

    public static boolean isMetalBlock(Block block) {
        return isNormalMetalBlock(block) || isWeakMetalBlock(block);
    }

    private static final Set<Item> METAL_ARMOR = new HashSet<>(java.util.Arrays.asList(
        Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
        Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS
    ));

    /** Entity is metallic if it's a LivingEntity wearing at least 2 pieces of iron or chainmail armor. */
    public static boolean isEntityMetallic(Entity entity) {
        if (!(entity instanceof LivingEntity le)) return false;
        int metalPieces = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack item = le.getEquippedStack(slot);
            if (!item.isEmpty() && METAL_ARMOR.contains(item.getItem())) metalPieces++;
        }
        return metalPieces >= 2;
    }

    public static boolean isNormalMetalBlock(Block block) { return NORMAL_METAL_BLOCKS.contains(block); }
    public static boolean isWeakMetalBlock(Block block)   { return WEAK_METAL_BLOCKS.contains(block); }

    /** @return true if the block tag marks it as an ore (minecraft:is_ore) */
    public static boolean isOreBlock(Block block) {
        return block.getDefaultState().isIn(net.minecraft.registry.tag.BlockTags.COAL_ORES)
            || block.getDefaultState().isIn(net.minecraft.registry.tag.BlockTags.IRON_ORES)
            || block.getDefaultState().isIn(net.minecraft.registry.tag.BlockTags.GOLD_ORES)
            || block.getDefaultState().isIn(net.minecraft.registry.tag.BlockTags.DIAMOND_ORES);
        // TODO: use a proper ore tag. In 1.21, check net.minecraft.tags.BlockTags.
    }
}
