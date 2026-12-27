package cn.academy.enemy.sogiita.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;

/**
 * Sogiita Gunha's jacket, its two empty sleeves and the two tails of his headband as real cloth (client only): points held
 * together by their distances, moved by their weight and by the air, kept out of his body. The same as the approved clips'
 * (tools/sogiita/cloth.py; SOGIITA_GUNHA.md, R.6), number for number.
 * <p>
 * His space: pixels (16 to a block), x to his left, y up from his feet, z in front of him.
 */
final class SogiitaCloth {

    /** The panel: its columns across his shoulders, its rows down his back; its first rows lie over the shoulders. */
    static final int NU = 18, NV = 17, TOP = 4, COLS = NU + 1, ROWS = NV + 1, SLEEVE_N = 10, TAIL_N = 16;
    static final double HALF = 8.8, LENGTH = 12.6, FLARE = 0.10, SLEEVE_LEN = 15, TAIL_LEN = 17, GRAVITY = 160;
    /** Steps a second (the clips'). */
    static final double RATE = 90;
    private static final int ITERS = 9;
    private static final double DRAG = 5;

    // ---------------------------------------------------------------- the parts of his body, in his space

    static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5, PARTS = 6;
    /** Their boxes in the player model (from their pivots): the corner, the size. */
    private static final int[][] BOX = { { -4, -8, -4, 8, 8, 8 }, { -4, 0, -2, 8, 12, 4 }, { -3, -2, -2, 4, 12, 4 }, { -1, -2, -2, 4, 12, 4 },
            { -2, 0, -2, 4, 12, 4 }, { -2, 0, -2, 4, 12, 4 } };

    /** The angles and the pivots of the six parts (pitch, yaw, roll, x, y, z each, as the model has them). */
    static final int POSE = PARTS * 6;

    static void read(ModelPart p, float[] pose, int part) {
        int i = part * 6;
        pose[i] = p.pitch;
        pose[i + 1] = p.yaw;
        pose[i + 2] = p.roll;
        pose[i + 3] = p.pivotX;
        pose[i + 4] = p.pivotY;
        pose[i + 5] = p.pivotZ;
    }

    /** Where a part is and how it is turned: a point q of the part, from its pivot, is at c + m q. */
    static final class Part {
        final double[] m = new double[9], c = new double[3];

        void set(float[] pose, int part) {
            int i = part * 6;
            double p = pose[i], y = pose[i + 1], r = pose[i + 2];
            double cx = Math.cos(p), sx = Math.sin(p), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(r), sz = Math.sin(r);
            m[0] = cz * cy;
            m[1] = -(cz * sy * sx - sz * cx);
            m[2] = -(cz * sy * cx + sz * sx);
            m[3] = -(sz * cy);
            m[4] = sz * sy * sx + cz * cx;
            m[5] = sz * sy * cx - cz * sx;
            m[6] = sy;
            m[7] = cy * sx;
            m[8] = cy * cx;
            c[0] = pose[i + 3];
            c[1] = 24 - pose[i + 4];
            c[2] = -pose[i + 5];
        }

        double x(double x, double y, double z) {
            return c[0] + m[0] * x + m[1] * y + m[2] * z;
        }

        double y(double x, double y, double z) {
            return c[1] + m[3] * x + m[4] * y + m[5] * z;
        }

        double z(double x, double y, double z) {
            return c[2] + m[6] * x + m[7] * y + m[8] * z;
        }
    }

    /** The ways out of a box: the axis, the sign. */
    private static final int[][] BACK = { { 2, -1 } }, RIGHT = { { 2, -1 }, { 1, 1 }, { 0, -1 } }, LEFT = { { 2, -1 }, { 1, 1 }, { 0, 1 } },
            LAID = { { 1, 1 }, { 2, -1 }, { 2, 1 } }, ROUND = { { 2, -1 }, { 0, 1 }, { 0, -1 } };
    static final int[][] COLLAR = { { 1, 1 }, { 2, 1 }, { 2, -1 } };

