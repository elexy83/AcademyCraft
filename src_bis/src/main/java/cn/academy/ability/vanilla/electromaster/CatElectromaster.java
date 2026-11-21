package cn.academy.ability.vanilla.electromaster;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.electromaster.skill.*;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * @author WeAthFolD
 * <p>
 * 1.21:
 * <ul>
 *     <li>the ore dictionary is replaced by block tags: ores are the {@code c:ores} tag, and the metal block lists
 *     accept tags ({@code #namespace:path}) where the original accepted ore dictionary names</li>
 *     <li>the default block / entity names are the 1.21 registry names (command_block_minecart, iron_golem...)</li>
 *     <li>metal entities are compared by entity type (1.21 has no class lookup by entity name)</li>
 * </ul>
 */
public class CatElectromaster extends Category {

    public static final Skill
        arcGen = ArcGen.instance,
        magManip = MagManip.INSTANCE,
        mineDetect = MineDetect.INSTANCE,
        railgun = Railgun.INSTANCE,
        magMovement = MagMovement.INSTANCE,
        currentCharging = CurrentCharging.INSTANCE,
        bodyIntensify = BodyIntensify.INSTANCE,
        thunderBolt = ThunderBolt.INSTANCE,
        thunderClap = ThunderClap.INSTANCE
        /* ironSand = ??? */;

    public CatElectromaster() {
        super("electromaster");

        setColorStyle(20, 113, 208, 100);

        arcGen.setPosition(24, 46);
        currentCharging.setPosition(55, 18);
        bodyIntensify.setPosition(97, 15);
        mineDetect.setPosition(225, 12);
        magMovement.setPosition(137, 35);
        thunderBolt.setPosition(86, 67);
        railgun.setPosition(164, 59);
        thunderClap.setPosition(204, 80);
        magManip.setPosition(204, 33);

        addSkill(arcGen);
        addSkill(currentCharging);
        addSkill(magMovement);
        addSkill(magManip);
        addSkill(mineDetect);

        // TODO Finish the skill
        // addSkill(ironSand = new IronSand());

        addSkill(bodyIntensify);
        addSkill(thunderBolt);
        addSkill(railgun);
        addSkill(thunderClap);

        VanillaCategories.addGenericSkills(this);

        // Assign deps
        currentCharging.setParent(arcGen, 0.3f);

        magMovement.setParent(arcGen);
        magMovement.addSkillDep(currentCharging, 0.7f);

        magManip.setParent(magMovement, 0.5f);

        bodyIntensify.setParent(arcGen, 1f);
        bodyIntensify.addSkillDep(currentCharging, 1f);

        mineDetect.setParent(magManip, 1f);

        thunderBolt.setParent(arcGen);
        thunderBolt.addSkillDep(currentCharging, 0.7f);

        railgun.setParent(thunderBolt, 0.3f);
        railgun.addSkillDep(magManip, 1f);

        // ironSand.setParent(magManip, 1f);

        thunderClap.setParent(thunderBolt, 1f);
    }

    /**
     * Original: BlockOre / BlockRedstoneOre, or an ore dictionary name containing "ore". 1.21: the conventional
     * {@code c:ores} block tag (vanilla and modded ores).
     */
    public static boolean isOreBlock(Block block) {
        return block.getRegistryEntry().isIn(ConventionalBlockTags.ORES);
    }

    private static HashSet<Block> normalMetalBlocks = new HashSet<>();
    private static HashSet<Block> weakMetalBlocks = new HashSet<>();

    // Tags given in the config (the ore dictionary names of the original). Tags are only loaded with the world, so
    // they are tested when queried.
    private static List<TagKey<Block>> normalMetalTags = new ArrayList<>();
    private static List<TagKey<Block>> weakMetalTags = new ArrayList<>();

    private static HashSet<EntityType<?>> metalEntities = new HashSet<>();

    /** FMLInitializationEvent callback of the original. */
    public static void init() {

        String[] defaultNBlocks = {
            "rail",
            "iron_bars",
            "iron_block",
            "activator_rail",
            "detector_rail",
            "powered_rail", // golden_rail in 1.12
            "sticky_piston",
            "piston"
        };
        String[] cfgNBlocks = AcademyCraft.config.getStringList("normalMetalBlocks", "ability", defaultNBlocks,
                "Supported Normal Metal Blocks of Electro Master. The block name and ore dictionary name can be used.");
        for (String block : cfgNBlocks) {
            addMetalBlock(block, normalMetalBlocks, normalMetalTags);
        }

        String[] defaultWBlocks = {
            "dispenser",
            "hopper",
            "iron_ore"
        };
        String[] cfgWBlocks = AcademyCraft.config.getStringList("weakMetalBlocks", "ability", defaultWBlocks,
             "Supported Weak Metal Blocks of Electro Master. The block name and ore dictionary name can be used.");
        for (String block : cfgWBlocks) {
            addMetalBlock(block, weakMetalBlocks, weakMetalTags);
        }

        String[] defaultEntities = {
            "minecart",
            "chest_minecart",
            "furnace_minecart",
            "tnt_minecart",
            "hopper_minecart",
            "spawner_minecart",
            "command_block_minecart",
            "academy:entity_mag_hook", // academy:EntityMagHook in 1.12
            "iron_golem"
        };
        String[] cfgEntities = AcademyCraft.config.getStringList(
            "metalEntities",
            "ability",
            defaultEntities,
            "Supported Metal Entities of Electro Master. The entity name can be used."
        );
        for (String entityName : cfgEntities) {
            Identifier id = Identifier.tryParse(entityName);
            EntityType<?> c = id == null ? null : Registries.ENTITY_TYPE.getOrEmpty(id).orElse(null);
            if (c == null)
                throw new RuntimeException("Invalid entity name: " + entityName + " at academy.cfg.");

            metalEntities.add(c);
        }

    }

    /** Block.getBlockFromName, or else OreDictionary (here: a block tag, "#namespace:path"). */
    private static void addMetalBlock(String block, HashSet<Block> blocks, List<TagKey<Block>> tags) {
        Identifier id = Identifier.tryParse(block);
        Block b = id == null ? null : Registries.BLOCK.getOrEmpty(id).orElse(null);
        if (b != null) {
            blocks.add(b);
        } else if (block.startsWith("#") && Identifier.tryParse(block.substring(1)) != null) {
            tags.add(TagKey.of(RegistryKeys.BLOCK, Identifier.tryParse(block.substring(1))));
        } else {
            AcademyCraft.log.error("The block " + block + "is not found!");
        }
    }

    public static boolean isMetalBlock(Block block) {
        return isNormalMetalBlock(block) || isWeakMetalBlock(block);
    }

    public static boolean isNormalMetalBlock(Block block) {
        return normalMetalBlocks.contains(block) || isInAny(block, normalMetalTags);
    }

    public static boolean isWeakMetalBlock(Block block) {
        return weakMetalBlocks.contains(block) || isInAny(block, weakMetalTags);
    }

    private static boolean isInAny(Block block, List<TagKey<Block>> tags) {
        for (TagKey<Block> tag : tags) {
            if (block.getRegistryEntry().isIn(tag))
                return true;
        }
        return false;
    }

    public static boolean isEntityMetallic(Entity ent) {
        if(metalEntities.isEmpty()) return false;
        return metalEntities.contains(ent.getType());
    }

}
