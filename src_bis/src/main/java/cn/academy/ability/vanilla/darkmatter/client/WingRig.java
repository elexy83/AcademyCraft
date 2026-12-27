package cn.academy.ability.vanilla.darkmatter.client;

/**
 * The rig of Dark Matter's wings (pure math, no client class): each wing is a chain of three bones in its own plane
 * (humerus, forearm, hand) with feathers hanging from them in layers: primaries on the hand, secondaries on the
 * forearm, tertials on the humerus, then the greater, median, lesser and marginal coverts over them. Folding bends the
 * chain into a Z (the humerus down, the forearm up, the hand down) and turns every feather down: closed, the wings hang
 * like an angel's; open, they spread into long pointed wings.
 * <p>
 * The same math as tools/darkmatter/wings.py, which previews it: keep them in sync.
 * <p>
 * Local space: blocks, x the player's LEFT, y up, z his front, origin at his feet. Torso space: from the neck pivot,
 * the same axes, leaning with the torso. A wing's plane: a outward, b toward its leading edge.
 */
public final class WingRig {

    private WingRig() {}

    /** Bone lengths (size 1): humerus, forearm, hand. */
    static final double[] SEG = { 0.36, 0.58, 0.5 };
    /** Joint angles (degrees, toward the leading edge, relative to the previous bone), open and folded. */
    static final double[] J_OPEN = { 28, -22, -18 }, J_FOLD = { -80, 170, -170 };
    /** The absolute angle of each bone when folded (a folded feather's angle makes it hang). */
    static final double[] SEG_FOLD = { -80, 90, -80 };
    /** A feather's angle on its bone when the wing becomes a blade (Wing Strike). */
    static final double[] BLADE_REL = { -20, -16, -10 };
    /** Offset of each layer toward the wing's back side (size 1), and its light. */
    static final double[] LAYER_OFF = { 0, 0.006, 0.013, 0.02, 0.027, 0.034 };
    static final float[] LAYER_LIGHT = { 0.95f, 0.97f, 0.99f, 1, 1, 1 };

    public static final double NECK_Y = 1.5;
    /** The roots of the pairs in torso space (the left wing's; the right one mirrors it), and their sizes. */
    static final double[][] ROOTS = { { 0.075, -0.14, -0.17 }, { 0.07, -0.22, -0.175 }, { 0.065, -0.3, -0.18 } };
    public static final double[] SIZES = { 1.22, 1.12, 0.9 };

    // The feathers of a wing (size 1), in parallel arrays, sorted by layer
    static final int N;
    static final int[] F_SEG, F_LAYER;
    static final double[] F_U, F_B, F_RO, F_L, F_W, F_CURVE;
    static final boolean[] F_GLOW, F_SHED;
    /** The outermost primary: its tip leaves the trail. */
    public static final int TIP_FEATHER = 10;

    /** Doubles per feather in a Wing: 3 spine points, 3 across vectors (unit), width, length. */
    static final int STRIDE = 20;

    /** The cover of the leading edge: points per bone, and its offset over the marginal coverts (size 1). */
    static final int COVER_SUB = 4;
    static final double COVER_OFF = 0.038;
    /** Cross sections of the cover; doubles per cross section: its top and bottom points, and s along the bones. */
    public static final int COVER_POINTS = 3 * COVER_SUB + 1, COVER_STRIDE = 7;