    /** A part of his body as a turned box: what is inside is pushed out by the nearest of its ways out. */
    static final class Box {
        private final double[] m = new double[9], c = new double[3], h = new double[3], q = new double[3];
        private int[][] faces;

        void set(Part p, int part, double grow, int[][] faces) {
            int[] b = BOX[part];
            double hx = b[3] / 2.0, hy = b[4] / 2.0, hz = b[5] / 2.0;
            double x = b[0] + hx, y = -(b[1] + b[4]) + hy, z = -(b[2] + b[5]) + hz;
            c[0] = p.x(x, y, z);
            c[1] = p.y(x, y, z);
            c[2] = p.z(x, y, z);
            System.arraycopy(p.m, 0, m, 0, 9);
            h[0] = hx + grow;
            h[1] = hy + grow;
            h[2] = hz + grow;
            this.faces = faces;
        }

        /** Pushes the point at index i of p out of it. */
        void push(double[] p, int i) {
            double dx = p[i] - c[0], dy = p[i + 1] - c[1], dz = p[i + 2] - c[2];
            q[0] = m[0] * dx + m[3] * dy + m[6] * dz;
            if (Math.abs(q[0]) >= h[0]) {
                return;
            }
            q[1] = m[1] * dx + m[4] * dy + m[7] * dz;
            if (Math.abs(q[1]) >= h[1]) {
                return;
            }
            q[2] = m[2] * dx + m[5] * dy + m[8] * dz;
            if (Math.abs(q[2]) >= h[2]) {
                return;
            }
            int[] best = null;
            double least = Double.MAX_VALUE;
            for (int[] f : faces) {
                double d = h[f[0]] - f[1] * q[f[0]];
                if (d < least) {
                    least = d;
                    best = f;
                }
            }
            q[best[0]] = best[1] * h[best[0]];
            p[i] = c[0] + m[0] * q[0] + m[1] * q[1] + m[2] * q[2];
            p[i + 1] = c[1] + m[3] * q[0] + m[4] * q[1] + m[5] * q[2];
            p[i + 2] = c[2] + m[6] * q[0] + m[7] * q[1] + m[8] * q[2];
        }
    }

    /** How much an arm is lifted over his head (0 to 1): the jacket slides off its shoulder, behind it. */
    static double raised(float[] pose, int arm) {
        return MathHelper.clamp((Math.abs(pose[arm * 6]) - 1.9) / 0.8, 0, 1);
    }

    // ---------------------------------------------------------------- the air

    /** Its gusts: the ones of the clips (cloth.Air, seed 4). */
    private static final double[] K = { -0.1825, -0.0489, 0.4658, 0.1846, -0.4596, -0.0015, -0.1746, 0.0416, -0.4503, 0.0677, 0.0659, 0.4412,
            0.0887, 0.1430, -0.4181 }, W = { 3.8486, 6.8447, 6.6451, 2.8885, 5.0443 }, F = { 4.4266, 5.9208, 4.1803, 0.8377, 3.1266 },
            D = { -1.8296, -0.0031, -0.8921, 0.7759, -2.1181, -0.3437, 0.2102, -1.4843, 0.9852, 0.1787, 1.0069, 0.9592, -0.9799, -0.7978, -0.2033 };

    /** The flow that blows on him (pixels a second), what his power lifts, his turning on himself (radians a second), the gusts. */
    double windX, windY, windZ, lift, spin, gust = 9;
    /** How much of the lift the jacket gets, and how much more at its sides, that open like wings. */
    private static final double PANEL = 0.95, WINGS = 0.55;
    private final double[] air = new double[3];

    private void airAt(double x, double y, double z, double t, boolean jacket) {
        double vx = windX, vy = windY, vz = windZ;
        double up = jacket ? lift * PANEL : lift;
        if (up > 0) {
            double k = jacket ? 1 - WINGS + WINGS * Math.min(1.4, Math.abs(x) / 9) : 1;
            vx += up * k * 0.40 * Math.signum(x) * Math.min(1, Math.abs(x) / 6);
            vy += up * k;
            vz -= up * k * 0.12;
        }
        for (int i = 0; i < 5; ++i) {
            double s = gust * 0.6 * MathHelper.sin((float) (x * K[3 * i] + y * K[3 * i + 1] + z * K[3 * i + 2] + W[i] * t + F[i]));
            vx += s * D[3 * i];
            vy += s * D[3 * i + 1];
            vz += s * D[3 * i + 2];
        }
        air[0] = vx - spin * z;
        air[1] = vy;
        air[2] = vz + spin * x;
    }

