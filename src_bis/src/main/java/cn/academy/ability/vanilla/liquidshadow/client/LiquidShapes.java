package cn.academy.ability.vanilla.liquidshadow.client;

import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.add;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.addScaled;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.axes;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.dot;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.scale;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.smoothstep;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.sub;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.unit;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.v;

/**
 * The shapes of Liquid Shadow's weapons and effects in liquid metal (client only): the hammer, the javelin, the
 * ricochet disc, the items (sword, pickaxe, capsule) and the effects (drops, the crown of the hammer's slam, the needles
 * of Spike Rain, streams, puddles, waves). Each is built into the shared MetalGrid, given at once to a {@link Sink}
 * (LiquidMetal through the GL11 emulation, or a vertex consumer). The math of tools/liquidshadow/weapons.py.
 */
public final class LiquidShapes {

    private LiquidShapes() {}

    /** Draws a grid as soon as it is built. */
    public interface Sink {
        void accept(MetalGrid g);

        /** Draws a modelled weapon placed by the pose, if the sink can (LiquidMetal#sink). */
        default void model(LiquidModel m, LiquidModel.Pose p, LiquidModel.Deform d) {}
    }

    private static final double[] PX = new double[160], PY = new double[160], PZ = new double[160], RX = new double[160],
            RY = new double[160];
    private static final double[] UP = { 0, 1, 0 }, DOWN = { 0, -1, 0 };

    /** A unit vector perpendicular to d. */
    static double[] perp(double[] d) {
        double[] a = Math.abs(d[1]) < 0.9 ? v(-d[2], 0, d[0]) : v(0, d[2], -d[1]);
        return unit(a);
    }

    static double[] cross(double[] a, double[] b) {
        return LiquidMath.cross(a, b);
    }

    private static void spine(int i, double[] p, double rx, double ry) {
        PX[i] = p[0];
        PY[i] = p[1];
        PZ[i] = p[2];
        RX[i] = rx;
        RY[i] = ry;
    }

    private static MetalGrid loft(int n, int sides, double[] a0) {
        return MetalGrid.loft(PX, PY, PZ, RX, RY, n, sides, a0, null);
    }

    /** Two waves running over a shape (displacement along its rough normal). */
    static void ripple(MetalGrid g, double t, double amp, double k, double w) {
        g.computeNormals();
        for (int i = 0; i < g.size(); ++i) {
            double x = g.x[i], y = g.y[i], z = g.z[i];
            double ph1 = (x * 0.8 + y * 1.0 + z * 0.3) * k - t * w, ph2 = (-x * 0.4 + y * 0.7 - z * 0.9) * k * 0.8 - t * w * 1.3;
            double d = amp * (Math.sin(ph1) + 0.6 * Math.sin(ph2));
            g.x[i] += g.nx[i] * d;
            g.y[i] += g.ny[i] * d;
            g.z[i] += g.nz[i] * d;
        }
    }

    // ---- the hammer

    private static final double[][] HEAD_HALF = { { -0.5, 0 }, { -0.5, 0.17 }, { -0.497, 0.222 }, { -0.487, 0.252 },
            { -0.47, 0.268 }, { -0.44, 0.273 }, { -0.395, 0.264 }, { -0.375, 0.251 }, { -0.355, 0.262 },
            { -0.22, 0.246 }, { -0.1, 0.238 }, { 0, 0.236 } };

