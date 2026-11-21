package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class MineRayLuck extends MineRaysBase {

    public static final MineRayLuck INSTANCE = new MineRayLuck();

    private MineRayLuck() {
        super("luck", 5);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new LuckMRContext(p));
    }

}