    // ---------------------------------------------------------------- the cloth

    private static final int POINTS = COLS * ROWS;
    /** The first rows of the panel, over his shoulders, from his neck. */
    private static final double[] SHOULDER_Z = { 1.3, 0.1, -1.2, -2.5 }, SHOULDER_Y = { 0.25, 0.75, 0.55, -0.35 };
    /** The distances kept: the two points, how hard, how long. In groups where no point is twice, as cloth.pairs. */
    private static final int[] A, B;
    private static final double[] SOFT, REST;

    static {
        int[] a = new int[8 * POINTS], b = new int[8 * POINTS];
        double[] s = new double[8 * POINTS];
        int n = 0;
        for (int k = 0; k < 2; ++k) {
            for (int i = k; i + 1 < COLS; i += 2) {
                for (int j = 0; j < ROWS; ++j) {
                    n = pair(a, b, s, n, i, j, i + 1, j, 1.0);
                }
            }
            for (int i = 0; i < COLS; ++i) {
                for (int j = k; j + 1 < ROWS; j += 2) {
                    n = pair(a, b, s, n, i, j, i, j + 1, 1.0);
                }
            }
        }
        for (int k = 0; k < 2; ++k) {
            for (int i = k; i + 1 < COLS; i += 2) {
                for (int j = 0; j + 1 < ROWS; ++j) {
                    n = pair(a, b, s, n, i, j, i + 1, j + 1, 0.55);
                }
            }
            for (int i = k; i + 1 < COLS; i += 2) {
                for (int j = 0; j + 1 < ROWS; ++j) {
                    n = pair(a, b, s, n, i, j + 1, i + 1, j, 0.55);
                }
            }
        }
        for (int k = 0; k < 4; ++k) {
            for (int i = k; i + 2 < COLS; i += 4) {
                for (int j = 0; j < ROWS; ++j) {
                    n = pair(a, b, s, n, i, j, i + 2, j, 0.10);
                }
            }
            for (int i = 0; i < COLS; ++i) {
                for (int j = k; j + 2 < ROWS; j += 4) {
                    n = pair(a, b, s, n, i, j, i, j + 2, 0.10);
                }
            }
        }
        // his arms down, the jacket as sewn: its true lengths
        double[] rest = new double[3 * POINTS];
        laid(rest, 0, 0);
        A = java.util.Arrays.copyOf(a, n);
        B = java.util.Arrays.copyOf(b, n);
        SOFT = java.util.Arrays.copyOf(s, n);
        REST = new double[n];
        for (int i = 0; i < n; ++i) {
            int p = 3 * A[i], q = 3 * B[i];
            REST[i] = Math.sqrt(sq(rest[p] - rest[q]) + sq(rest[p + 1] - rest[q + 1]) + sq(rest[p + 2] - rest[q + 2]));
        }
    }

    private static int pair(int[] a, int[] b, double[] s, int n, int i0, int j0, int i1, int j1, double soft) {
        if (j0 < TOP && j1 < TOP) {
            return n;   // both are held: nothing moves
        }
        a[n] = i0 * ROWS + j0;
        b[n] = i1 * ROWS + j1;
        s[n] = soft;
        return n + 1;
    }

    private static double sq(double x) {
        return x * x;
    }

    /** The first rows, laid over his shoulders, in the space of his torso from its neck: u across (-1 to 1). */
    private static void shoulder(double u, int j, double raised, double[] out, int o) {
        double x = u * HALF, up = 0.75 - 0.9 * Math.abs(u * u * u);
        double z = SHOULDER_Z[j], y = SHOULDER_Y[j] + up;
        double k = raised * MathHelper.clamp((Math.abs(x) - 3.2) / 1.5, 0, 1);
        out[o] = x * (1 - 0.06 * k);
        out[o + 1] = y + k * (-1.4 - y);
        out[o + 2] = z + k * (-3.0 - 0.5 * j - z);
    }

