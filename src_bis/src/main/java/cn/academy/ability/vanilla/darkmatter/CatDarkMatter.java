package cn.academy.ability.vanilla.darkmatter;

import cn.academy.ability.Category;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.darkmatter.skill.*;

/**
 * Dark Matter, the ability of Kakine Teitoku: matter that doesn't exist in this world. Not part of the original mod.
 * The skills need the wings of Dark Wings (see DarkMatterData), except the passives Transmutation and Unknown Matter.
 */
public class CatDarkMatter extends Category {

    public CatDarkMatter() {
        super("darkmatter");
        addedContent = true; // id 6, after the original categories, Mental Out and Hydro Hand
        addedOrder = 3;
        setColorStyle(245, 245, 255, 120);

        // Every requirement is linked in the tree (Common), no link crosses an icon
        DarkWings.INSTANCE.setPosition(14, 40);
        MatterBody.INSTANCE.setPosition(50, 80);
        WingStrike.INSTANCE.setPosition(52, 22);
        GlitteringGale.INSTANCE.setPosition(96, 8);
        WingLance.INSTANCE.setPosition(98, 52);
        MatterSphere.INSTANCE.setPosition(140, 30);
        SkywardWings.INSTANCE.setPosition(140, 80);
        SunlightPrism.INSTANCE.setPosition(186, 8);
        Transmutation.INSTANCE.setPosition(180, 58);
        UnknownMatter.INSTANCE.setPosition(218, 38);

        // Level 1
        addSkill(DarkWings.INSTANCE);
        addSkill(MatterBody.INSTANCE);
        addSkill(WingStrike.INSTANCE);

        // 2
        addSkill(GlitteringGale.INSTANCE);
        addSkill(WingLance.INSTANCE);

        // 3
        addSkill(MatterSphere.INSTANCE);
        addSkill(SkywardWings.INSTANCE);

        // 4
        addSkill(SunlightPrism.INSTANCE);
        addSkill(Transmutation.INSTANCE);

        // 5
        addSkill(UnknownMatter.INSTANCE);

        MatterBody.INSTANCE.setParent(DarkWings.INSTANCE, 0.5f);
        WingStrike.INSTANCE.setParent(DarkWings.INSTANCE, 0.0f);
        GlitteringGale.INSTANCE.setParent(WingStrike.INSTANCE, 0.4f);
        WingLance.INSTANCE.setParent(WingStrike.INSTANCE, 0.8f);
        MatterSphere.INSTANCE.setParent(GlitteringGale.INSTANCE, 0.5f);
        MatterSphere.INSTANCE.addSkillDep(WingLance.INSTANCE, 0.2f);
        SkywardWings.INSTANCE.setParent(WingLance.INSTANCE, 1.0f);
        SunlightPrism.INSTANCE.setParent(MatterSphere.INSTANCE, 0.65f);
        Transmutation.INSTANCE.setParent(MatterSphere.INSTANCE, 0.8f);
        UnknownMatter.INSTANCE.setParent(MatterSphere.INSTANCE, 1.0f);
        UnknownMatter.INSTANCE.addSkillDep(Transmutation.INSTANCE, 0.5f);

        VanillaCategories.addGenericSkills(this);
    }

}
