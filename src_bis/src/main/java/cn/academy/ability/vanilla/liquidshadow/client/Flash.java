package cn.academy.ability.vanilla.liquidshadow.client;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import org.joml.Matrix4f;

/**
 * The white streaks of the clone's clips (animatic_clone_b.py: streak, burst and their ls_flash material): the trail of
 * what flies fast (the tip of the whip, the head of the hammer, a clone's thrown javelin) and the burst of a blow. Added
 * to what is behind them like the clips' glow (RenderLayer#getLightning), not lit, without outline, always facing the
 * eye: ribbons as wide as the clips' tubes, their ends brought to a point. Client only.
 */
public final class Flash {

    private Flash() {}

    /** How much white is added (the clips: an emission of 1.4, 45 % see-through). */
    private static final float ALPHA = 0.8f;
    /** How long a burst lasts (s), from a little before its blow. */
    private static final double BEFORE = 0.01, AFTER = 0.09;

    public static VertexConsumer buffer(VertexConsumerProvider vcp) {
        return vcp.getBuffer(RenderLayer.getLightning());
    }

    /** Whether the burst of a blow at t0 shows at t. */
    public static boolean bursting(double t, double t0) {
        return t >= t0 - BEFORE && t <= t0 + AFTER;
    }

    /**
     * A streak through the first n points (in the space of m, where the eye is too): as wide as a tube of radius r0 at
     * its first point, r1 at its last. The points that didn't move are passed over (what stopped: its trail shortens);
     * nothing if none did.
     */
    public static void streak(VertexConsumer vc, Matrix4f m, double[][] all, int count, double r0, double r1,
                              double[] eye) {
        double[][] pts = new double[count][];
        double[] rad = new double[count];
        int n = 0;
        for (int i = 0; i < count; ++i) {
            double[] p = all[i];
            if (n > 0) {
                double[] q = pts[n - 1];
                double dx = p[0] - q[0], dy = p[1] - q[1], dz = p[2] - q[2];
                if (dx * dx + dy * dy + dz * dz < 1e-8) {
                    continue;
                }
            }
            pts[n] = p;
            rad[n++] = r0 + (r1 - r0) * i / Math.max(1, count - 1.0);
        }
        if (n < 2) {
            return;
        }
        double[][] l = new double[n][], r = new double[n][];
        double[] first = null, last = null, side = null;
        for (int i = 0; i < n; ++i) {
            double[] p = pts[i], a = pts[Math.max(0, i - 1)], b = pts[Math.min(n - 1, i + 1)];
            double[] t = unit(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
            if (t == null) {
                t = last;
            }
            if (t == null) {
                continue;
            }
            if (first == null) {
                first = t;
            }
            last = t;
            double vx = eye[0] - p[0], vy = eye[1] - p[1], vz = eye[2] - p[2];
            double[] s = unit(t[1] * vz - t[2] * vy, t[2] * vx - t[0] * vz, t[0] * vy - t[1] * vx);
            if (s != null) {
                side = s;
            }
            if (side == null) {
                continue;
            }
            double w = rad[i];
            l[i] = new double[] { p[0] + side[0] * w, p[1] + side[1] * w, p[2] + side[2] * w };
            r[i] = new double[] { p[0] - side[0] * w, p[1] - side[1] * w, p[2] - side[2] * w };
        }
        if (first == null || l[0] == null || l[n - 1] == null) {
            return;
        }
        for (int i = 0; i + 1 < n; ++i) {
            if (l[i] != null && l[i + 1] != null) {
                quad(vc, m, l[i], r[i], r[i + 1], l[i + 1]);
            }
        }
        double[] p = pts[0], q = pts[n - 1];
        double w0 = rad[0], w1 = rad[n - 1];
        double[] c0 = { p[0] - first[0] * w0, p[1] - first[1] * w0, p[2] - first[2] * w0 };
        double[] c1 = { q[0] + last[0] * w1, q[1] + last[1] * w1, q[2] + last[2] * w1 };
        quad(vc, m, l[0], r[0], c0, c0);
        quad(vc, m, l[n - 1], r[n - 1], c1, c1);
    }

    /**
     * White streaks flying out of a blow at `at` (in the space of m, where the eye is too), now t seconds on the time
     * of the blow t0, for 0.1 s: count of them round it in the plane facing the eye, from rIn to rOut, going on out
     * as they thin.
     */
    public static void burst(VertexConsumer vc, Matrix4f m, double[] at, double t, double t0, int count, double rIn,
                             double rOut, double width, double[] eye) {
        if (!bursting(t, t0)) {
            return;
        }
        double k = (t - t0 + BEFORE) / (BEFORE + AFTER);
        double[] cd = unit(eye[0] - at[0], eye[1] - at[1], eye[2] - at[2]);
        if (cd == null) {
            return;
        }
        double[] u = unit(-cd[2], 0, cd[0]); // across the view, level
        if (u == null) {
            u = new double[] { 1, 0, 0 };
        }
        double[] v = unit(u[1] * cd[2] - u[2] * cd[1], u[2] * cd[0] - u[0] * cd[2], u[0] * cd[1] - u[1] * cd[0]);
        double in = rIn + 0.35 * k, out = rOut + 0.55 * k;
        double[][] seg = new double[2][];
        for (int j = 0; j < count; ++j) {
            double a = 2 * Math.PI * j / count + 0.3, c = Math.cos(a), s = Math.sin(a);
            double dx = u[0] * c + v[0] * s, dy = u[1] * c + v[1] * s, dz = u[2] * c + v[2] * s;
            seg[0] = new double[] { at[0] + dx * in, at[1] + dy * in, at[2] + dz * in };
            seg[1] = new double[] { at[0] + dx * out, at[1] + dy * out, at[2] + dz * out };
            streak(vc, m, seg, 2, width * (1 - k) + 0.003, 0.002, eye);
        }
    }

    private static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return l < 1e-9 ? null : new double[] { x / l, y / l, z / l };
    }

    /** Both ways round: one of them faces the eye (the layer culls the other). */
    private static void quad(VertexConsumer vc, Matrix4f m, double[] a, double[] b, double[] c, double[] d) {
        vertex(vc, m, a);
        vertex(vc, m, b);
        vertex(vc, m, c);
        vertex(vc, m, d);
        vertex(vc, m, d);
        vertex(vc, m, c);
        vertex(vc, m, b);
        vertex(vc, m, a);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, double[] p) {
        vc.vertex(m, (float) p[0], (float) p[1], (float) p[2]).color(1f, 1f, 1f, ALPHA);
    }

}
