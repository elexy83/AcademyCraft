package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD
 */
public class Meltdowner extends Skill {

    public static final Meltdowner INSTANCE = new Meltdowner();

    private Meltdowner() {
        super("meltdowner", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new MDContext(p));
    }

}
