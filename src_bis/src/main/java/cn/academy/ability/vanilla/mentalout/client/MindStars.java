package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.Entity;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The star in the eyes of the minds around (client only), line A of POWER_DESIGN.md § 11 and its approved clips
 * (tools/mentalout/animatic.py, Star): the anime's four-point star with hollowed sides, in two tones (the lit half
 * white, the other a light grey, measured 204 to 211 on T E09 3m08s and E10 3m32s).
 * <ul>
 * <li>It lights at the signal: from nothing to 1.45 times its size in 0.06 s, its lit half pure white, then its size
 * in 0.22 s; it goes out in 0.25 s, a little smaller.</li>
 * <li>A mind still held: it comes back a second every 4 s, with a smaller flash (1.15 in 0.08 s).</li>
 * <li>A frozen mind (Mental Crash, Exterior; FrozenPose): it stays lit the whole freeze and turns, half a turn a
 * second, the two eyes mirrored (POWER_DESIGN.md § 11.8); it goes out at the freeze's end, still turning.</li>
 * <li>A mind that resists: it lights, then breaks 0.3 s later into its four points, which part 0.07 block as they
 * fade (0.45 s).</li>
 * <li>Its shaded half takes the tone of the spell (pink, red); Shokuhou's own star is pale yellow.</li>
 * </ul>
 * MindStarFeature draws it on the face of the entity.
 */
public final class MindStars {

    private MindStars() {}

    /** The tones (sRGB): the lit half, the shaded half (MOEffects.WHITE, PINK, RED, HER). */
    static final float[][][] TONES = {
            { { 240, 240, 244 }, { 204, 204, 210 } },
            { { 240, 240, 244 }, { 238, 160, 196 } },
            { { 240, 240, 244 }, { 228, 118, 108 } },
            { { 242, 238, 178 }, { 215, 209, 119 } },
    };

    static final double PEAK = 1.45, GROW = 0.06, SETTLE = 0.22, OUT = 0.25, BREAK = 0.45, BREAK_AFTER = 0.3;
    static final double BACK_PEAK = 1.15, BACK_GROW = 0.08, BACK_HOLD = 1.0, RELEASE_HOLD = 0.3;

    static final int LIGHT = 0, BACK = 1, BREAKS = 2;

    /** How fast the star of a frozen mind turns (rad/s): half a turn a second (§ 11.8, B). */
    public static final double SPIN = Math.PI;

    /** The star of one entity: what it is doing (lit at t0, out or broken from t1), in which tone. */
    public static final class Star {
        int kind = LIGHT, tone;
        double t0 = -100, t1 = -100;
        /** Until when its mind is frozen: it stays lit as long (§ 11.8). */
        double held = -100;
        /** Since when it turns (NaN: it doesn't). */
        double spin0 = Double.NaN;

        /** When it goes out (or breaks): a frozen mind's stays lit until the freeze's end. */
        double end() {
            return kind == BREAKS ? t1 : Math.max(t1, held);
        }

        /** How far it has turned at t (radians; 0 if it doesn't turn). */
        double spin(double t) {
            return Double.isNaN(spin0) ? 0 : SPIN * (t - spin0);
        }

        /**
         * At t: { scale, opacity, glint (0 to 1: how far its tones are gone to white), how far its points have parted
         * (blocks), how far it has turned (radians) }, or null if it isn't shown.
         */
        public double[] at(double t) {
            if (t < t0) {
                return null;
            }
            double u = t - t0, peak = kind == BACK ? BACK_PEAK : PEAK, grow = kind == BACK ? BACK_GROW : GROW;
            double scale, alpha, glint;
            if (u < grow) {
                scale = peak * easeOut(u / grow);
                alpha = clamp01(u / 0.03);
                glint = 1;
            } else {
                double k = smooth((u - grow) / SETTLE);
                scale = peak + (1 - peak) * k;
                alpha = 1;
                glint = 1 - k;
            }
            double end = end(), spin = spin(t);
            if (t >= end) {
                double v = (t - end) / (kind == BREAKS ? BREAK : OUT);
                if (v >= 1) {
                    return null;
                }
                if (kind == BREAKS) {
                    return new double[] { scale * (1 - 0.35 * v), alpha * (1 - smooth(v)), 0, 0.012 + 0.07 * easeOut(v),
                            spin };
                }
                return new double[] { scale * (1 - 0.2 * v), alpha * (1 - smooth(v)), 0, 0, spin };
            }
            return new double[] { scale, alpha, glint, 0, spin };
        }