    /** The jacket as sewn: its first rows over his shoulders, the others hanging, in the space of his torso. */
    private static void laid(double[] out, double raisedR, double raisedL) {
        for (int i = 0; i < COLS; ++i) {
            double u = -1 + 2.0 * i / NU;
            int c = 3 * i * ROWS;
            for (int j = 0; j < TOP; ++j) {
                shoulder(u, j, u > 0 ? raisedL : raisedR, out, c + 3 * j);
            }
            int last = c + 3 * (TOP - 1);
            for (int j = TOP; j < ROWS; ++j) {
                double v = (j - TOP + 1.0) / (ROWS - TOP);
                out[c + 3 * j] = out[last] + u * HALF * FLARE * v;
                out[c + 3 * j + 1] = out[last + 1] - LENGTH * v;
                out[c + 3 * j + 2] = out[last + 2] - 0.6 - 1.2 * v;
            }
        }
    }

    /** The points: the panel (column after column), the sleeves (his right, his left), the tails. */
    double[] panel = new double[3 * POINTS];
    final double[][] sleeves = new double[2][3 * SLEEVE_N], tails = new double[2][3 * TAIL_N];
    private double[] panel0 = new double[3 * POINTS], next = new double[3 * POINTS];
    private final double[][] sleeves0 = new double[2][3 * SLEEVE_N], tails0 = new double[2][3 * TAIL_N];
    private final double[] held = new double[3 * POINTS], sew = new double[6], knot = new double[6];
    final Part[] parts = new Part[PARTS];
    private final Box[] boxes = new Box[5];
    private final Box head = new Box(), arm = new Box();
    private double lastDt = 1 / RATE;

    SogiitaCloth() {
        for (int i = 0; i < PARTS; ++i) {
            parts[i] = new Part();
        }
        for (int i = 0; i < boxes.length; ++i) {
            boxes[i] = new Box();
        }
    }

    /** Follows a pose of the model: his parts, what the cloth hangs from, what it must stay out of. */
    void pose(float[] pose) {
        for (int i = 0; i < PARTS; ++i) {
            parts[i].set(pose, i);
        }
        boxes[0].set(parts[BODY], BODY, 0.45, BACK);
        boxes[1].set(parts[RARM], RARM, 0.45, RIGHT);
        boxes[2].set(parts[LARM], LARM, 0.45, LEFT);
        boxes[3].set(parts[RLEG], RLEG, 0.45, BACK);
        boxes[4].set(parts[LLEG], LLEG, 0.45, BACK);
        head.set(parts[HEAD], HEAD, 0.5, ROUND);
        double kr = raised(pose, RARM), kl = raised(pose, LARM);
        Part body = parts[BODY];
        for (int i = 0; i < COLS; ++i) {
            double u = -1 + 2.0 * i / NU;
            for (int j = 0; j < TOP; ++j) {
                int o = 3 * (i * ROWS + j);
                shoulder(u, j, u > 0 ? kl : kr, held, o);
                toSpace(body, held, o);
            }
        }
        // an arm that is turned outwards lifts the jacket on its shoulder
        for (int a = RARM; a <= LARM; ++a) {
            arm.set(parts[a], a, 0.5, LAID);
            for (int i = 0; i < COLS; ++i) {
                for (int j = 0; j < TOP; ++j) {
                    arm.push(held, 3 * (i * ROWS + j));
                }
            }
        }
        for (int s = 0; s < 2; ++s) {
            int side = s == 0 ? -1 : 1;
            double k = s == 0 ? kr : kl;
            sew[3 * s] = side * (7.8 - 1.5 * k);
            sew[3 * s + 1] = 0.15 - 1.2 * k;
            sew[3 * s + 2] = -2.1 - 1.6 * k;
            toSpace(body, sew, 3 * s);
            knot[3 * s] = side * 0.45;
            knot[3 * s + 1] = 6.0;
            knot[3 * s + 2] = -4.75;
            toSpace(parts[HEAD], knot, 3 * s);
        }
    }

