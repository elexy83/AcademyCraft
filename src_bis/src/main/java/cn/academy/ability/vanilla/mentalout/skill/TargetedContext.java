package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * An instant Mental Out skill: performed on the server when the key goes down (the server aims itself).
 */
public abstract class TargetedContext<S extends Skill> extends MentalOutContext<S> {

    protected TargetedContext(PlayerEntity player, S skill) {
        super(player, skill);
    }

    @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
    private void tc_keyDown() {
        if (checkRemoteLocal()) {
            sendToServer(MSG_PERFORM);
        }
    }

    @Listener(channel = MSG_PERFORM, side = Side.SERVER)
    private void tc_perform() {
        try {
            if (MentalOutHelper.holdsRemote(player)) {
                perform();
            }
        } finally {
            terminate();
        }
    }

    /** Server side. */
    protected abstract void perform();

}