    /**
     * The hammer: its handle from the hands (pivot) along dirv, its head across it along s (in the plane of the swing:
     * a face strikes the ground). size 0..1 (gathering, melting); charge: ripples on the head, drips under it;
     * squash: the impact (the head flattened along s); tremble: shaking with the charge.
     */
    public static void hammer(Sink out, double[] pivot, double[] dirv, double[] s, double size, double t, double charge,
                              double squash, double tremble) {
        if (size <= 0.02) {
            return;
        }
        double[] off = scale(v(Math.sin(t * 61), Math.sin(t * 53 + 1), Math.sin(t * 47 + 2)), 0.012 * tremble);
        double[] grip = add(addScaled(pivot, dirv, 0.2), off);
        double L = 1.3 * size;
        double[] side = unit(cross(dirv, s));
        // the handle: a pommel under the hands, rings of liquid flowing up toward the head
        double[][] prof = new double[6 + 16 + 2][];
        double[][] base = { { -0.32, 0 }, { -0.31, 0.045 }, { -0.29, 0.068 }, { -0.255, 0.072 }, { -0.215, 0.058 }, { -0.17, 0.05 } };
        System.arraycopy(base, 0, prof, 0, 6);
        for (int k = 1; k <= 16; ++k) {
            prof[5 + k] = new double[] { -0.17 + (L - 0.05 + 0.17) * k / 16, 0.05 };
        }
        prof[22] = new double[] { L - 0.02, 0.064 };
        prof[23] = new double[] { L + 0.03, 0.085 };
        double rs = Math.pow(size, 0.3);
        for (int i = 0; i < prof.length; ++i) {
            double d = prof[i][0];
            double flow = 1 + 0.12 * Math.pow(Math.max(0, Math.sin((d - t * 1.6) * 9)), 6);
            double r = prof[i][1] * rs * flow;
            spine(i, addScaled(grip, dirv, d), r, r);
        }
        out.accept(loft(prof.length, 10, side));
        // the head
        double[] c = addScaled(grip, dirv, L + 0.05 + 0.236 * size);
        double hs = size * (1 - 0.18 * squash), hr = size * (1 + 0.12 * squash);
        int n = HEAD_HALF.length * 2 - 1;
        for (int i = 0; i < n; ++i) {
            double[] q = i < HEAD_HALF.length ? HEAD_HALF[i] : HEAD_HALF[n - 1 - i];
            double x = i < HEAD_HALF.length ? q[0] : -q[0];
            spine(i, addScaled(c, s, x * hs), q[1] * hr, q[1] * hr);
        }
        MetalGrid head = loft(n, 20, dirv);
        if (charge > 0) {
            ripple(head, t * 2.5, 0.006 + 0.012 * charge, 16, 6);
        }
        out.accept(head);
        // drips falling from under the head while it is held
        if (charge > 0) {
            for (int i = 0; i < 2; ++i) {
                double ph = (t * 0.9 + i * 0.5) % 1.0;
                double[] at = add(addScaled(c, DOWN, 0.24 * size), scale(s, 0.25 * (i == 1 ? 1 : -1) * size));
                if (ph < 0.6) {
                    double r = 0.03 * smoothstep(0, 0.6, ph);
                    drop(out, addScaled(at, DOWN, r * 0.8), DOWN, r, 1.4);
                } else {
                    double f = (ph - 0.6) / 0.4;
                    drop(out, addScaled(at, DOWN, 0.03 + 4.9 * (f * 0.5) * (f * 0.5) * 1.6), DOWN, 0.026, 2.2);
                }
            }
        }
    }

    // ---- the javelin

    /** (distance from the tail / length, half width, flatness) along a javelin. */
    private static final double[][] JAVELIN = { { 0, 0, 1 }, { 0.012, 0.03, 1 }, { 0.03, 0.044, 1 }, { 0.055, 0.04, 1 },
            { 0.08, 0.03, 1 }, { 0.11, 0.031, 1 }, { 0.3, 0.031, 1 }, { 0.5, 0.031, 1 }, { 0.69, 0.032, 1 },
            { 0.715, 0.044, 1 }, { 0.735, 0.046, 1 }, { 0.75, 0.033, 1 }, { 0.77, 0.04, 0.5 }, { 0.81, 0.07, 0.3 },
            { 0.85, 0.082, 0.26 }, { 0.89, 0.074, 0.26 }, { 0.93, 0.052, 0.28 }, { 0.965, 0.026, 0.32 },
            { 0.99, 0.006, 0.4 }, { 1, 0, 0.4 } };