    private static void toSpace(Part p, double[] v, int o) {
        double x = v[o], y = v[o + 1], z = v[o + 2];
        v[o] = p.x(x, y, z);
        v[o + 1] = p.y(x, y, z);
        v[o + 2] = p.z(x, y, z);
    }

    /** The cloth at rest on a pose, before it has moved. */
    void lay(float[] pose) {
        pose(pose);
        laid(panel, raised(pose, RARM), raised(pose, LARM));
        for (int i = 0; i < POINTS; ++i) {
            toSpace(parts[BODY], panel, 3 * i);
        }
        for (int s = 0; s < 2; ++s) {
            int side = s == 0 ? -1 : 1;
            rope(sleeves[s], sew, 3 * s, parts[BODY], side * 0.30, -1.0, -0.25, SLEEVE_LEN);
            rope(tails[s], knot, 3 * s, parts[HEAD], side * 0.25, 0.1, -1.0, TAIL_LEN);
            System.arraycopy(sleeves[s], 0, sleeves0[s], 0, sleeves[s].length);
            System.arraycopy(tails[s], 0, tails0[s], 0, tails[s].length);
        }
        System.arraycopy(panel, 0, panel0, 0, panel.length);
        lastDt = 1 / RATE;
    }

    private static void rope(double[] out, double[] from, int f, Part p, double x, double y, double z, double length) {
        double dx = p.x(x, y, z) - p.c[0], dy = p.y(x, y, z) - p.c[1], dz = p.z(x, y, z) - p.c[2];
        double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int n = out.length / 3;
        for (int i = 0; i < n; ++i) {
            double k = length * i / (n - 1) / l;
            out[3 * i] = from[f] + dx * k;
            out[3 * i + 1] = from[f + 1] + dy * k;
            out[3 * i + 2] = from[f + 2] + dz * k;
        }
    }

    /** One step of dt seconds; (px, py, pz): the push his own starts and stops give the cloth (pixels / s2). */
    void step(double t, double dt, double px, double py, double pz) {
        double damp = Math.pow(0.992, dt * RATE) * dt / lastDt, was = lastDt;
        lastDt = dt;
        double gy = py - GRAVITY;
        double[] p = panel, q = panel0, n = next;
        for (int i = 0; i < COLS; ++i) {
            for (int j = 0; j < TOP; ++j) {
                int o = 3 * (i * ROWS + j);
                n[o] = held[o];
                n[o + 1] = held[o + 1];
                n[o + 2] = held[o + 2];
            }
            for (int j = TOP; j < ROWS; ++j) {
                int o = 3 * (i * ROWS + j);
                move(p, q, n, o, t, dt, was, damp, DRAG, px, gy, pz, true);
            }
        }
        for (int it = 0; it < ITERS; ++it) {
            for (int c = 0; c < A.length; ++c) {
                int a = 3 * A[c], b = 3 * B[c];
                double dx = n[b] - n[a], dy = n[b + 1] - n[a + 1], dz = n[b + 2] - n[a + 2];
                double l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9;
                boolean fa = A[c] % ROWS >= TOP, fb = B[c] % ROWS >= TOP;
                double e = (1 - REST[c] / l) * SOFT[c] * (fa && fb ? 0.5 : 1);
                dx *= e;
                dy *= e;
                dz *= e;
                if (fa) {
                    n[a] += dx;
                    n[a + 1] += dy;
                    n[a + 2] += dz;
                }
                if (fb) {
                    n[b] -= dx;
                    n[b + 1] -= dy;
                    n[b + 2] -= dz;
                }
            }
            for (Box box : boxes) {
                for (int i = 0; i < COLS; ++i) {
                    for (int j = TOP; j < ROWS; ++j) {
                        box.push(n, 3 * (i * ROWS + j));
                    }
                }
            }
        }
        next = panel0;
        panel0 = p;
        panel = n;
        for (int s = 0; s < 2; ++s) {
            ropeStep(sleeves[s], sleeves0[s], sew, 3 * s, t + 1.7 * s, dt, was, damp, DRAG * 0.95, px, gy, pz, SLEEVE_LEN / (SLEEVE_N - 1), 0.25, boxes, 0.75);
            ropeStep(tails[s], tails0[s], knot, 3 * s, t + 2.3 * s + 5, dt, was, damp, DRAG * 1.7, px, gy, pz, TAIL_LEN / (TAIL_N - 1), 0.06, HEADS, 0.35);
        }
    }

