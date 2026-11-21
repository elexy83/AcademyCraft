package cn.academy.ability.vanilla.mentalout;

import cn.academy.ability.Category;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.mentalout.skill.*;

/**
 * Mental Out, the ability of Shokuhou Misaki: mind control through a remote control. Not part of the original mod.
 * Every skill needs the remote control (academy:remote_control) in a hand.
 */
public class CatMentalOut extends Category {

    public CatMentalOut() {
        super("mentalout");
        addedContent = true; // id 4, after the original categories
        addedOrder = 1;
        setColorStyle(255, 196, 60, 120);

        // No link crosses an icon (the extra dependency Mind Scramble -> Common Enemy is drawn too, see Common)
        MemoryWipe.INSTANCE.setPosition(14, 48);
        MindLeash.INSTANCE.setPosition(54, 16);
        AffectionImplant.INSTANCE.setPosition(100, 16);
        MindScramble.INSTANCE.setPosition(92, 50);
        CommonEnemy.INSTANCE.setPosition(142, 30);
        MentalCrash.INSTANCE.setPosition(100, 80);
        QueensGuard.INSTANCE.setPosition(190, 16);
        BerserkMode.INSTANCE.setPosition(152, 58);
        Exterior.INSTANCE.setPosition(208, 76);

        // Level 1
        addSkill(MemoryWipe.INSTANCE);
        addSkill(MindLeash.INSTANCE);

        // 2
        addSkill(AffectionImplant.INSTANCE);
        addSkill(MindScramble.INSTANCE);

        // 3
        addSkill(CommonEnemy.INSTANCE);
        addSkill(MentalCrash.INSTANCE);

        // 4
        addSkill(BerserkMode.INSTANCE);
        addSkill(QueensGuard.INSTANCE);

        // 5
        addSkill(Exterior.INSTANCE);

        MindLeash.INSTANCE.setParent(MemoryWipe.INSTANCE, 0.3f);
        AffectionImplant.INSTANCE.setParent(MindLeash.INSTANCE, 0.65f);
        MindScramble.INSTANCE.setParent(MemoryWipe.INSTANCE, 0.75f);
        CommonEnemy.INSTANCE.setParent(AffectionImplant.INSTANCE, 0.45f);
        CommonEnemy.INSTANCE.addSkillDep(MindScramble.INSTANCE, 0.55f);
        MentalCrash.INSTANCE.setParent(MemoryWipe.INSTANCE, 1.0f);
        BerserkMode.INSTANCE.setParent(MentalCrash.INSTANCE, 0.3f);
        QueensGuard.INSTANCE.setParent(CommonEnemy.INSTANCE, 0.8f);
        Exterior.INSTANCE.setParent(MentalCrash.INSTANCE, 1.0f);

        VanillaCategories.addGenericSkills(this);
    }

}
