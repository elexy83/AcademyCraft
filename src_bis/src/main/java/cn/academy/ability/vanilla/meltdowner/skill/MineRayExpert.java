package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class MineRayExpert extends MineRaysBase {

    public static final MineRayExpert INSTANCE = new MineRayExpert();

    private MineRayExpert() {
        super("expert", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new ExpertMRContext(p));
    }

}
