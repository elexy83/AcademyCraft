package cn.academy.enemy.sogiita.client;

import cn.academy.enemy.sogiita.client.SogiitaCloth.Part;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Sogiita Gunha's hair in volume (client only): the chosen look A, twenty-five big locks swept back, each a chain of two or
 * three boxes, a fringe over the headband, a lock before each ear; what blows on him moves them. The locks of the approved clips
 * (tools/sogiita/hair.py, blocks with the high collar), sogiita_hair.png giving their pixels.
 * <p>
 * Space: pixels, from the neck: x to his left, y up (the head: 0 to 8), z in front (the head: -4 to 4).
 */
final class SogiitaHair {

    private SogiitaHair() {}

    private static final double[] HAIR = { 88, 80, 84 };
    /** The lightest pixel of sogiita_hair.png is white: how much lighter than the hair it is. */
    private static final double GRAIN = 1.05;

    /** Where a lock starts, where it goes, how long, its half width and half thickness, how it bends, which way it faces. */
    private static final class Lock {
        final double[] base, d, bend, out;
        final double l, w, h, soft, tone;
        final boolean nape;

        Lock(double[] base, double[] d, double l, double w, double h, double[] bend, double[] out, double soft, boolean nape, double tone) {
            this.base = base;
            this.d = unit(d);
            this.l = l;
            this.w = w;
            this.h = h;
            this.bend = bend;
            this.out = unit(out);
            this.soft = soft;
            this.nape = nape;
            this.tone = tone;
        }
    }

    private static final double[] TONES = { 1.0286, 1.0105, 0.9951, 0.9952, 0.9478, 1.0120, 0.9537, 1.0119, 0.9785, 1.0317, 1.0492, 1.0173, 1.0100, 0.9998,
            0.9462, 1.0087, 1.0404, 1.0477, 1.0193, 0.9659, 1.0430, 1.0486, 1.0234, 0.9607, 0.9483 };
    private static final Lock[] LOCKS = locks();
    /** The boxes of a lock: from, to, how wide, how thick; the flat ones (the fringe, the temples) have two. */
    private static final double[][] ROUND = { { 0, .45, 1.0, 1.0 }, { .42, .78, .74, .78 }, { .74, 1.0, .40, .50 } },
            FLAT = { { 0, .72, 1.0, 1.0 }, { .72, 1.0, .55, 1.0 } };

    private static double[] v(double x, double y, double z) {
        return new double[] { x, y, z };
    }