    static {
        java.util.List<double[]> f = new java.util.ArrayList<>();
        // {bone, u, offset, open angle, length, width, layer, curve, glow, shed}
        for (int i = 0; i < 11; ++i) { // primaries, from the wrist to the tip, fanning out
            double u = i / 10.0;
            double len = 0.66 + 0.58 * Math.sin(Math.PI / 2 * Math.min(1, u * 1.25)) - 0.1 * Math.max(0, u - 0.8) / 0.2;
            f.add(new double[] { 2, u, 0, -66 + 60 * Math.pow(u, 0.85), len, 0.17, 0, 0.16 + 0.1 * u, 1, 1 });
        }
        for (int i = 0; i < 12; ++i) { // secondaries, hanging from the forearm
            double u = i / 11.0;
            f.add(new double[] { 1, u, 0, -82 + 14 * u, 0.7 + 0.06 * u, 0.17, 0, 0.12, 1, 1 });
        }
        for (int i = 0; i < 5; ++i) { // tertials, near the body
            double u = i / 4.0;
            f.add(new double[] { 0, u, 0, -118 + 8 * u, 0.46 + 0.18 * u, 0.17, 1, 0.08, 1, 1 });
        }
        for (int i = 0; i < 8; ++i) { // greater coverts
            double u = (i + 0.5) / 8;
            f.add(new double[] { 1, u, 0.012, -72 + 12 * u, 0.42, 0.15, 2, 0.14, 1, 0 });
        }
        for (int i = 0; i < 7; ++i) {
            double u = (i + 0.5) / 7;
            f.add(new double[] { 2, u, 0.012, -54 + 40 * u, 0.44 - 0.12 * u, 0.15, 2, 0.16, 1, 0 });
        }
        int[][] median = { { 0, 4 }, { 1, 6 }, { 2, 4 } };
        for (int[] sn : median) { // median coverts
            int seg = sn[0];
            for (int i = 0; i < sn[1]; ++i) {
                double u = (i + 0.5) / sn[1];
                f.add(new double[] { seg, u, 0.024, new double[] { -100, -64, -40 }[seg] + new double[] { 8, 12, 26 }[seg] * u,
                        new double[] { 0.27, 0.25, 0.22 }[seg], 0.13, 3, 0.15, 0, 0 });
            }
        }
        int[][] lesser = { { 0, 5 }, { 1, 6 }, { 2, 5 } };
        for (int[] sn : lesser) { // lesser coverts
            int seg = sn[0];
            for (int i = 0; i < sn[1]; ++i) {
                double u = (i + 0.5) / sn[1];
                f.add(new double[] { seg, u, 0.034, new double[] { -88, -52, -30 }[seg] + 10 * u,
                        new double[] { 0.17, 0.16, 0.14 }[seg], 0.11, 4, 0.18, 0, 0 });
            }
        }
        int[][] marginal = { { 0, 3 }, { 1, 5 }, { 2, 4 } };
        for (int[] sn : marginal) { // marginal coverts, along the leading edge
            int seg = sn[0];
            for (int i = 0; i < sn[1]; ++i) {
                double u = (i + 0.5) / sn[1];
                f.add(new double[] { seg, u, 0.04, -14, new double[] { 0.11, 0.11, 0.1 }[seg], 0.08, 5, 0.06, 0, 0 });
            }
        }
        N = f.size();
        F_SEG = new int[N];
        F_LAYER = new int[N];
        F_U = new double[N];
        F_B = new double[N];
        F_RO = new double[N];
        F_L = new double[N];
        F_W = new double[N];
        F_CURVE = new double[N];
        F_GLOW = new boolean[N];
        F_SHED = new boolean[N];
        for (int i = 0; i < N; ++i) {
            double[] d = f.get(i);
            F_SEG[i] = (int) d[0];
            F_U[i] = d[1];
            F_B[i] = d[2];
            F_RO[i] = d[3];
            F_L[i] = d[4];
            F_W[i] = d[5];
            F_LAYER[i] = (int) d[6];
            F_CURVE[i] = d[7];
            F_GLOW[i] = d[8] != 0;
            F_SHED[i] = d[9] != 0;
        }
    }

    /**
     * The space the wings are drawn in: p' = m p + t for a point of the local space (the player's body yaw, and his
     * swimming or elytra pose), m a row-major 3x3 rotation.
     */
    public static final class Space {
        public final double[] m = new double[9];
        public final double[] t = new double[3];

