package cn.academy.ability.vanilla.hydrohand;

import cn.academy.ability.Category;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.hydrohand.skill.*;

/**
 * Hydro Hand, the ability of Wannai Kinuho: water manipulation. Not part of the original mod.
 * The skills use the water serpents summoned by Water Serpents (see HydroData); without an available serpent no skill
 * can be cast, except Rain Barrage.
 */
public class CatHydroHand extends Category {

    public CatHydroHand() {
        super("hydrohand");
        addedContent = true; // id 5, after the original categories and Mental Out
        addedOrder = 2;
        setColorStyle(80, 176, 255, 120);

        // Every requirement is linked in the tree (Common), no link crosses an icon
        WaterSerpents.INSTANCE.setPosition(14, 44);
        SerpentStrike.INSTANCE.setPosition(52, 12);
        HydroSphere.INSTANCE.setPosition(60, 66);
        HydraRush.INSTANCE.setPosition(100, 32);
        AquaArmor.INSTANCE.setPosition(106, 78);
        SerpentVortex.INSTANCE.setPosition(146, 14);
        CoolingFlow.INSTANCE.setPosition(152, 80);
        Typhoon.INSTANCE.setPosition(160, 46);
        HydroDrill.INSTANCE.setPosition(202, 22);
        RainBarrage.INSTANCE.setPosition(206, 68);

        // Level 1
        addSkill(WaterSerpents.INSTANCE);
        addSkill(SerpentStrike.INSTANCE);

        // 2
        addSkill(HydroSphere.INSTANCE);
        addSkill(HydraRush.INSTANCE);

        // 3
        addSkill(AquaArmor.INSTANCE);
        addSkill(SerpentVortex.INSTANCE);

        // 4
        addSkill(CoolingFlow.INSTANCE);
        addSkill(Typhoon.INSTANCE);
        addSkill(HydroDrill.INSTANCE);

        // 5
        addSkill(RainBarrage.INSTANCE);

        SerpentStrike.INSTANCE.setParent(WaterSerpents.INSTANCE, 0.0f);
        // Water Serpents 20 %: the second serpent
        HydroSphere.INSTANCE.setParent(WaterSerpents.INSTANCE, 0.2f);
        HydroSphere.INSTANCE.addSkillDep(SerpentStrike.INSTANCE, 0.2f);
        HydraRush.INSTANCE.setParent(SerpentStrike.INSTANCE, 0.8f);
        HydraRush.INSTANCE.addSkillDep(HydroSphere.INSTANCE, 0.4f);
        AquaArmor.INSTANCE.setParent(HydroSphere.INSTANCE, 0.8f);
        SerpentVortex.INSTANCE.setParent(HydraRush.INSTANCE, 0.5f);
        CoolingFlow.INSTANCE.setParent(AquaArmor.INSTANCE, 0.65f);
        Typhoon.INSTANCE.setParent(SerpentVortex.INSTANCE, 0.8f);
        HydroDrill.INSTANCE.setParent(Typhoon.INSTANCE, 0.5f);
        RainBarrage.INSTANCE.setParent(Typhoon.INSTANCE, 1.0f);

        VanillaCategories.addGenericSkills(this);
    }

}
