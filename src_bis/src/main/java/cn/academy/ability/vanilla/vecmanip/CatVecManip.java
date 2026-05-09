package cn.academy.ability.vanilla.vecmanip;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.vecmanip.skill.*;

/**
 * Vector Manipulation ability category — physics-based force skills.
 * Original: CatVecManip.java (Forge 1.12.2)
 */
public class CatVecManip extends Category {

    public static final Skill
        directedShock   = DirectedShock.INSTANCE,
        groundshock     = Groundshock.INSTANCE,
        vecAccel        = VecAccel.INSTANCE,
        vecDeviation    = VecDeviation.INSTANCE,
        directedBlast   = DirectedBlastwave.INSTANCE,
        stormWing       = StormWing.INSTANCE,
        bloodRetrograde = BloodRetrograde.INSTANCE,
        vecReflection   = VecReflection.INSTANCE,
        plasmaCannon    = PlasmaCannon.INSTANCE;

    public CatVecManip() {
        super("vecmanip");
        setColorStyle(0, 0, 0);

        directedShock.setPosition(16, 45);
        groundshock.setPosition(64, 85);
        vecAccel.setPosition(76, 40);
        vecDeviation.setPosition(145, 53);
        directedBlast.setPosition(136, 80);
        stormWing.setPosition(130, 20);
        bloodRetrograde.setPosition(204, 83);
        vecReflection.setPosition(210, 50);
        plasmaCannon.setPosition(175, 14);

        // Lv1
        addSkill(directedShock);
        addSkill(groundshock);
        // Lv2
        addSkill(vecAccel);
        addSkill(vecDeviation);
        // Lv3
        addSkill(directedBlast);
        addSkill(stormWing);
        // Lv4
        addSkill(bloodRetrograde);
        addSkill(vecReflection);
        // Lv5
        addSkill(plasmaCannon);

        VanillaCategories.addGenericSkills(this);

        // Deps (original uses setParent(skill) with no required-exp — defaults to 0.0f)
        groundshock.setParent(directedShock);
        vecAccel.setParent(directedShock);
        vecDeviation.setParent(vecAccel);
        directedBlast.setParent(groundshock);
        stormWing.setParent(vecAccel);
        bloodRetrograde.setParent(directedBlast);
        vecReflection.setParent(vecDeviation);
        plasmaCannon.setParent(stormWing);
    }
}