    /**
     * The javelin from tail to tip: a leaf blade, a collar, the shaft, a drop at its tail; taking shape from its
     * middle (grow 0..1); rings of liquid flowing toward the tip.
     */
    public static void javelin(Sink out, double[] tail, double[] tip, double grow, double t) {
        if (grow <= 0.02) {
            return;
        }
        double[] mid = add(tail, scale(sub(tip, tail), 0.45));
        tail = add(mid, scale(sub(tail, mid), grow));
        tip = add(mid, scale(sub(tip, mid), grow));
        double[] dv = sub(tip, tail);
        double L = Math.sqrt(dot(dv, dv));
        if (L < 1e-6) {
            return;
        }
        double[] d = scale(dv, 1 / L);
        double g = 0.4 + 0.6 * grow;
        int n = 0;
        for (int i = 0; i < JAVELIN.length - 1 && n < 150; ++i) {
            double s0 = JAVELIN[i][0], w0 = JAVELIN[i][1], f0 = JAVELIN[i][2];
            double s1 = JAVELIN[i + 1][0], w1 = JAVELIN[i + 1][1], f1 = JAVELIN[i + 1][2];
            int m = Math.max(1, (int) ((s1 - s0) / 0.025));
            for (int k = 0; k < m; ++k) {
                double q = (double) k / m, sv = s0 + (s1 - s0) * q, w = w0 + (w1 - w0) * q, f = f0 + (f1 - f0) * q;
                double ring = sv > 0.1 && sv < 0.68 ? 1 + 0.16 * Math.pow(Math.max(0, Math.sin((sv - t * 0.9) * 38)), 8) : 1;
                spine(n++, addScaled(tail, d, sv * L), w * g * ring, w * g * ring * f);
            }
        }
        double[] last = JAVELIN[JAVELIN.length - 1];
        spine(n++, addScaled(tail, d, L), last[1], last[1]);
        out.accept(loft(n, 12, perp(d)));
    }

    /** A small leaf blade from base along d, len long (the end of a clone's whip). */
    public static void javelinBlade(Sink out, double[] base, double[] dir, double len) {
        if (len < 0.01) {
            return;
        }
        double[] d = unit(dir);
        double[][] prof = { { -0.05, 0, 1 }, { 0, 0.014, 0.7 }, { 0.15, 0.03, 0.35 }, { 0.4, 0.042, 0.26 },
                { 0.65, 0.034, 0.26 }, { 0.85, 0.018, 0.3 }, { 1, 0, 0.4 } };
        double k = len / 0.22;
        for (int i = 0; i < prof.length; ++i) {
            double w = prof[i][1] * k;
            spine(i, addScaled(base, d, prof[i][0] * len), w, w * prof[i][2]);
        }
        out.accept(loft(prof.length, 10, perp(d)));
    }

    // ---- the ricochet disc

