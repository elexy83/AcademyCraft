package cn.academy.ability.vanilla.liquidshadow.client;

import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.addScaled;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.cross;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.unit;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidShapes.ball;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidShapes.blob;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidShapes.chain;

/**
 * The liquid of Liquid Shadow gathering into a weapon, or melting back out of it (client only): the liquid of the
 * approved animatics (tools/liquidshadow/animatic.py hammer_liquid, animatic_more.py blade_liquid, animatic2.py
 * pick_liquid and jav_liquid), drawn before the modelled weapon (LiquidModel) appears. In the frame of the weapon's
 * pose: its origin the hands, z along the weapon, x across it (the hammer's head, the blade's edge, the pick's points,
 * the javelin's width), sizes times its scale.
 */
final class LiquidForms {

    private LiquidForms() {}

    static double ease(double u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
    }

    /** The hammer, u 0..1: the liquid runs out of the hands both ways along the haft, then the head swells. */
    static void hammer(LiquidShapes.Sink out, LiquidModel.Pose p, double u) {
        double k = p.scale, S = 1.8 * k;
        double run = ease(Math.min(1, u / 0.6));
        double[] G = p.o, d = p.z, h = p.x;
        int n = Math.max(2, (int) (16 * run) + 2);
        double[] r = new double[n];
        for (int i = 0; i < n; ++i) {
            r[i] = (0.05 + 0.014 * Math.sin(7 * i + 9 * u)) * k;
        }
        chain(out, addScaled(G, d, -0.35 * S * run), addScaled(G, d, 1.0 * S * run), r, n);
        ball(out, G, 0.085 * (1 - 0.4 * run) * k);
        double g = ease((u - 0.4) / 0.6);
        if (g > 0) {
            double[] c = addScaled(G, d, 1.0 * S);
            blob(out, c, (0.45 * g + 0.03) * k, (0.18 * g + 0.03) * k, (0.18 * g + 0.03) * k, h, d);
            ball(out, addScaled(c, h, 0.42 * g * k), (0.09 * g + 0.01) * k);
            ball(out, addScaled(c, h, -0.42 * g * k), (0.09 * g + 0.01) * k);
        }
    }

    /** The blade, g 0..1: the liquid's reach along it (forming; melting back from its tip with g going down). */
    static void blade(LiquidShapes.Sink out, LiquidModel.Pose p, double g) {
        double k = p.scale;
        double[] H = p.o, d = p.z, u = p.x;
        double L = -0.12 + 1.27 * g;
        int n = Math.max(2, (int) (18 * g) + 2);
        double[] r = new double[n];
        for (int i = 0; i < n; ++i) {
            r[i] = (0.034 * (1 - 0.55 * i / (n - 1)) + 0.008 * Math.sin(6 * i + 20 * g) + 0.01) * k;
        }
        chain(out, addScaled(H, d, -0.12 * k), addScaled(H, d, L * k), r, n);
        ball(out, H, (0.05 * (1 - 0.5 * g) + 0.012) * k);
        if (g > 0.25) {
            blob(out, addScaled(H, d, 0.15 * k), 0.07 * g * k, 0.03 * k, 0.02 * k, u, unit(cross(d, u))); // the guard
        }
    }

    /** The pick, g 0..1: the liquid runs up the haft, then spreads into the head. */
    static void pick(LiquidShapes.Sink out, LiquidModel.Pose p, double g) {
        double k = p.scale;
        double[] H = p.o, d = p.z, u = p.x;
        double run = ease(Math.min(1, g / 0.6));
        int n = Math.max(2, (int) (14 * run) + 2);
        double[] r = new double[n];
        for (int i = 0; i < n; ++i) {
            r[i] = (0.03 + 0.008 * Math.sin(6 * i + 20 * g)) * k;
        }
        double[] a = addScaled(H, d, -0.12 * k);
        chain(out, a, addScaled(a, d, 0.84 * run * k), r, n);
        ball(out, H, (0.05 * (1 - 0.5 * run) + 0.012) * k);
        double h = ease((g - 0.45) / 0.55);
        if (h > 0) {
            blob(out, addScaled(H, d, (0.70 - 0.05 * h) * k), (0.42 * h + 0.02) * k, 0.045 * k, 0.03 * k, u, d);
        }
    }

    /** The javelin, g 0..1: the liquid runs out of the hand both ways, then the head spreads at its end. */
    static void javelin(LiquidShapes.Sink out, LiquidModel.Pose p, double g) {
        double k = p.scale;
        double[] P = p.o, D = p.z, w = p.x;
        double run = ease(Math.min(1, g / 0.7));
        int n = Math.max(2, (int) (20 * run) + 2);
        double[] r = new double[n];
        for (int i = 0; i < n; ++i) {
            r[i] = (0.022 + 0.006 * Math.sin(7 * i + 20 * g)) * k;
        }
        chain(out, addScaled(P, D, -0.95 * run * k), addScaled(P, D, 1.2 * run * k), r, n);
        ball(out, P, (0.05 * (1 - 0.5 * run) + 0.012) * k);
        double h = ease((g - 0.55) / 0.45);
        if (h > 0) {
            blob(out, addScaled(P, D, 1.2 * k), (0.17 * h + 0.02) * k, (0.045 * h + 0.01) * k, 0.015 * k, D, w);
        }
    }

}
