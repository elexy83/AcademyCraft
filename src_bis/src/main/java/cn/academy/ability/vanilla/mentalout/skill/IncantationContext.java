package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.DelegateState;
import cn.academy.ability.context.IConsumptionProvider;
import cn.academy.ability.context.IStateProvider;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * A Mental Out skill with an incantation: hold the key (3 s at 0 % to 1 s at 100 %), release once ready to cast.
 * Releasing early cancels without any cost. The visuals (HUD, particles, hand) are in MentalOutClientContexts.Incant.
 */
public abstract class IncantationContext<S extends Skill> extends MentalOutContext<S>
        implements IStateProvider, IConsumptionProvider {

    /** Server to client: the skill was cast. */
    public static final String MSG_CAST = "mo_cast";

    /** Holding the key longer than this after the incantation is ready cancels it. */
    private static final int MAX_HOLD = 200;
    private static final int LATENCY_TOLERANCE = 10;

    protected final int incantTicks;

    private boolean started;
    private int ticks;
    private int serverTicks;

    protected IncantationContext(PlayerEntity player, S skill) {
        super(player, skill);
        incantTicks = (int) MathUtils.lerpf(60, 20, ctx.getSkillExp());
    }

    /** Client (local): ticks of incantation so far. */
    public int getTicks() {
        return ticks;
    }

    public int getIncantTicks() {
        return incantTicks;
    }

    /** Client (local): whether the key is held. */
    public boolean isIncanting() {
        return started;
    }

    @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
    private void ic_keyDown() {
        started = checkRemoteLocal();
    }

    @Listener(channel = MSG_TICK, side = Side.CLIENT)
    private void ic_tick() {
        if (!isLocal() || !started) {
            return;
        }
        if (!MentalOutHelper.holdsRemote(player)) {
            started = false;
            MentalOutHelper.fail(player, "need_remote");
            terminate();
            return;
        }
        ++ticks;
        if (ticks > incantTicks + MAX_HOLD) {
            started = false;
            terminate();
        }
    }

    @Listener(channel = MSG_KEYUP, side = Side.CLIENT)
    private void ic_keyUp() {
        if (!started) {
            return;
        }
        started = false;
        if (ticks >= incantTicks) {
            sendToServer(MSG_PERFORM);
        } else {
            terminate();
        }
    }

    @Listener(channel = MSG_KEYABORT, side = Side.CLIENT)
    private void ic_keyAbort() {
        if (started) {
            started = false;
            terminate();
        }
    }

    /** Server, when the incantation begins: false stops it (the subclass tells the player why). */
    protected boolean serverCanStart() {
        return true;
    }

    @Listener(channel = MSG_TICK, side = Side.SERVER)
    private void ic_serverTick() {
        ++serverTicks;
        if (serverTicks == 1 && !serverCanStart()) {
            terminate();
            return;
        }
        if (!MentalOutHelper.holdsRemote(player) || serverTicks > incantTicks + MAX_HOLD + 100) {
            terminate();
        }
    }

    @Listener(channel = MSG_PERFORM, side = Side.SERVER)
    private void ic_perform() {
        try {
            if (serverTicks + LATENCY_TOLERANCE >= incantTicks && MentalOutHelper.holdsRemote(player) && perform()) {
                sendToClient(MSG_CAST);
            }
        } finally {
            terminate();
        }
    }

    /**
     * Server side, once the incantation is complete.
     * @return whether the skill was cast
     */
    protected abstract boolean perform();

    /** The CP cost, shown on the CP bar while incanting. */
    protected abstract float cpCost();

    @Override
    public DelegateState getState() {
        return ticks >= incantTicks ? DelegateState.ACTIVE : DelegateState.CHARGE;
    }

    @Override
    public float getConsumptionHint() {
        return cpCost();
    }

}