        void point(double x, double y, double z, double[] out, int o) {
            out[o] = m[0] * x + m[1] * y + m[2] * z + t[0];
            out[o + 1] = m[3] * x + m[4] * y + m[5] * z + t[1];
            out[o + 2] = m[6] * x + m[7] * y + m[8] * z + t[2];
        }

        void dir(double x, double y, double z, double[] out, int o) {
            out[o] = m[0] * x + m[1] * y + m[2] * z;
            out[o + 1] = m[3] * x + m[4] * y + m[5] * z;
            out[o + 2] = m[6] * x + m[7] * y + m[8] * z;
        }

        /** The local space of a player turned by his body yaw (degrees), leaned by pitch (degrees, around his left axis,
         * the top forward +) after moving by (0, dy, dz). */
        public void set(double bodyYaw, double pitch, double dy, double dz) {
            double a = Math.toRadians(-bodyYaw), c = Math.cos(a), s = Math.sin(a);
            double b = Math.toRadians(pitch), cb = Math.cos(b), sb = Math.sin(b);
            // Ry(a) * Rx(b)
            m[0] = c;
            m[1] = s * sb;
            m[2] = s * cb;
            m[3] = 0;
            m[4] = cb;
            m[5] = -sb;
            m[6] = -s;
            m[7] = c * sb;
            m[8] = c * cb;
            t[0] = m[1] * dy + m[2] * dz;
            t[1] = m[4] * dy + m[5] * dz;
            t[2] = m[7] * dy + m[8] * dz;
        }
    }

    /** A wing computed in a Space: its frame, joints and feathers. */
    public static final class Wing {
        public final double[] f = new double[N * STRIDE];
        /** root, outward axis o, leading edge axis u, back side normal n */
        public final double[] root = new double[3], o = new double[3], u = new double[3], n = new double[3];
        /** shoulder, elbow, wrist, hand tip */
        public final double[] joints = new double[12];
        /** The cover of the leading edge: COVER_POINTS cross sections (top, bottom, s) */
        public final double[] cover = new double[COVER_POINTS * COVER_STRIDE];
        public double size;
        public int pair, side;
        private final double[] cx = new double[COVER_POINTS], cy = new double[COVER_POINTS], cs = new double[COVER_POINTS];
    }

    private static void rotX(double[] v, double a) {
        double c = Math.cos(a), s = Math.sin(a), y = v[1], z = v[2];
        v[1] = y * c - z * s;
        v[2] = y * s + z * c;
    }

    private static void rotY(double[] v, double a) {
        double c = Math.cos(a), s = Math.sin(a), x = v[0], z = v[2];
        v[0] = x * c + z * s;
        v[2] = -x * s + z * c;
    }

    private static void rotZ(double[] v, double a) {
        double c = Math.cos(a), s = Math.sin(a), x = v[0], y = v[1];
        v[0] = x * c - y * s;
        v[1] = x * s + y * c;
    }

