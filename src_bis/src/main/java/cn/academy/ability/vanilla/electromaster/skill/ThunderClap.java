package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * @author WeAthFolD, KSkun
 */
public class ThunderClap extends Skill {

    public static final int MIN_TICKS = 40;
    public static final int MAX_TICKS = 60;

    public static final ThunderClap INSTANCE = new ThunderClap();

    private ThunderClap() {
        super("thunder_clap", 5);
    }

    public static float getDamage(float exp, int ticks) { return lerpf(36, 72, exp) * lerpf(1.0f, 1.2f, (ticks - 40.0f) / 60.0f); }
    public static float getRange(float exp) { return lerpf(15, 30, exp); }
    public static int getCooldown(float exp, int ticks) { return (int) (ticks * lerpf(10, 6, exp)); }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new ThunderClapContext(p));
    }

}