    /** A chakram of liquid metal: a ring with six curved teeth on its edge, a hub, three curved spokes. */
    public static void disc(Sink out, double[] c, double spin, double t, double[] normal) {
        double[] nrm = unit(normal), a = perp(nrm), b = cross(nrm, a);
        int n1 = 60, n2 = 10;
        MetalGrid g = MetalGrid.get(n1, n2);
        g.closedRows = true;
        for (int i = 0; i < n1; ++i) {
            double th = Math.PI * 2 * i / n1 + spin;
            double dx = a[0] * Math.cos(th) + b[0] * Math.sin(th), dy = a[1] * Math.cos(th) + b[1] * Math.sin(th),
                    dz = a[2] * Math.cos(th) + b[2] * Math.sin(th);
            double saw = (6 * (th - spin) / (Math.PI * 2)) % 1.0;
            double tooth = 0.075 * Math.pow(saw, 2.2), wobble = 1 + 0.03 * Math.sin(th * 3 + t * 5);
            for (int j = 0; j < n2; ++j) {
                double al = Math.PI * 2 * j / n2, ca = Math.cos(al), sa = Math.sin(al);
                double w = ca > 0 ? 0.055 + tooth : 0.042;
                double thick = ca > 0 ? 0.022 * (1 - 0.55 * Math.pow(Math.abs(ca), 3)) : 0.026;
                double rr = 0.3 * wobble + w * ca, hh = thick * sa;
                g.set(i * n2 + j, c[0] + dx * rr + nrm[0] * hh, c[1] + dy * rr + nrm[1] * hh, c[2] + dz * rr + nrm[2] * hh);
            }
        }
        out.accept(g);
        out.accept(MetalGrid.ellipsoid(c[0], c[1], c[2], 0.105, 0.04, 0.105, 8, 16,
                new double[] { a[0], a[1], a[2], nrm[0], nrm[1], nrm[2], b[0], b[1], b[2] }));
        for (int k = 0; k < 3; ++k) {
            double th = spin + Math.PI * 2 * k / 3;
            double[] p0 = add(c, scale(add(scale(a, Math.cos(th)), scale(b, Math.sin(th))), 0.08));
            double[] p1 = add(c, scale(add(scale(a, Math.cos(th + 0.5)), scale(b, Math.sin(th + 0.5))), 0.29));
            double[] m = add(c, scale(add(scale(a, Math.cos(th + 0.15)), scale(b, Math.sin(th + 0.15))), 0.19));
            spine(0, p0, 0.02, 0.012);
            spine(1, add(scale(m, 0.5), scale(add(p0, p1), 0.25)), 0.016, 0.01);
            spine(2, p1, 0.018, 0.012);
            out.accept(loft(3, 8, nrm));
        }
    }

    // ---- effects

    /** A drop: a ball stretched along its motion, a longer tail behind. */
    public static void drop(Sink out, double[] p, double[] dir, double r, double stretch) {
        if (r < 0.004) {
            return;
        }
        double[] d = dot(dir, dir) > 1e-12 ? unit(dir) : UP, a = perp(d), b = cross(d, a);
        double w = r / Math.sqrt(stretch);
        MetalGrid g = MetalGrid.ellipsoid(0, 0, 0, w, r * stretch, w, 5, 8, null);
        for (int k = 0; k < g.size(); ++k) {
            double x = g.x[k], y = g.y[k] < 0 ? g.y[k] * 1.5 : g.y[k], z = g.z[k];
            g.x[k] = p[0] + a[0] * x + d[0] * y + b[0] * z;
            g.y[k] = p[1] + a[1] * x + d[1] * y + b[1] * z;
            g.z[k] = p[2] + a[2] * x + d[2] * y + b[2] * z;
        }
        out.accept(g);
    }

    /** A needle of Spike Rain: from its base, pointing along d (toward the ground), thin, sharp; melting shortens it. */
    public static void needle(Sink out, double[] base, double[] dir, double L, double r, double melt) {
        double[] d = unit(dir);
        double[][] prof = { { -0.04, 0 }, { -0.03, 0.6 }, { 0, 1 }, { 0.12, 0.85 }, { 0.4, 0.55 }, { 0.75, 0.25 }, { 1, 0 } };
        double k = 1 - melt;
        for (int i = 0; i < prof.length; ++i) {
            double rr = prof[i][1] * r * (1 + 0.6 * melt);
            spine(i, addScaled(base, d, prof[i][0] * L * k), rr, rr);
        }
        out.accept(loft(prof.length, 8, perp(d)));
    }

    /** The crown of a splash: n spikes on a circle of radius R, each rising to about h, bent outward, a drop on top. */
    public static void crown(Sink out, double[] c, double R, double h, int n, int seed) {
        if (h <= 0.01) {
            return;
        }
        for (int i = 0; i < n; ++i) {
            double th = Math.PI * 2 * (i + 0.3 * Math.sin(i * 7.3 + seed)) / n;
            double[] d = v(Math.cos(th), 0, Math.sin(th));
            double hh = h * (0.7 + 0.3 * Math.sin(i * 3.7 + seed));
            double[] base = addScaled(c, d, R);
            for (int k = 0; k < 6; ++k) {
                double s = k / 5.0;
                double rr = k == 5 ? 0 : 0.045 * Math.pow(1 - s, 0.8) * Math.min(1, h * 3) + 0.004;
                spine(k, add(addScaled(base, d, 0.18 * hh * s * s), v(0, hh * s, 0)), rr, rr);
            }
            double[] tip = v(PX[5], PY[5], PZ[5]);
            out.accept(loft(6, 6, null));
            drop(out, add(addScaled(tip, d, 0.02), v(0, 0.04, 0)), UP, 0.022, 1.3);
        }
    }