    /**
     * Computes the wing of pair k, side s (1 left, -1 right) in the pose P: its frame (local space, torso leaning by
     * lean radians and lowered by drop, then the Space), joints and feathers. time animates the feathers' flutter.
     */
    public static void compute(int k, int s, WingState.Pose P, double lean, double drop, Space sp, double time, Wing w) {
        w.pair = k;
        w.side = s;
        double tw = Math.toRadians(P.twist);
        double[] o = { s, 0, 0 }, u = { 0, Math.cos(tw), Math.sin(tw) };
        double e = Math.toRadians(s * P.raise), sw = Math.toRadians(-s * P.sweep);
        rotZ(o, e);
        rotZ(u, e);
        rotY(o, sw);
        rotY(u, sw);
        rotX(o, lean);
        rotX(u, lean);
        double[] r = { s * ROOTS[k][0], ROOTS[k][1], ROOTS[k][2] };
        rotX(r, lean);
        sp.point(r[0], NECK_Y - drop + r[1], r[2], w.root, 0);
        sp.dir(o[0], o[1], o[2], w.o, 0);
        sp.dir(u[0], u[1], u[2], w.u, 0);
        // n = s (u x o)
        double[] wo = w.o, wu = w.u;
        w.n[0] = s * (wu[1] * wo[2] - wu[2] * wo[1]);
        w.n[1] = s * (wu[2] * wo[0] - wu[0] * wo[2]);
        w.n[2] = s * (wu[0] * wo[1] - wu[1] * wo[0]);
        double size = SIZES[k] * P.scale;
        w.size = size;

        // the joints in the wing's plane
        double f = P.fold, bl = P.blade;
        double t1 = J_OPEN[0] + (J_FOLD[0] - J_OPEN[0]) * f + P.w1;
        double t2 = (J_OPEN[1] + (J_FOLD[1] - J_OPEN[1]) * f) * (1 - bl) + P.w2;
        double t3 = (J_OPEN[2] + (J_FOLD[2] - J_OPEN[2]) * f) * (1 - bl) + P.w3;
        double[] ja = new double[8];
        double ang = 0;
        double[] ts = { t1, t2, t3 };
        for (int i = 0; i < 3; ++i) {
            ang += Math.toRadians(ts[i]);
            ja[2 * i + 2] = ja[2 * i] + SEG[i] * size * Math.cos(ang);
            ja[2 * i + 3] = ja[2 * i + 1] + SEG[i] * size * Math.sin(ang);
        }
        for (int i = 0; i < 4; ++i) {
            plane(w, ja[2 * i], ja[2 * i + 1], 0, w.joints, 3 * i);
        }
        cover(w, ja, size);

        double flut = Math.toRadians(1.2 + 5.0 * P.wind);
        double[] out = w.f;
        for (int i = 0; i < N; ++i) {
            int seg = F_SEG[i], layer = F_LAYER[i];
            double ax = ja[2 * seg], ay = ja[2 * seg + 1];
            double dx = ja[2 * seg + 2] - ax, dy = ja[2 * seg + 3] - ay;
            double dang = dx * dx + dy * dy > 1e-18 ? Math.atan2(dy, dx) : 0;
            double bx = ax + dx * F_U[i] - Math.sin(dang) * F_B[i] * size;
            double by = ay + dy * F_U[i] + Math.cos(dang) * F_B[i] * size;
            double ro = seg == 2 ? F_RO[i] * P.spread : F_RO[i];
            double rf = -86 - SEG_FOLD[seg] + 3 * F_U[i];
            double rel = ro + (rf - ro) * f;
            rel += (BLADE_REL[seg] + 3 * F_U[i] - rel) * bl;
            double amp = flut * (seg == 2 && layer == 0 ? 1.5 : 1);
            double a = dang + Math.toRadians(rel) + amp * Math.sin(time * 7.3 + i * 1.7 + k * 2.3 + s * 0.9);
            double boost = layer == 0 ? (seg == 2 ? 0.35 : seg == 1 ? -0.1 : -0.3) : 0;
            double len = F_L[i] * size * (1 + boost * bl);
            double curve = F_CURVE[i];
            double off = LAYER_OFF[layer] * size;
            int base = i * STRIDE;
            double px = bx, py = by;
            for (int j = 0; j < 3; ++j) {
                if (j > 0) {
                    double h = a + curve * (j == 1 ? 0.25 : 0.75);
                    px += 0.5 * len * Math.cos(h);
                    py += 0.5 * len * Math.sin(h);
                }
                double t = j * 0.5;
                plane(w, px, py, off + P.cup * 0.1 * len * t * t, out, base + 3 * j);
                double aa = a + curve * t;
                double qx = -Math.sin(aa), qy = Math.cos(aa);
                int ao = base + 9 + 3 * j;
                out[ao] = qx * wo[0] + qy * wu[0];
                out[ao + 1] = qx * wo[1] + qy * wu[1];
                out[ao + 2] = qx * wo[2] + qy * wu[2];
            }
            out[base + 18] = F_W[i] * size;
            out[base + 19] = len;
        }
    }

