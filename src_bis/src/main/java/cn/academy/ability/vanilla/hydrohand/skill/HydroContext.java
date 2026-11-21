package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Base context of the Hydro Hand skills (not part of the original mod).
 */
public abstract class HydroContext<S extends Skill> extends Context<S> {

    static final String MSG_PERFORM = "hh_perform";

    /** Generation of the summon whose serpents this context reserved (-1: none, see HydroData). */
    protected int gen = -1;

    protected HydroContext(PlayerEntity player, S skill) {
        super(player, skill);
    }

    protected HydroData data() {
        return HydroData.get(player);
    }

    protected float exp() {
        return ctx.getSkillExp();
    }

    /** Linear interpolation by the skill experience. */
    protected float lerp(float atZero, float atFull) {
        return MathUtils.lerpf(atZero, atFull, ctx.getSkillExp());
    }

    /** Consumes the CP and overload (scaled by the skill config); false if the player can't afford them. */
    protected boolean consume(float overload, float cp) {
        return ctx.consume(overload, cp);
    }

    /** Reserves n serpents for this context (server); false if there aren't enough. */
    protected boolean reserve(int n) {
        HydroData data = data();
        if (!data.reserve(n)) {
            return false;
        }
        gen = data.generation();
        return true;
    }

    /** Whether the serpents reserved by this context still exist (server). */
    protected boolean serpentsAlive() {
        HydroData data = data();
        return gen >= 0 && data.active && data.generation() == gen;
    }

    /** The ticks for a serpent to reach the target (about 1.4 blocks per tick). */
    protected static int flightTicks(Entity from, Entity to) {
        return (int) MathUtils.clampd(3, 12, from.distanceTo(to) / 1.4);
    }

    /**
     * An instant skill: performed on the server when the key goes down (the server aims itself). perform() may keep
     * the context alive for a few ticks (the serpents' flight), then the context terminates itself.
     */
    public abstract static class Press<S extends Skill> extends HydroContext<S> {

        private boolean performed;
        private int waited;

        protected Press(PlayerEntity player, S skill) {
            super(player, skill);
        }

        @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
        private void hp_keyDown() {
            sendToServer(MSG_PERFORM);
        }

        @Listener(channel = MSG_PERFORM, side = Side.SERVER)
        private void hp_perform() {
            if (performed) {
                return;
            }
            performed = true;
            boolean keep = false;
            try {
                keep = perform();
            } finally {
                if (!keep) {
                    terminate();
                }
            }
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void hp_tick() {
            // The perform message never came, or the context outlived its flight
            if (++waited > (performed ? 200 : 40)) {
                terminate();
            }
        }

        /**
         * Server side.
         * @return true to keep the context alive (it terminates itself later)
         */
        protected abstract boolean perform();

    }

    /** A skill used while the key is held: the context ends when the key is released. */
    public abstract static class Hold<S extends Skill> extends HydroContext<S> {

        protected Hold(PlayerEntity player, S skill) {
            super(player, skill);
        }

        @Listener(channel = MSG_KEYUP, side = Side.CLIENT)
        private void hh_keyUp() {
            terminate();
        }

        @Listener(channel = MSG_KEYABORT, side = Side.CLIENT)
        private void hh_keyAbort() {
            terminate();
        }

    }

}
