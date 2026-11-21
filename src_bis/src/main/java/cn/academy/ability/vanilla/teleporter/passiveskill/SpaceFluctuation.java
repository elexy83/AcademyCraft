package cn.academy.ability.vanilla.teleporter.passiveskill;

import cn.academy.ability.Skill;

/**
 * @author WeAthFolD
 */
public class SpaceFluctuation  extends Skill
{
    public static final SpaceFluctuation instance = new SpaceFluctuation();

    public SpaceFluctuation()
    {
        super("space_fluct", 4);
        this.canControl = false;
    }

}