    /** The cover's widths above and below the bones at s (0 at the shoulder, 1 at the hand's tip): {top, bottom}. */
    private static double coverTop(double s, double size) {
        double tip = 1 - 0.75 * WingState.smooth((s - 0.85) / 0.15);
        return size * (0.05 + 0.03 * (1 - s)) * (0.55 + 0.45 * WingState.smooth(s / 0.08)) * tip;
    }

    private static double coverBottom(double s, double size) {
        double tip = 1 - 0.75 * WingState.smooth((s - 0.85) / 0.15);
        return size * (0.055 + 0.035 * (1 - s)) * tip;
    }

    /**
     * The cover of the leading edge: a clean band along the bones, from the shoulder to the hand's tip, over the bases
     * of the coverts (instead of their points), mitered at the joints.
     */
    private static void cover(Wing w, double[] ja, double size) {
        int n = COVER_POINTS;
        double[] px = w.cx, py = w.cy, len = w.cs;
        double[] perp = new double[6];
        for (int j = 0; j < 3; ++j) {
            double dx = ja[2 * j + 2] - ja[2 * j], dy = ja[2 * j + 3] - ja[2 * j + 1];
            double l = Math.sqrt(dx * dx + dy * dy);
            if (l > 1e-9) {
                dx /= l;
                dy /= l;
            } else {
                dx = 1;
                dy = 0;
            }
            perp[2 * j] = -dy;
            perp[2 * j + 1] = dx;
            for (int q = 0; q < COVER_SUB; ++q) {
                int i = j * COVER_SUB + q;
                double t = q / (double) COVER_SUB;
                px[i] = ja[2 * j] + (ja[2 * j + 2] - ja[2 * j]) * t;
                py[i] = ja[2 * j + 1] + (ja[2 * j + 3] - ja[2 * j + 1]) * t;
            }
        }
        px[n - 1] = ja[6];
        py[n - 1] = ja[7];
        len[0] = 0;
        for (int i = 1; i < n; ++i) {
            len[i] = len[i - 1] + Math.sqrt((px[i] - px[i - 1]) * (px[i] - px[i - 1]) + (py[i] - py[i - 1]) * (py[i] - py[i - 1]));
        }
        double total = Math.max(1e-9, len[n - 1]), c = COVER_OFF * size;
        for (int i = 0; i < n; ++i) {
            int j = Math.min(2, i / COVER_SUB);
            double qx = perp[2 * j], qy = perp[2 * j + 1], k = 1;
            if (i % COVER_SUB == 0 && i > 0 && i < n - 1) { // a joint: mitered between its two bones
                int a = i / COVER_SUB - 1;
                double mx = perp[2 * a] + perp[2 * a + 2], my = perp[2 * a + 1] + perp[2 * a + 3];
                double ml = Math.sqrt(mx * mx + my * my);
                if (ml > 1e-6) {
                    qx = mx / ml;
                    qy = my / ml;
                    k = 1 / Math.max(0.5, qx * perp[2 * a] + qy * perp[2 * a + 1]);
                }
            }
            double s = len[i] / total;
            double wt = coverTop(s, size) * k, wb = coverBottom(s, size) * k;
            int o = i * COVER_STRIDE;
            plane(w, px[i] + qx * wt, py[i] + qy * wt, c, w.cover, o);
            plane(w, px[i] - qx * wb, py[i] - qy * wb, c, w.cover, o + 3);
            w.cover[o + 6] = s;
        }
    }

    /** A point (a, b) of the wing's plane, c toward its back side. */
    private static void plane(Wing w, double a, double b, double c, double[] out, int o) {
        out[o] = w.root[0] + a * w.o[0] + b * w.u[0] + c * w.n[0];
        out[o + 1] = w.root[1] + a * w.o[1] + b * w.u[1] + c * w.n[1];
        out[o + 2] = w.root[2] + a * w.o[2] + b * w.u[2] + c * w.n[2];
    }

}