    /** A wave of liquid spreading on the ground: a ring of radius R, its section w wide, rippling. */
    public static void ringWave(Sink out, double[] c, double R, double w, double t) {
        int seg = Math.max(24, (int) (R * 24)), n2 = 8;
        MetalGrid g = MetalGrid.get(seg, n2);
        g.closedRows = true;
        for (int i = 0; i < seg; ++i) {
            double a = Math.PI * 2 * i / seg, ca = Math.cos(a), sa = Math.sin(a);
            double cy = c[1] + w * 0.35 * (1 + 0.3 * Math.sin(a * 5 + t * 6));
            for (int j = 0; j < n2; ++j) {
                double al = Math.PI * 2 * j / n2, rr = R + w * Math.cos(al);
                g.set(i * n2 + j, c[0] + ca * rr, cy + w * 0.45 * Math.sin(al), c[2] + sa * rr);
            }
        }
        out.accept(g);
    }

    /** A puddle: a flat lens on the ground, its edge wavering. */
    public static void puddle(Sink out, double[] c, double r, double h, double t, double lumps) {
        if (r < 0.01) {
            return;
        }
        MetalGrid g = MetalGrid.ellipsoid(0, 0, 0, r, h, r, 6, 24, null);
        for (int k = 0; k < g.size(); ++k) {
            double ang = Math.atan2(g.z[k], g.x[k]);
            double f = 1 + lumps * Math.sin(ang * 5 + t * 2) * Math.sin(ang * 3 - t);
            g.x[k] = c[0] + g.x[k] * f;
            g.y[k] = c[1] + Math.max(0, g.y[k]);
            g.z[k] = c[2] + g.z[k] * f;
        }
        out.accept(g);
    }

    /** A stream of liquid along points (pts[0] the head, rounded): r0 at the head, thinning to r1. */
    public static void stream(Sink out, double[][] pts, int n, double r0, double r1) {
        if (n < 2) {
            return;
        }
        double[] d0 = unit(sub(pts[0], pts[1]));
        spine(0, addScaled(pts[0], d0, r0 * 0.9), 0, 0);
        for (int k = 0; k < n; ++k) {
            double r = r0 + (r1 - r0) * k / (n - 1);
            spine(k + 1, pts[k], r, r);
        }
        out.accept(loft(n + 1, 8, null));
    }

    // ---- the liquid gathering into a weapon or melting back (the metaballs of the animatics: chains, balls, blobs)

    /** A chain of liquid from a to b through n points (n >= 2), radius r[i] at each, rounded at both ends. */
    public static void chain(Sink out, double[] a, double[] b, double[] r, int n) {
        double[] d = sub(b, a);
        double L = Math.sqrt(dot(d, d));
        double[] u = L > 1e-9 ? scale(d, 1 / L) : UP;
        double r0 = r[0], r1 = r[n - 1];
        int m = 0;
        for (int k = 0; k < 3; ++k) {
            double ph = Math.PI / 6 * k;
            spine(m++, addScaled(a, u, -r0 * Math.cos(ph)), r0 * Math.sin(ph), r0 * Math.sin(ph));
        }
        for (int i = 0; i < n && m < 150; ++i) {
            spine(m++, addScaled(a, d, i / (double) (n - 1)), r[i], r[i]);
        }
        for (int k = 2; k >= 0; --k) {
            double ph = Math.PI / 6 * k;
            spine(m++, addScaled(b, u, r1 * Math.cos(ph)), r1 * Math.sin(ph), r1 * Math.sin(ph));
        }
        out.accept(loft(m, 12, perp(u)));
    }

