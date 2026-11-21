package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class ThunderBolt extends Skill {

    public static final double RANGE = 20d;
    public static final double AOE_RANGE = 8d;

    public static final ThunderBolt INSTANCE = new ThunderBolt();

    private ThunderBolt() {
        super("thunder_bolt", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyId) {
        activateSingleKey(rt, keyId, p -> new ThunderBoltContext(p));
    }

}
