package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * object Groundshock of Groundshock.scala.
 */
public class Groundshock extends Skill {

    public static final Groundshock INSTANCE = new Groundshock();

    private Groundshock() {
        super("ground_shock", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new GroundshockContext(p));
    }

}
