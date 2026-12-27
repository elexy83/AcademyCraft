package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;

/**
 * Unknown Matter (Dark Matter, level 5, passive): matter that obeys no law of this world. The damage of the Dark
 * Matter skills ignores 20 % to 100 % of the armor and goes through Meltdowner's Light Shield and VecManip's Vector
 * Reflection and Vector Deviation (DarkMatterHelper#attack, #pierces). Progresses with these hits.
 */
public class UnknownMatter extends Skill {

    public static final UnknownMatter INSTANCE = new UnknownMatter();

    private UnknownMatter() {
        super("unknown_matter", 5);
        canControl = false;
    }

}
