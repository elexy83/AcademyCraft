package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class JetEngine extends Skill {

    public static final JetEngine INSTANCE = new JetEngine();

    private JetEngine() {
        super("jet_engine", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new JEContext(p));
    }

}
