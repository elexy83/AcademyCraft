package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LiquidShadowData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Base context of the Liquid Shadow skills (not part of the original mod).
 */
public abstract class LSContext<S extends Skill> extends Context<S> {

    static final String MSG_PERFORM = "ls_perform";

    protected LSContext(PlayerEntity player, S skill) {
        super(player, skill);
    }

    protected LiquidShadowData data() {
        return LiquidShadowData.get(player);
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

    /** Enchanted Alloy progresses when it changes a skill. */
    protected void alloyExp() {
        if (LSHelper.alloy(player) >= 0) {
            AbilityContext.of(player, EnchantedAlloy.INSTANCE).addSkillExp(0.002f);
        }
    }

    /**
     * An instant skill: performed on the server when the key goes down (the server aims itself). perform() may keep
     * the context alive (Spike Rain's fall), then it terminates itself.
     */
    public abstract static class Press<S extends Skill> extends LSContext<S> {

        private boolean performed;
        private int waited;

        protected Press(PlayerEntity player, S skill) {
            super(player, skill);
        }

        @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
        private void lp_keyDown() {
            sendToServer(MSG_PERFORM);
        }

        @Listener(channel = MSG_PERFORM, side = Side.SERVER)
        private void lp_perform() {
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
        private void lp_tick() {
            if (++waited > (performed ? 300 : 40)) {
                terminate();
            }
        }

        /**
         * Server side.
         * @return true to keep the context alive (it terminates itself later)
         */
        protected abstract boolean perform();

    }

    /**
     * A skill aimed or charged while the key is held, then performed on the server when it is released (if held long
         * enough).
     */
    public abstract static class Charge<S extends Skill> extends LSContext<S> {

        private boolean started, done;
        protected int ticks;
        /** Set by release(): the context stays that many ticks more, then landed() (the hammer's swing). */
        protected int linger;

        protected Charge(PlayerEntity player, S skill) {
            super(player, skill);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void lc_start() {
            started = start();
            if (!started) {
                terminate();
            }
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void lc_tick() {
            if (done) {
                if (linger > 0 && --linger == 0) {
                    try {
                        landed();
                    } finally {
                        terminate();
                    }
                }
                return;
            }
            if (started && ++ticks > 200) {
                terminate();
            }
        }

        @Listener(channel = MSG_KEYUP, side = Side.CLIENT)
        private void lc_keyUp() {
            sendToServer(MSG_PERFORM);
        }

        @Listener(channel = MSG_KEYABORT, side = Side.CLIENT)
        private void lc_keyAbort() {
            terminate();
        }

        @Listener(channel = MSG_PERFORM, side = Side.SERVER)
        private void lc_release() {
            boolean keep = false;
            try {
                if (started && !done) {
                    done = true;
                    release();
                    keep = linger > 0;
                }
            } finally {
                if (!keep) {
                    terminate();
                }
            }
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void lc_end() {
            if (started) {
                try {
                    if (linger > 0) { // cut short (the key aborted): it still lands
                        linger = 0;
                        landed();
                    }
                } finally {
                    end();
                }
            }
        }

        /** Server, when the key goes down: false stops the skill (the subclass tells the player why). */
        protected abstract boolean start();

        /** Server, when the key is released. */
        protected abstract void release();

        /** Server, linger ticks after release() if it set linger. */
        protected void landed() {}

        /** Server, when the skill ends (released or cancelled). */
        protected abstract void end();

    }

}
