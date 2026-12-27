package cn.academy.ability.vanilla.liquidshadow;

import cn.academy.ability.Category;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.liquidshadow.skill.*;

/**
 * Liquid Shadow, the ability of Kouzaku Mitori: control of a high density liquid (liquid metal). Not part of the
 * original mod. The skills use capsules of liquid metal (made in the Imag Fusor) from the inventory.
 */
public class CatLiquidShadow extends Category {

    public CatLiquidShadow() {
        super("liquidshadow");
        addedContent = true; // id 7, after the original categories, Mental Out, Hydro Hand and Dark Matter
        addedOrder = 4;
        setColorStyle(200, 210, 228, 120);

        // Every requirement is linked in the tree (Common), no link crosses an icon
        LiquidBlade.INSTANCE.setPosition(14, 40);
        LiquidPick.INSTANCE.setPosition(52, 72);
        LiquidJavelin.INSTANCE.setPosition(56, 14);
        LiquidHammer.INSTANCE.setPosition(96, 86);
        LiquidArmor.INSTANCE.setPosition(140, 62);
        RicochetDisc.INSTANCE.setPosition(100, 30);
        ShadowClone.INSTANCE.setPosition(184, 70);
        LiquidRecall.INSTANCE.setPosition(146, 14);
        EnchantedAlloy.INSTANCE.setPosition(196, 24);
        SpikeRain.INSTANCE.setPosition(220, 92);

        // Level 1
        addSkill(LiquidBlade.INSTANCE);
        addSkill(LiquidPick.INSTANCE);

        // 2
        addSkill(LiquidJavelin.INSTANCE);
        addSkill(LiquidHammer.INSTANCE);

        // 3
        addSkill(LiquidArmor.INSTANCE);
        addSkill(RicochetDisc.INSTANCE);

        // 4
        addSkill(ShadowClone.INSTANCE);
        addSkill(LiquidRecall.INSTANCE);

        // 5
        addSkill(EnchantedAlloy.INSTANCE);
        addSkill(SpikeRain.INSTANCE);

        LiquidPick.INSTANCE.setParent(LiquidBlade.INSTANCE, 0.2f);
        LiquidJavelin.INSTANCE.setParent(LiquidBlade.INSTANCE, 0.5f);
        LiquidHammer.INSTANCE.setParent(LiquidPick.INSTANCE, 0.5f);
        LiquidArmor.INSTANCE.setParent(LiquidPick.INSTANCE, 0.6f);
        LiquidArmor.INSTANCE.addSkillDep(LiquidHammer.INSTANCE, 0.25f);
        RicochetDisc.INSTANCE.setParent(LiquidJavelin.INSTANCE, 0.65f);
        ShadowClone.INSTANCE.setParent(LiquidArmor.INSTANCE, 0.9f);
        LiquidRecall.INSTANCE.setParent(RicochetDisc.INSTANCE, 0.4f);
        EnchantedAlloy.INSTANCE.setParent(LiquidRecall.INSTANCE, 0.5f);
        SpikeRain.INSTANCE.setParent(ShadowClone.INSTANCE, 0.6f);

        VanillaCategories.addGenericSkills(this);
    }

}