        /** Whether it is still lit at t (not going out). */
        boolean lit(double t) {
            return t >= t0 && t < end();
        }

        boolean over(double t) {
            return t > end() + BREAK;
        }

        /**
         * Its mind is frozen from now until until (FrozenPose.freeze): it stays lit as long, turning; if it wasn't lit
         * (a player come since: the freeze told again), it comes back with its smaller flash.
         */
        public void hold(double now, double until) {
            if (!lit(now) || kind == BREAKS) {
                kind = BACK;
                tone = MOEffects.WHITE;
                t0 = now;
                t1 = now;
                spin0 = now;
            } else if (Double.isNaN(spin0)) {
                spin0 = now;
            }
            held = until;
        }

        /** The freeze is over (its end, death, milk): it goes out from where it is, still turning. */
        public void unhold(double now) {
            if (Double.isNaN(spin0) || kind == BREAKS) {
                return;
            }
            held = Math.min(held, now);
            t1 = Math.min(t1, held);
        }

        /** A star lit again for something else than a freeze no longer turns. */
        void unfrozen(double now) {
            if (held <= now) {
                spin0 = Double.NaN;
            }
        }

        public int tone() {
            return tone;
        }

        /** A star doing what (MOEffects.STAR_LIGHT: lit at t0, out at t1; STAR_BACK; STAR_BREAK: broken at t1). */
        public static Star of(int what, int tone, double t0, double t1) {
            Star s = new Star();
            s.kind = what == MOEffects.STAR_BACK ? BACK : what == MOEffects.STAR_BREAK ? BREAKS : LIGHT;
            s.tone = tone;
            s.t0 = t0;
            s.t1 = t1;
            return s;
        }
    }

    private static final Map<Entity, Star> stars = new WeakHashMap<>();

    public static Star get(Entity e) {
        return stars.get(e);
    }

    private static Star of(Entity e) {
        return stars.computeIfAbsent(e, k -> new Star());
    }

    /** What the server says (MOEffects.STAR_*). */
    public static void apply(Entity e, int what, int tone) {
        double now = GameTimer.getTime();
        switch (what) {
            case MOEffects.STAR_LIGHT -> light(e, tone, now, MOEffects.LIGHT_HOLD);
            case MOEffects.STAR_BACK -> back(e, now);
            case MOEffects.STAR_BREAK -> {
                Star s = of(e);
                s.kind = BREAKS;
                s.tone = tone;
                s.t0 = now;
                s.t1 = now + BREAK_AFTER;
                s.held = -100;
                s.spin0 = Double.NaN;
            }
            case MOEffects.STAR_OUT -> {
                Star s = of(e);
                if (s.lit(now)) {
                    s.t1 = now; // it goes out from where it is
                } else {
                    // the click reaches the mind and lets it go: the star is seen a moment, then goes out
                    s.kind = BACK;
                    s.t0 = now;
                    s.t1 = now + RELEASE_HOLD;
                    s.unfrozen(now);
                }
            }
            default -> {}
        }
    }

    /** The star lights now and goes out after hold seconds. */
    public static void light(Entity e, int tone, double now, double hold) {
        Star s = of(e);
        s.kind = LIGHT;
        s.tone = tone;
        s.t0 = now;
        s.t1 = now + hold;
        s.unfrozen(now);
    }

    /** It comes back a second (6B); still lit (a frozen mind's always is), it only stays longer. */
    static void back(Entity e, double now) {
        Star s = of(e);
        if (s.lit(now)) {
            s.t1 = Math.max(s.t1, now + BACK_HOLD);
            return;
        }
        s.kind = BACK;
        s.t0 = now;
        s.t1 = now + BACK_HOLD;
        s.unfrozen(now);
    }

