package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;

/**
 * Matter Body (Dark Matter, level 1, passive): while the wings are out, Strength and Resistance I (0 %), II (33 %),
 * III (67 %). Applied and progressing in DarkMatterData.
 */
public class MatterBody extends Skill {

    public static final MatterBody INSTANCE = new MatterBody();

    private MatterBody() {
        super("matter_body", 1);
        canControl = false;
    }

}
