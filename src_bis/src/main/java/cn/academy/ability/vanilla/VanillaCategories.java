package cn.academy.ability.vanilla;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.RegCategory;
import cn.academy.ability.develop.condition.DevConditionAnySkillOfLevel;
import cn.academy.ability.vanilla.electromaster.CatElectromaster;
import cn.academy.ability.vanilla.generic.skill.SkillBrainCourse;
import cn.academy.ability.vanilla.generic.skill.SkillBrainCourseAdvanced;
import cn.academy.ability.vanilla.generic.skill.SkillMindCourse;

public class VanillaCategories {

    @RegCategory
    public static final CatElectromaster electromaster = new CatElectromaster();

    @RegCategory
    public static final cn.academy.ability.vanilla.meltdowner.CatMeltdowner meltdowner =
            new cn.academy.ability.vanilla.meltdowner.CatMeltdowner();

    @RegCategory
    public static final cn.academy.ability.vanilla.teleporter.CatTeleporter teleporter =
            new cn.academy.ability.vanilla.teleporter.CatTeleporter();

    @RegCategory
    public static final cn.academy.ability.vanilla.vecmanip.CatVecManip vecManip =
            new cn.academy.ability.vanilla.vecmanip.CatVecManip();

    /** Not part of the original mod (baked after the original categories: their ids are kept, see Category#addedContent). */
    @RegCategory
    public static final cn.academy.ability.vanilla.mentalout.CatMentalOut mentalOut =
            new cn.academy.ability.vanilla.mentalout.CatMentalOut();

    /** Not part of the original mod (id 5, after Mental Out). */
    @RegCategory
    public static final cn.academy.ability.vanilla.hydrohand.CatHydroHand hydroHand =
            new cn.academy.ability.vanilla.hydrohand.CatHydroHand();

    /** Not part of the original mod (id 6, after Hydro Hand). */
    @RegCategory
    public static final cn.academy.ability.vanilla.darkmatter.CatDarkMatter darkMatter =
            new cn.academy.ability.vanilla.darkmatter.CatDarkMatter();

    /** Not part of the original mod (id 7, after Dark Matter). */
    @RegCategory
    public static final cn.academy.ability.vanilla.liquidshadow.CatLiquidShadow liquidShadow =
            new cn.academy.ability.vanilla.liquidshadow.CatLiquidShadow();

    /** FMLInitializationEvent callback of the original. */
    public static void init() {
        cn.academy.crafting.MetalFormerRecipes.INSTANCE.add(new net.minecraft.item.ItemStack(cn.academy.ACItems.reinforced_iron_plate),
                new net.minecraft.item.ItemStack(cn.academy.ACItems.needle, 6),
                cn.academy.block.tileentity.TileMetalFormer.Mode.INCISE);
        cn.academy.crafting.MetalFormerRecipes.INSTANCE.add(new net.minecraft.item.ItemStack(net.minecraft.block.Blocks.RAIL),
                new net.minecraft.item.ItemStack(cn.academy.ACItems.needle, 2),
                cn.academy.block.tileentity.TileMetalFormer.Mode.INCISE);
        cn.academy.crafting.MetalFormerRecipes.INSTANCE.add(new net.minecraft.item.ItemStack(cn.academy.ACItems.reinforced_iron_plate, 2),
                new net.minecraft.item.ItemStack(cn.academy.ACItems.coin, 3),
                cn.academy.block.tileentity.TileMetalFormer.Mode.PLATE);
        cn.academy.crafting.MetalFormerRecipes.INSTANCE.add(new net.minecraft.item.ItemStack(cn.academy.ACItems.wafer),
                new net.minecraft.item.ItemStack(cn.academy.ACItems.silbarn),
                cn.academy.block.tileentity.TileMetalFormer.Mode.ETCH);
    }

    public static void addGenericSkills(Category category) {
        Skill bc = new SkillBrainCourse(),
                bca = new SkillBrainCourseAdvanced(),
                mc = new SkillMindCourse();

        bc.setPosition(30, 110);
        bca.setPosition(115, 110);
        mc.setPosition(205, 110);

        category.addSkill(bc);
        category.addSkill(bca);
        category.addSkill(mc);

        bc.addDevCondition(new DevConditionAnySkillOfLevel(3));

        bca.setParent(bc);
        bca.addDevCondition(new DevConditionAnySkillOfLevel(4));

        mc.setParent(bca);
        mc.addDevCondition(new DevConditionAnySkillOfLevel(5));
    }

}
