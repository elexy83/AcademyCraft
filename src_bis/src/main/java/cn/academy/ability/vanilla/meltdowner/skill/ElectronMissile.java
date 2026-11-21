package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class ElectronMissile extends Skill {

    public static final ElectronMissile INSTANCE = new ElectronMissile();

    private ElectronMissile() {
        super("electron_missile", 5);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new EMContext(p));
    }

}