    private final Box[] HEADS = { head };
    private final double[] rope = new double[3 * TAIL_N], pull = new double[3 * TAIL_N];

    private void move(double[] p, double[] q, double[] out, int o, double t, double dt, double was, double damp, double drag, double gx, double gy, double gz,
                      boolean jacket) {
        double x = p[o], y = p[o + 1], z = p[o + 2], dx = x - q[o], dy = y - q[o + 1], dz = z - q[o + 2];
        airAt(x, y, z, t, jacket);
        double k = dt * dt;
        out[o] = x + dx * damp + (gx + drag * (air[0] - dx / was)) * k;
        out[o + 1] = y + dy * damp + (gy + drag * (air[1] - dy / was)) * k;
        out[o + 2] = z + dz * damp + (gz + drag * (air[2] - dz / was)) * k;
    }

    private void ropeStep(double[] x, double[] x0, double[] from, int f, double t, double dt, double was, double damp, double drag, double gx, double gy,
                          double gz, double length, double hard, Box[] out, double gap) {
        int n = x.length / 3;
        double[] r = rope;
        for (int i = 1; i < n; ++i) {
            move(x, x0, r, 3 * i, t, dt, was, damp, drag, gx, gy, gz, false);
        }
        r[0] = from[f];
        r[1] = from[f + 1];
        r[2] = from[f + 2];
        for (int it = 0; it < ITERS; ++it) {
            for (int k = 0; k < 2; ++k) {
                for (int i = k; i + 1 < n; i += 2) {
                    int a = 3 * i, b = a + 3;
                    double dx = r[b] - r[a], dy = r[b + 1] - r[a + 1], dz = r[b + 2] - r[a + 2];
                    double e = 1 - length / (Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9), wa = i == 0 ? 0 : 0.5, wb = 1 - wa;
                    r[a] += dx * e * wa;
                    r[a + 1] += dy * e * wa;
                    r[a + 2] += dz * e * wa;
                    r[b] -= dx * e * wb;
                    r[b + 1] -= dy * e * wb;
                    r[b + 2] -= dz * e * wb;
                }
            }
            for (int i = 0; i + 2 < n; ++i) {   // not folded back on itself
                int a = 3 * i, b = a + 6;
                double dx = r[b] - r[a], dy = r[b + 1] - r[a + 1], dz = r[b + 2] - r[a + 2];
                double l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9, e = Math.max(0, 1.72 * length - l) * hard / l;
                pull[a] = dx * e;
                pull[a + 1] = dy * e;
                pull[a + 2] = dz * e;
            }
            for (int i = 0; i + 2 < n; ++i) {
                for (int c = 3 * i; c < 3 * i + 3; ++c) {
                    r[c + 6] += pull[c];
                    if (i > 0) {
                        r[c] -= pull[c];
                    }
                }
            }
        }
        for (Box b : out) {
            for (int i = 1; i < n; ++i) {
                b.push(r, 3 * i);
            }
        }
        // what hangs over his back stays behind the jacket
        double[] p = panel;
        for (int i = 1; i < n; ++i) {
            double best = 1.6, z = 0;
            for (int j = 0; j < p.length; j += 3) {
                double d = sq(p[j] - r[3 * i]) + sq(p[j + 1] - r[3 * i + 1]);
                if (d < best) {
                    best = d;
                    z = p[j + 2];
                }
            }
            if (best < 1.6) {
                r[3 * i + 2] = Math.min(r[3 * i + 2], z - gap);
            }
        }
        System.arraycopy(x, 0, x0, 0, x.length);
        System.arraycopy(r, 0, x, 0, x.length);
    }

}
