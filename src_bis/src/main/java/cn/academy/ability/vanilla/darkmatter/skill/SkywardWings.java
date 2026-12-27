package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;

/**
 * Skyward Wings (Dark Matter, level 3, passive): while the wings are out, the player flies (like in creative mode)
 * instead of double jumping. The flight costs CP (DarkMatterData).
 */
public class SkywardWings extends Skill {

    public static final SkywardWings INSTANCE = new SkywardWings();

    private SkywardWings() {
        super("skyward_wings", 3);
        canControl = false;
    }

}
