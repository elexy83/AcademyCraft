package cn.academy.ability.vanilla.meltdowner.passiveskill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Radiation Intensify — Meltdowner level 1 passive. Boosts meltdowner damage. */
public class RadiationIntensify extends Skill {
    public static final RadiationIntensify INSTANCE = new RadiationIntensify();
    private RadiationIntensify() { super("rad_intensify", 1); }

    @Environment(EnvType.CLIENT)
    @Override public void activate(ClientRuntime rt, int keyID) {
        // passive — no activation
    }
}
