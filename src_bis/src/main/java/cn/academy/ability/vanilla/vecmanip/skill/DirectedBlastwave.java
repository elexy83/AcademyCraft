package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * object DirectedBlastwave of DirectedBlastwave.scala.
 */
public class DirectedBlastwave extends Skill {

    public static final DirectedBlastwave INSTANCE = new DirectedBlastwave();

    private DirectedBlastwave() {
        super("dir_blast", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, player -> new BlastwaveContext(player));
    }

}