    /** The mind of e is frozen until until (FrozenPose): its star stays lit as long, turning (§ 11.8). */
    static void hold(Entity e, double now, double until) {
        of(e).hold(now, until);
    }

    /** The freeze of e is over: its star goes out. */
    static void unhold(Entity e, double now) {
        Star s = stars.get(e);
        if (s != null) {
            s.unhold(now);
        }
    }

    /**
     * Shokuhou's star (Berserk Mode) for the given seconds; fresh: it lights with its flash, otherwise it is already
     * there (a player seen again), or only stays longer.
     */
    static void stay(Entity e, double now, double seconds, boolean fresh) {
        Star s = of(e);
        if (seconds <= 0) {
            if (s.lit(now)) {
                s.t1 = now;
            }
            return;
        }
        if (fresh || !s.lit(now)) {
            s.kind = LIGHT;
            s.t0 = fresh ? now : now - 1;
            s.unfrozen(now);
        }
        s.tone = MOEffects.HER;
        s.t1 = now + seconds;
    }

    /** Forgets the stars that are over, and those of the entities gone. */
    static void clean() {
        double now = GameTimer.getTime();
        for (Entity e : new ArrayList<>(stars.keySet())) {
            Star s = stars.get(e);
            if (s == null || e.isRemoved() || s.over(now)) {
                stars.remove(e);
            }
        }
    }

    static void clear() {
        stars.clear();
    }

    // ---- The shape (redesign.star4, draw_star; the HUD's in MOIncantationHUD)

    /**
     * The anime's star: four tips (h up and down, 0.84 h across), joined by curves hollowed toward the centre (their
     * control point at pinch times the sum of the two tips), turned by rot; n points per side, as x, y pairs.
     */
    static double[] outline(double h, double rot, double pinch, int n) {
        double w = h * 0.84;
        double[][] tips = { { 0, h }, { w, 0 }, { 0, -h }, { -w, 0 } };
        double ca = Math.cos(rot), sa = Math.sin(rot);
        double[] pts = new double[8 * n];
        int k = 0;
        for (int side = 0; side < 4; ++side) {
            double[] a = tips[side], b = tips[(side + 1) % 4];
            double qx = (a[0] + b[0]) * pinch, qy = (a[1] + b[1]) * pinch;
            for (int i = 0; i < n; ++i) {
                double t = (double) i / n, s = 1 - t;
                double x = s * s * a[0] + 2 * s * t * qx + t * t * b[0];
                double y = s * s * a[1] + 2 * s * t * qy + t * t * b[1];
                pts[k++] = x * ca - y * sa;
                pts[k++] = x * sa + y * ca;
            }
        }
        return pts;
    }

    /** How far toward the shaded tone a point of the star is (0 to 1): its lower right half (draw_star). */
    static double shade(double x, double y, double h) {
        return smooth((x * 0.6 - y) / (h * 0.35) + 0.5);
    }

    /** The two tones of a star at its glint: { lit r, g, b, shade r, g, b }, 0 to 1. */
    static float[] tones(int tone, double glint) {
        float[][] t = TONES[Math.max(0, Math.min(TONES.length - 1, tone))];
        float[] out = new float[6];
        for (int i = 0; i < 3; ++i) {
            float lit = t[0][i] + (255 - t[0][i]) * (float) glint;
            float sh = t[1][i] + (lit - t[1][i]) * 0.5f * (float) glint;
            out[i] = lit / 255f;
            out[3 + i] = sh / 255f;
        }
        return out;
    }

    static double smooth(double x) {
        x = clamp01(x);
        return x * x * (3 - 2 * x);
    }

    static double easeOut(double x) {
        x = 1 - clamp01(x);
        return 1 - x * x * x;
    }

    static double clamp01(double x) {
        return Math.max(0, Math.min(1, x));
    }

}
