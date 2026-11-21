package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class RayBarrage extends Skill {

    public static final RayBarrage INSTANCE = new RayBarrage();

    private RayBarrage() {
        super("ray_barrage", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new RBContext(p));
    }

}