    /**
     * A tube of liquid along n points (n <= 140), radius r[i] at each: open at its start (inside what it comes out of),
     * rounded at its end; a0: the sections' first axis (null: chosen). The arm of a clone (CloneRender).
     */
    public static void tube(Sink out, double[][] pts, double[] r, int n, double[] a0) {
        if (n < 2) {
            return;
        }
        int m = 0;
        for (int i = 0; i < n && m < 140; ++i) {
            spine(m++, pts[i], r[i], r[i]);
        }
        double[] u = unit(sub(pts[n - 1], pts[n - 2]));
        double r1 = r[n - 1];
        for (int k = 2; k >= 0; --k) {
            double ph = Math.PI / 6 * k;
            spine(m++, addScaled(pts[n - 1], u, r1 * Math.cos(ph)), r1 * Math.sin(ph), r1 * Math.sin(ph));
        }
        out.accept(loft(m, 16, a0));
    }

    /**
     * A flat leaf of liquid (the blade at the end of a clone's whip): from base along d (unit), its width across along
     * hint, its thickness across that; pointed at its end.
     */
    public static void leaf(Sink out, double[] base, double[] d, double length, double width, double thick, double[] hint) {
        int n = 25;
        for (int i = 0; i < n; ++i) {
            double t = i / (double) (n - 1);
            double w = width * Math.pow(Math.sin(Math.PI * Math.min(1, 0.18 + t * 1.05)), 0.8) * Math.pow(1 - t, 0.35) +
                    0.0012;
            double th = thick * Math.sqrt(1 - t) + 0.0008;
            spine(i, addScaled(base, d, length * t), w, th);
        }
        out.accept(loft(n, 14, hint));
    }

    /** A ball of liquid. */
    public static void ball(Sink out, double[] c, double r) {
        if (r > 0.003) {
            out.accept(MetalGrid.ellipsoid(c[0], c[1], c[2], r, r, r, 7, 12, null));
        }
    }

    /** A blob of liquid: radius ra along a, rb along b, rc along a x b (a, b unit and perpendicular). */
    public static void blob(Sink out, double[] c, double ra, double rb, double rc, double[] a, double[] b) {
        double[] n = cross(a, b);
        out.accept(MetalGrid.ellipsoid(c[0], c[1], c[2], ra, rb, rc, 8, 14,
                new double[] { a[0], a[1], a[2], b[0], b[1], b[2], n[0], n[1], n[2] }));
    }

    // ---- the items (model space of an item: its block from 0 to 1, laid along the diagonal like a sprite)

    /** Lays a model made standing (along +y, its middle at mid) along the item's diagonal, scaled. */
    private static void diagonal(MetalGrid g, double mid, double k) {
        double c = Math.sqrt(0.5);
        for (int i = 0; i < g.size(); ++i) {
            double x = g.x[i] * k, y = (g.y[i] - mid) * k, z = g.z[i] * k;
            g.x[i] = 0.5 + x * c + y * c;
            g.y[i] = 0.5 - x * c + y * c;
            g.z[i] = 0.5 + z;
        }
    }

    /** Along the sword (y): the bottom of its pommel, the grip, the flare into the blade, the blade, the tip. */
    private static final double POMMEL_Y = -0.105, GRIP_Y = -0.06, FLARE_Y = 0.2, BLADE_Y = 0.37, TIP_Y = 1.27;

    /**
     * Along the blade (sv 0 where it is fully a blade, 1 at the tip): the x of its edge and of its spine (it curves,
     * the edge convex, ending in a clipped point), its thickness at the spine. Into o[0..2].
     */
    private static void bladeLines(double sv, double[] o) {
        double curve = -0.05 * sv * sv;
        double w = 0.12 + 0.012 * Math.sin(Math.PI * Math.min(1, sv / 0.6)) - 0.02 * sv;
        w *= 1 - Math.pow(smoothstep(0.74, 1, sv), 0.85);
        double edge = 0.06 - 0.034 * smoothstep(0.82, 1, sv) + curve;
        o[0] = edge;
        o[1] = edge - w;
        o[2] = 0.034 * (1 - 0.42 * sv) * (1 - 0.6 * smoothstep(0.8, 1, sv));
    }

