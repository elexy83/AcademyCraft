package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * An instant Mental Out skill: performed on the server when the key goes down (the server aims itself), as the click
 * of the remote sends the signal: the arm raises the remote in 0.12 s and presses its button in 0.1 s, the signal leaves
 * at the middle of the click (0.17 s; POWER_DESIGN.md § 11.7): the server performs SIGNAL_DELAY ticks after the
 * message of the key, the network's own delay making up the rest.
 */
public abstract class TargetedContext<S extends Skill> extends MentalOutContext<S> {

    static final int SIGNAL_DELAY = 2;
    /** A context whose message never came ends anyway. */
    private static final int TIMEOUT = 40;

    private int ticks, performAt = -1;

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
        if (performAt < 0) {
            performAt = ticks + SIGNAL_DELAY;
        }
    }

    @Listener(channel = MSG_TICK, side = Side.SERVER)
    private void tc_tick() {
        ++ticks;
        if (performAt >= 0 && ticks >= performAt) {
            try {
                if (MentalOutHelper.holdsRemote(player)) {
                    perform();
                }
            } finally {
                terminate();
            }
        } else if (ticks > TIMEOUT) {
            terminate();
        }
    }

    /** Server side. */
    protected abstract void perform();

}
