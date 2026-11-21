package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class MineRayBasic extends MineRaysBase {

    public static final MineRayBasic INSTANCE = new MineRayBasic();

    private MineRayBasic() {
        super("basic", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new BasicMRContext(p));
    }

}