    /**
     * The half thickness across the blade (u 0 at the spine, 1 at the edge): a rounded spine, a groove along it, a flat
     * face, the bevel of the edge.
     */
    private static double bladeHalf(double u, double th) {
        double h;
        if (u < 0.08) {
            h = th / 2 * Math.sqrt(Math.max(0, 1 - Math.pow((0.08 - u) / 0.08, 2)) * 0.75 + 0.25);
        } else if (u < 0.74) {
            h = th / 2 * (1 - 0.12 * (u - 0.08) / 0.66);
        } else {
            h = th / 2 * 0.88 * Math.pow(1 - (u - 0.74) / 0.26, 1.1);
        }
        h *= 1 - 0.4 * Math.exp(-Math.pow((u - 0.24) / 0.055, 2));
        return Math.max(h, 0.0005);
    }

    private static final double[] LINES = new double[3];

    /**
     * The sword of Liquid Blade: one piece of liquid metal from the pommel to the tip, round at the grip (a spiral ridge
     * around it), flaring smoothly into a single edged, slightly curved blade with a clipped point, a groove along its
     * spine and the bevel of its edge. A faint wave of light runs up the blade (a very small displacement: the
     * shading moves, not the outline), and now and then a drop slides down it.
     */
    public static void sword(Sink out, double t) {
        int half = 13;
        double[] ys = new double[59];
        int r = 0;
        for (int k = 0; k < 7; ++k) {
            ys[r++] = POMMEL_Y - 0.045 + 0.045 * (1 - Math.cos(Math.PI / 2 * k / 6));
        }
        for (int k = 1; k < 15; ++k) {
            ys[r++] = GRIP_Y + (FLARE_Y - GRIP_Y) * k / 14;
        }
        for (int k = 1; k < 9; ++k) {
            ys[r++] = FLARE_Y + (BLADE_Y - FLARE_Y) * k / 8;
        }
        for (int k = 1; k < 31; ++k) {
            ys[r++] = BLADE_Y + (TIP_Y - BLADE_Y) * k / 30;
        }
        MetalGrid g = MetalGrid.get(r, 2 * half);
        for (int i = 0; i < r; ++i) {
            double y = ys[i];
            double b = smoothstep(FLARE_Y, BLADE_Y, y), sv = Math.max(0, (y - BLADE_Y) / (TIP_Y - BLADE_Y));
            bladeLines(sv, LINES);
            double edge = LINES[0], spine = LINES[1], th = LINES[2];
            double rad;
            if (y < GRIP_Y) {
                double q = (y - (POMMEL_Y - 0.045)) / (GRIP_Y - (POMMEL_Y - 0.045));
                rad = q < 0.5 ? 0.044 * Math.sin(Math.PI * Math.min(1, q * 0.62 / 0.5)) :
                        0.044 + (0.031 - 0.044) * smoothstep(0.5, 1, q);
                rad = Math.max(rad, 0);
            } else {
                double gr = (y - GRIP_Y) / (FLARE_Y - GRIP_Y);
                rad = 0.031 + 0.003 * Math.sin(Math.PI * Math.min(1, gr));
            }
            double wave = 0.0012 * Math.sin((sv * 9 - t * 1.3) * 2 * Math.PI / 3) * (1 - sv) * b;
            for (int k = 0; k < 2 * half; ++k) {
                double u;
                int side;
                if (k < half) {
                    u = k / (double) (half - 1);
                    side = 1;
                } else {
                    u = 1 - (k - half) / (double) (half - 1);
                    side = -1;
                }
                double bx = spine + (edge - spine) * u, bz = side * (bladeHalf(u, th) + wave * (1 - u));
                double a = Math.PI * (1 - u) * side;
                double ridge = y >= GRIP_Y && y <= FLARE_Y ? 0.0035 * Math.pow(Math.max(0,
                        Math.cos(a - (y - GRIP_Y) / (FLARE_Y - GRIP_Y) * 2 * Math.PI * 3.5)), 6) : 0;
                double rr = rad + ridge, gx = -0.004 + rr * Math.cos(a), gz = rr * 0.86 * Math.sin(a);
                g.set(i * 2 * half + k, gx + (bx - gx) * b, y, gz + (bz - gz) * b);
            }
        }
        itemPart(out, g);
        // a drop sliding down the blade now and then
        double ph = (t / 4.0) % 1.0;
        if (ph < 0.45) {
            double q = ph / 0.45, sv = 0.85 - 0.8 * q * q;
            bladeLines(sv, LINES);
            double y = BLADE_Y + (TIP_Y - BLADE_Y) * sv, rd = 0.011 * (1 - smoothstep(0.8, 1, q));
            if (rd > 0.002) {
                double x = LINES[1] + (LINES[0] - LINES[1]) * 0.45;
                itemPart(out, MetalGrid.ellipsoid(x, y, bladeHalf(0.45, LINES[2]) + rd * 0.45, rd * 0.9, rd * 1.5,
                        rd * 0.6, 5, 8, null));
            }
        }
    }

