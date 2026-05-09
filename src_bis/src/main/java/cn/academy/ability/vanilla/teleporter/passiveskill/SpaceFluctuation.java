package cn.academy.ability.vanilla.teleporter.passiveskill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Space Fluctuation — Teleporter level 4 passive. Chance to dodge attacks via micro-teleport. */
public class SpaceFluctuation extends Skill {
    public static final SpaceFluctuation INSTANCE = new SpaceFluctuation();
    private SpaceFluctuation() { super("space_fluct", 4); }

    @Environment(EnvType.CLIENT)
    @Override public void activate(ClientRuntime rt, int keyID) {
        // passive — no activation
    }
}
