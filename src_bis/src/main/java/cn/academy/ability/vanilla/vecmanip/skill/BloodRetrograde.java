package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * object BloodRetrograde of BloodRetrograde.scala.
 */
public class BloodRetrograde extends Skill {

    public static final BloodRetrograde INSTANCE = new BloodRetrograde();

    private BloodRetrograde() {
        super("blood_retro", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new BloodRetroContext(p));
    }

}
