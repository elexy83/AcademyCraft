package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Base context of the Dark Matter skills (not part of the original mod).
 */
public abstract class DMContext<S extends Skill> extends Context<S> {

    static final String MSG_PERFORM = "dm_perform";

    protected DMContext(PlayerEntity player, S skill) {
        super(player, skill);
    }

    protected DarkMatterData data() {
        return DarkMatterData.get(player);
    }

    /** Linear interpolation by the skill experience. */
    protected float lerp(float atZero, float atFull) {
        return MathUtils.lerpf(atZero, atFull, ctx.getSkillExp());
    }

    /** Consumes the CP and overload (scaled by the skill config); false if the player can't afford them. */
    protected boolean consume(float overload, float cp) {
        return ctx.consume(overload, cp);
    }

    /**
     * An instant skill: performed on the server when the key goes down (the server aims itself). What perform() leaves
     * for later (later(): the blow arrives when its animation does, POWER_DESIGN.md § 10.7) keeps the context alive.
     */
    public abstract static class Press<S extends Skill> extends DMContext<S> {

        /** The longest the context waits for what was left for later (ticks). */
        private static final int MAX_LATER = 200;

        private boolean performed;
        private int waited, ticks;
        private final List<Later> later = new ArrayList<>();

        private record Later(int due, Runnable task) {}

        protected Press(PlayerEntity player, S skill) {
            super(player, skill);
        }

        @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
        private void dp_keyDown() {
            sendToServer(MSG_PERFORM);
        }

        @Listener(channel = MSG_PERFORM, side = Side.SERVER)
        private void dp_perform() {
            if (performed) {
                return;
            }
            performed = true;
            try {
                perform();
            } finally {
                if (later.isEmpty()) {
                    terminate();
                }
            }
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void dp_tick() {
            if (!performed) {
                if (++waited > 40) {
                    terminate(); // the perform message never came
                }
                return;
            }
            ++ticks;
            List<Later> due = new ArrayList<>();
            later.removeIf(l -> l.due() <= ticks && due.add(l));
            try {
                for (Later l : due) {
                    l.task().run();
                }
            } finally {
                if (later.isEmpty() || ticks > MAX_LATER) {
                    later.clear();
                    terminate();
                }
            }
        }

        /** Server side, from perform(): runs task in ticks (now if 0 or less). */
        protected void later(int ticks, Runnable task) {
            if (ticks <= 0) {
                task.run();
            } else {
                later.add(new Later(this.ticks + ticks, task));
            }
        }

        /** Server side. */
        protected abstract void perform();

    }

    /** A skill used while the key is held: the context ends when the key is released. */
    public abstract static class Hold<S extends Skill> extends DMContext<S> {

        protected Hold(PlayerEntity player, S skill) {
            super(player, skill);
        }

        @Listener(channel = MSG_KEYUP, side = Side.CLIENT)
        private void dh_keyUp() {
            terminate();
        }

        @Listener(channel = MSG_KEYABORT, side = Side.CLIENT)
        private void dh_keyAbort() {
            terminate();
        }

    }

}
