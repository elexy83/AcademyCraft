package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class CurrentCharging extends Skill {

    public static final CurrentCharging INSTANCE = new CurrentCharging();

    private CurrentCharging() {
        super("charging", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new ChargingContext(p));
    }

}
