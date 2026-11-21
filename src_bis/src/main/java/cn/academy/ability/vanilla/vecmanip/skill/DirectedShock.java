package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * object DirectedShock of DirectedShock.scala.
 */
public class DirectedShock extends Skill {

    public static final DirectedShock INSTANCE = new DirectedShock();

    private DirectedShock() {
        super("dir_shock", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new ShockContext(p));
    }

}
