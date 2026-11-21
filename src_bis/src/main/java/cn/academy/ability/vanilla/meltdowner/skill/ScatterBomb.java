package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun, Paindar
 */
public class ScatterBomb extends Skill {

    public static final ScatterBomb INSTANCE = new ScatterBomb();

    private ScatterBomb() {
        super("scatter_bomb", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new SBContext(p));
    }

}
