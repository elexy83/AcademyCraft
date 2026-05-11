package cn.academy.ability.vanilla.electromaster;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.electromaster.skill.*;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.registry.tag.BlockTags;

/**
 * Electromaster category definition.
 * Literally ported from 1.12.2.
 */
public class CatElectromaster extends Category {

    public static final Skill
        arcGen = ArcGen.INSTANCE,
        magManip = MagManip.INSTANCE, 
        mineDetect = MineDetect.INSTANCE,
        railgun = new Railgun(),
        magMovement = MagMovement.INSTANCE,
        currentCharging = new CurrentCharging(),
        bodyIntensify = BodyIntensify.INSTANCE,
        thunderBolt = new ThunderBolt(),
        thunderClap = ThunderClap.INSTANCE;

    public CatElectromaster() {
        super("electromaster");

        // Literal coordinates from original source
        arcGen.setPosition(24, 46);
        currentCharging.setPosition(55, 18);
        bodyIntensify.setPosition(97, 15);
        magMovement.setPosition(137, 35);
        magManip.setPosition(204, 33);
        mineDetect.setPosition(225, 12);
        thunderBolt.setPosition(86, 67);
        railgun.setPosition(164, 59);
        thunderClap.setPosition(204, 80);

        addSkill(arcGen);
        addSkill(currentCharging);
        addSkill(magMovement);
        addSkill(magManip);
        addSkill(mineDetect);
        addSkill(bodyIntensify);
        addSkill(thunderBolt);
        addSkill(railgun);
        addSkill(thunderClap);

        VanillaCategories.addGenericSkills(this);

        // Assign deps (Literal port)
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
        thunderClap.setParent(thunderBolt, 1f);
    }

    // ---- Metal detection logic (Literally ported/adapted for 1.21.1) ----

    public static boolean isMetalBlock(Block block) {
        return isNormalMetalBlock(block) || isWeakMetalBlock(block);
    }

    public static boolean isNormalMetalBlock(Block block) {
        return block == Blocks.IRON_BLOCK || block == Blocks.GOLD_BLOCK || block == Blocks.ANVIL ||
               block == Blocks.PISTON || block == Blocks.STICKY_PISTON ||
               block.getDefaultState().isIn(BlockTags.RAILS);
    }

    public static boolean isWeakMetalBlock(Block block) {
        return block == Blocks.DISPENSER || block == Blocks.HOPPER || block == Blocks.IRON_BARS ||
               block.getDefaultState().isIn(BlockTags.IRON_ORES);
    }

    public static boolean isEntityMetallic(Entity ent) {
        return ent instanceof AbstractMinecartEntity || ent.getType().getTranslationKey().contains("golem");
    }
}
