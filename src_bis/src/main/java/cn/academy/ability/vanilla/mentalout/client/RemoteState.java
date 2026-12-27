package cn.academy.ability.vanilla.mentalout.client;

import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the remote control of each player around is doing (client only), for RemoteControlItemRender: each skill has
 * its button, like Misaki clicking her remote in the anime (Memory Wipe 1, Mind Leash 2, Affection Implant 3, Mind
 * Scramble 4, Common Enemy 5, Mental Crash 6, Berserk Mode 7, Queen's Guard 8, Exterior her big round button with the
 * star). A cast clicks it: it sinks and lights up, the infrared LED flickers; during an incantation the button glows
 * and the LED blinks, until the cast clicks it (or the cancel puts it out).
 * <p>
 * The arm that holds it (RemotePose, third person; POWER_DESIGN.md § 11.7): an instant skill raises the remote toward
 * the target in 0.12 s and clicks it in 0.1 s (the signal leaves at the middle of the click), holds it 0.35 s and lowers
 * it in 0.25 s; an incantation raises it in 0.18 s and holds it, then clicks it at the cast or lowers it at the cancel.
 * The button lights at the click.
 */
public final class RemoteState {

    private RemoteState() {}

    public static final String EXTERIOR = "nav";

    public static final double RAISE = 0.12, PRESS = 0.10, HOLD = 0.35, LOWER = 0.25, HELD_RAISE = 0.18;

    /** A player's remote: the button in use, when it was clicked, the incantation holding it, the arm's gesture. */
    public static final class State {
        public String button;
        public double pressAt = -100, holdAt = -100, releaseAt = -100, gestureAt = -100;
        public boolean holding, held, cast;
    }

    private static final Map<PlayerEntity, State> states = new WeakHashMap<>();

    private static State of(PlayerEntity player) {
        return states.computeIfAbsent(player, p -> new State());
    }

    /** null if the player's remote did nothing yet. */
    public static State get(PlayerEntity player) {
        return states.get(player);
    }

    /** A click of the button (instant skills): the arm raises the remote, then clicks it. */
    public static void press(PlayerEntity player, String button) {
        State s = of(player);
        double now = GameTimer.getTime();
        s.button = button;
        s.gestureAt = now;
        s.pressAt = now + RAISE;
        s.holding = false;
        s.held = false;
    }

    /** The button held glowing during an incantation, the remote raised. */
    public static void hold(PlayerEntity player, String button) {
        State s = of(player);
        s.button = button;
        s.holdAt = s.gestureAt = GameTimer.getTime();
        s.releaseAt = -100;
        s.holding = true;
        s.held = true;
    }

    /** The incantation ends: cast (the button is clicked) or canceled (it goes out). */
    public static void release(PlayerEntity player, boolean cast) {
        State s = states.get(player);
        if (s == null || !s.holding) {
            return;
        }
        s.holding = false;
        s.releaseAt = GameTimer.getTime();
        s.cast = cast;
        if (cast) {
            s.pressAt = s.releaseAt;
        }
    }

    /**
     * The arm's gesture at now: { how far the remote is raised toward the target (0 down, 1 pointed), the dip of the
     * click (0 to 1) } (tools/mentalout/animatic.py, Gesture).
     */
    public static double[] arm(State s, double now) {
        double u = now - s.gestureAt;
        if (u < 0) {
            return new double[2];
        }
        if (s.held) {
            double raised = smooth(u / HELD_RAISE);
            if (s.holding) {
                return new double[] { raised, 0 };
            }
            double v = now - s.releaseAt;
            if (!s.cast) {
                return new double[] { raised * (1 - smooth(v / LOWER)), 0 };
            }
            double press = v < PRESS ? Math.sin(v / PRESS * Math.PI) : 0;
            if (v >= PRESS + HOLD) {
                raised *= 1 - smooth((v - PRESS - HOLD) / LOWER);
            }
            return new double[] { raised, press };
        }
        double raised;
        if (u < RAISE) {
            raised = smooth(u / RAISE);
        } else if (u < RAISE + PRESS + HOLD) {
            raised = 1;
        } else {
            raised = 1 - smooth((u - RAISE - PRESS - HOLD) / LOWER);
        }
        double v = u - RAISE;
        return new double[] { raised, v >= 0 && v < PRESS ? Math.sin(v / PRESS * Math.PI) : 0 };
    }

    private static double smooth(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    /** How deep the button is pushed in (0 to 1). */
    public static double depth(State s, double now) {
        double t = now - s.pressAt;
        if (t < 0 || t > 0.22) {
            return s.holding ? 0.35 : 0;
        }
        return t < 0.05 ? t / 0.05 : 1 - (t - 0.05) / 0.17;
    }

    /** How bright the button is lit (0 to 1). */
    public static double light(State s, double now) {
        double t = now - s.pressAt, lit = t >= 0 && t < 0.5 ? 1 - t / 0.5 : 0;
        if (s.holding) {
            lit = Math.max(lit, 0.45 + 0.25 * Math.sin((now - s.holdAt) * 7));
        }
        return lit;
    }

    /** Whether the infrared LED is on: it flickers while the signal leaves, blinks during an incantation. */
    public static boolean led(State s, double now) {
        double t = now - s.pressAt;
        if (t >= 0 && t < 0.3) {
            return ((int) (t / 0.04)) % 2 == 0;
        }
        return s.holding && ((int) ((now - s.holdAt) / 0.25)) % 2 == 0;
    }

    /** The color of a button's light: gold, pink for Affection Implant, red for Mind Scramble and Common Enemy. */
    public static int colorOf(String button) {
        if ("b3".equals(button)) {
            return 0xFF7EC0;
        }
        if ("b4".equals(button) || "b5".equals(button)) {
            return 0xFF5A50;
        }
        return 0xFFC83C;
    }

}
