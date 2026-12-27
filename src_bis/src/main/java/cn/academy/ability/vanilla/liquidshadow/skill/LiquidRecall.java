package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;

/**
 * Liquid Recall (Liquid Shadow, level 4, passive): the thrown liquid (javelin, disc) comes back from much further:
 * the recovery range goes from 2.5 to 10.5 - 22.5 blocks (LSHelper#recoveryRange). Progresses with the recoveries.
 */
public class LiquidRecall extends Skill {

    public static final LiquidRecall INSTANCE = new LiquidRecall();

    private LiquidRecall() {
        super("liquid_recall", 4);
        canControl = false;
    }

}
