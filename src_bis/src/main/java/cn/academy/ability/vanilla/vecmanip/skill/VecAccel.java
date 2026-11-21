package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * object VecAccel of VecAccel.scala.
 */
public class VecAccel extends Skill {

    public static final VecAccel INSTANCE = new VecAccel();

    private VecAccel() {
        super("vec_accel", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new VecAccelContext(p));
    }

}