    private static void itemPart(Sink out, MetalGrid g) {
        diagonal(g, 0.56, 0.95);
        out.accept(g);
    }

    /** The pickaxe of Liquid Pick: a handle with rings, a curved head with two points, a collar. */
    public static void pickaxe(Sink out, double t) {
        double hb = -0.15;
        spine(0, v(0, hb - 0.02, 0), 0, 0);
        spine(1, v(0, hb, 0), 0.034, 0.034);
        spine(2, v(0, hb + 0.03, 0), 0.036, 0.036);
        for (int k = 1; k <= 12; ++k) {
            double r = 0.03 + 0.003 * (k % 2);
            spine(2 + k, v(0, hb + 0.03 + 1.12 * k / 12, 0), r, r);
        }
        pickPart(out, loft(15, 10, v(0, 0, 1)));
        double top = hb + 1.12;
        int n = 21;
        for (int k = 0; k < n; ++k) {
            double s = -1 + 2.0 * k / (n - 1), x = 0.56 * s, y = 0.08 * (1 - s * s) - 0.12 * s * s;
            double w = Math.abs(s) > 0.999 ? 0 : 0.07 * (1 - Math.pow(Math.abs(s), 1.6)) + 0.004;
            spine(k, v(x, top + y, 0), w * 0.75, w);
        }
        pickPart(out, loft(n, 10, v(0, 0, 1)));
        pickPart(out, MetalGrid.torus(0, top - 0.02, 0, 0.05, 0.016, 0, 1, 0, 14, 6));
    }

    private static void pickPart(Sink out, MetalGrid g) {
        diagonal(g, 0.45, 0.85);
        out.accept(g);
    }

    /** A capsule of liquid metal: satin grey, a dark seam in its middle; standing along the diagonal. */
    public static void capsule(Sink out, double t) {
        double[] a = v(0, -0.2, 0), b = v(0, 0.2, 0);
        int n = MetalGrid.capsuleSpine(a, b, 0.13, 0.13, 8, 5, PX, PY, PZ, RX);
        System.arraycopy(RX, 0, RY, 0, n);
        MetalGrid g = loft(n, 18, null);
        diagonal(g, 0, 1.35);
        out.accept(g);
        MetalGrid seam = MetalGrid.torus(0, 0, 0, 0.131, 0.012, 0, 1, 0, 24, 6);
        diagonal(seam, 0, 1.35);
        out.accept(seam.tint(0.15f, 0.15f, 0.17f));
    }

    /** The frame of a matrix's columns, for ellipsoids turned like a rig's part. */
    static double[] frameOf(double[] rowMajor) {
        return axes(rowMajor);
    }

}
