package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;

/**
 * @author WeAthFolD, KSkun
 */
public class MarkTeleport extends Skill {

    public static final MarkTeleport INSTANCE = new MarkTeleport();

    private MarkTeleport() {
        super("mark_teleport", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new MTContext(p));
    }

}