    private static double[] unit(double[] a) {
        double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]) + 1e-9;
        return v(a[0] / l, a[1] / l, a[2] / l);
    }

    private static double[] cross(double[] a, double[] b) {
        return v(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
    }

    private static void add(List<Lock> l, double[] base, double[] d, double len, double w, double h, double[] bend, double[] out, double soft, boolean nape) {
        l.add(new Lock(base, d, len, w, h, bend, out, soft, nape, TONES[l.size()]));
    }

    private static Lock[] locks() {
        List<Lock> l = new ArrayList<>();
        double[][] rows = { { 2.0, 7.7, .46, 4.6, 5.4 }, { -.8, 7.6, .28, 5.2, 6.2 }, { -3.1, 6.9, -.04, 4.0, 4.8 } };
        for (double[] r : rows) {   // the crown, swept back
            for (int i = -1; i <= 1; ++i) {
                double x = 2.65 * i;
                add(l, v(x, r[1], r[0]), v(x * .12, r[2] + .14, -.95), i == 0 ? r[4] : r[3], 1.45, 1.0, v(x * .03, -.13, -.10), v(x * .05, 1, .05), 1, false);
            }
        }
        for (int i = -1; i <= 1; ++i) {   // the nape: over the collar, then down outside
            double x = 2.65 * i;
            add(l, v(x, 4.75, -3.6), v(x * .09, .02, -1), (i == 0 ? 4.6 : 3.8) + .5, 1.40, .80, v(x * .02, -.36, .02), v(0, 1, -.2), 1, true);
        }
        for (int s = -1; s <= 1; s += 2) {
            add(l, v(s * 3.9, 7.1, 1.2), v(s * .42, .08, -.90), 4.8, 1.15, .75, v(s * .04, -.14, -.04), v(s * .4, 1, 0), 1, false);
            add(l, v(s * 3.9, 4.75, -.2), v(s * .46, .02, -.88), 4.1, 1.15, .70, v(s * .04, -.26, 0), v(s * .3, 1, 0), 1, true);
            add(l, v(s * 3.6, 4.55, -2.8), v(s * .52, .02, -.84), 3.6, 1.10, .70, v(s * .02, -.36, 0), v(s * .3, 1, 0), 1, true);
            add(l, v(s * 4.05, 5.0, 2.7), v(s * .04, -1, 0), 3.2, .90, .45, v(0, 0, .04), v(s, 0, 0), .3, false);
        }
        double[][] fringe = { { -3.3, 3.3, -.02 }, { -1.6, 2.5, .05 }, { .1, 3.4, .10 }, { 1.75, 2.5, -.03 }, { 3.35, 3.3, .02 } };
        for (double[] f : fringe) {
            add(l, v(f[0], 7.9, 4.55), v(f[2], -1, .10), f[1], .82, .45, v(0, 0, -.06), v(0, .1, 1), .3, false);
        }
        return l.toArray(new Lock[0]);
    }

    /**
     * Draws it. air: where the air pushes it, in the space of his head (1: as hard as what his power lifts); nape: how far his head
     * is thrown back from his torso (radians): the collar holds the locks up; t: seconds (the locks don't all flutter together).
     */
    static void draw(SogiitaDress.Pen pen, Part head, double[] air, double nape, double t) {
        double[] d = new double[3], bend = new double[3], out = new double[3];
        double cn = Math.cos(nape), sn = Math.sin(nape);
        for (int n = 0; n < LOCKS.length; ++n) {
            Lock q = LOCKS[n];
            double flutter = MathHelper.sin((float) (t * (13 + 1.7 * (n % 5)) + 2.4 * n)), k = q.soft * (1 + .35 * flutter);
            double ax = air[0] * k, ay = air[1] * k, az = Math.min(air[2] * k, .22);   // never forward through his head
            double p = Math.min(1, Math.sqrt(ax * ax + ay * ay + az * az)), l = q.l * (1 + .10 * p);
            d[0] = q.d[0] * (1 - .45 * p) + 1.05 * ax;
            d[1] = q.d[1] * (1 - .45 * p) + 1.05 * ay;
            d[2] = q.d[2] * (1 - .45 * p) + 1.05 * az;
            norm(d);
            d[1] += .06 * flutter * (.3 + p) * q.soft;
            norm(d);
            for (int i = 0; i < 3; ++i) {
                bend[i] = q.bend[i] * (1 - .8 * p);
                out[i] = q.out[i];
            }
            if (q.nape && nape > 0) {
                tilt(d, cn, sn);
                tilt(bend, cn, sn);
                tilt(out, cn, sn);
            }
            int box = 0;
            for (double[] c : q.h < .5 ? FLAT : ROUND) {
                box(pen, head, q, d, bend, out, l, c, n * 3 + box++);
            }
        }
    }

    private static void norm(double[] a) {
        double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]) + 1e-9;
        a[0] /= l;
        a[1] /= l;
        a[2] /= l;
    }

    private static void tilt(double[] a, double c, double s) {
        double y = c * a[1] - s * a[2];
        a[2] = s * a[1] + c * a[2];
        a[1] = y;
    }

    private static void box(SogiitaDress.Pen pen, Part head, Lock q, double[] d, double[] bend, double[] out, double l, double[] cut, int seed) {
        double t0 = cut[0], t1 = cut[1], tm = (t0 + t1) / 2;
        double[] dir = unit(v(d[0] + 2 * bend[0] * tm, d[1] + 2 * bend[1] * tm, d[2] + 2 * bend[2] * tm));
        double[] a = unit(cross(dir, out)), n = cross(a, dir);
        double[] p0 = new double[3], p1 = new double[3], c = new double[3], z = new double[3];
        for (int i = 0; i < 3; ++i) {
            p0[i] = q.base[i] + d[i] * l * t0 + bend[i] * l * t0 * t0;
            p1[i] = q.base[i] + d[i] * l * t1 + bend[i] * l * t1 * t1;
            c[i] = (p0[i] + p1[i]) / 2;
            z[i] = p1[i] - p0[i];
        }
        double len = Math.sqrt(z[0] * z[0] + z[1] * z[1] + z[2] * z[2]);
        double[][] axes = { a, n, unit(z) };
        double[] size = { 2 * q.w * cut[2], 2 * q.h * cut[3], len };
        double k = q.tone * (.90 + .16 * t1) * GRAIN;
        pen.color(HAIR[0] * k, HAIR[1] * k, HAIR[2] * k);
        double[] m = head.m;
        for (int f = 0; f < 3; ++f) {
            int g = (f + 1) % 3, h = (f + 2) % 3;
            int nu = Math.max(1, (int) Math.round(size[g])), nv = Math.max(1, (int) Math.round(size[h]));
            for (int s = -1; s <= 1; s += 2) {
                int r = (seed * 31 + f * 7 + s * 3) * 0x9E3779B1;
                float u0 = (r >>> 20 & 31) / 32f, v0 = (r >>> 8 & 31) / 32f, u1 = u0 + nu / 32f, v1 = v0 + nv / 32f;
                double nx = s * axes[f][0], ny = s * axes[f][1], nz = s * axes[f][2];
                pen.normal(m[0] * nx + m[1] * ny + m[2] * nz, m[3] * nx + m[4] * ny + m[5] * nz, m[6] * nx + m[7] * ny + m[8] * nz);
                for (int i = 0; i < 4; ++i) {
                    int e = s < 0 ? i : 3 - i;   // seen from outside
                    double x = e == 1 || e == 2 ? .5 : -.5, y = e >= 2 ? .5 : -.5;
                    double qx = c[0] + axes[f][0] * s * size[f] / 2 + axes[g][0] * x * size[g] + axes[h][0] * y * size[h];
                    double qy = c[1] + axes[f][1] * s * size[f] / 2 + axes[g][1] * x * size[g] + axes[h][1] * y * size[h];
                    double qz = c[2] + axes[f][2] * s * size[f] / 2 + axes[g][2] * x * size[g] + axes[h][2] * y * size[h];
                    pen.put(head.x(qx, qy, qz), head.y(qx, qy, qz), head.z(qx, qy, qz), x > 0 ? u1 : u0, y > 0 ? v1 : v0);
                }
            }
        }
    }

}
