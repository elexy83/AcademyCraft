package cn.academy.ability.vanilla.liquidshadow.entity;

/**
 * The three attacks of a clone of Shadow Clone (not part of the original mod), each on its own, as approved on
 * 2026-12-23 (tools/liquidshadow/animatic_clone_b.py, POWER_DESIGN.md § 7): one lash of the whip, from the side (17D,
 * it cracks on the belly) or over the head (17E, on the head); the player's hammer done smaller and weaker (the right
 * arm and the haft one straight lever turning round the shoulder, the left arm thrown back and up at the blow, the
 * body lifted round the right shoulder after it); the javelin formed over the shoulder in a sling, then thrown. Its
 * right arm turns into liquid at the elbow meanwhile (arm B of planche_clone_joueur).
 * <p>
 * The math of the animatic, in its frame: x the clone's left, y its back (it faces -y), z up, its feet at the origin;
 * blocks; the figure is the player model, drawn 0.9375 times smaller than its pixels (PX). Pure math: the server uses
 * it for when the blows land and where the javelin leaves the sling, CloneRender to draw them.
 */
public final class CloneMoves {

    private CloneMoves() {}

    public static final int SIDE = 0, OVER = 1, HAMMER = 2, JAVELIN = 3;
    /** A pixel of the player model, in blocks. */
    public static final double PX = 0.9375 / 16;
    /** The parts of a figure (the player model's). */
    public static final int HEAD = 0, BODY = 1, ARM_R = 2, ARM_L = 3, LEG_R = 4, LEG_L = 5;
    /** Their pivots at rest (pixels, the animatic's frame). */
    public static final double[][] PIVOTS = { { 0, 0, 24 }, { 0, 0, 24 }, { -5, 0, 22 }, { 5, 0, 22 }, { -1.9, 0, 12 },
            { 1.9, 0, 12 } };
    static final double[] HIP = { 0, 0, 12 * PX }, NECK = { 0, 0, 24 * PX };
    static final double[] X = { 1, 0, 0 }, Z = { 0, 0, 1 };
    /** The right arm: its pivot (the shoulder), its axis's x, its length below the pivot, where it turns liquid. */
    static final double[] PIVOT_R = { -5, 0, 22 };
    static final double AXIS_X = -6, BELOW = 10, ELBOW = 4;
    /** The liquid at rest: the forearm's length. */
    public static final double FOREARM = (BELOW - ELBOW) * PX;

    /** How long each attack lasts (s). */
    public static double duration(int kind) {
        return switch (kind) {
            case HAMMER -> 2.7;
            case JAVELIN -> 2.3;
            default -> 1.9;
        };
    }

    // ---- the whip: the crack
    public static final double T1 = 0.95;
    /** When the sound starts so that its crack is on T1 (17D cracks at 0.35 s, 17E at 0.2 s). */
    public static final double WHIP_SOUND_SIDE = T1 - 0.35, WHIP_SOUND_OVER = T1 - 0.2;
    /** The liquid: its pieces. */
    static final int N = 48;
    static final double[][] WHIP = { { 0, 0.124 }, { 0.05, 0.112 }, { 0.16, 0.078 }, { 0.55, 0.046 }, { 1, 0.024 } };

    // ---- the javelin
    public static final double TFJ = 0.30, TSET = TFJ + 0.469, TR = 1.10;
    /** The javelin: its grip to its tip; the sling's length. */
    public static final double JTIP = 1.40, LS = 0.60;
    static final double PJ = 120, YJ = -3;
    static final double[][] SLING = { { 0, 0.124 }, { 0.06, 0.110 }, { 0.25, 0.080 }, { 1, 0.062 } };

    // ---- the hammer: the player's v6 timing, weaker
    public static final double SET = 0.80, HOLD = 1.02, HIT = 1.25;
    static final double UP = 1.40, TOP = 1.50, DOWN = 1.78;
    public static final double MELT = 1.95, WHOLE_H = 2.42;
    /** The hammer: times the player's. */
    public static final double KH = 0.78;
    /** The liquid from the elbow to the head's meniscus. */
    static final double L_LIQ = 1.37;
    /**
     * Hammer B: its striking face's half length, its centre (along its haft), where its haft meets the liquid, its
     * half section.
     */
    public static final double A_FACE = 0.553, ZC_HEAD = 1.80, HAFT_END = 1.36, H_HEAD = 0.231;
    static final double[][] OCT = { { 0.231, 0.156 }, { 0.156, 0.231 }, { -0.156, 0.231 }, { -0.231, 0.156 },
            { -0.231, -0.156 }, { -0.156, -0.231 }, { 0.156, -0.231 }, { 0.231, -0.156 } };
    static final double TORSO_MAX = 40, LEGS_MAX = -14, SPREAD = 10;
    static final int NL = 36;
    static final double[][] LEVER_R = { { 0.0, 0.124 }, { 0.20, 0.112 }, { 0.32, 0.096 }, { 0.50, 0.066 },
            { 0.80, 0.058 }, { 5.0, 0.056 } };

    // ---------------------------------------------------------------- easings, keys

    static final int COS = 0, SQ = 1, P22 = 2, LIN = 3, SIN = 4;

    static double ease(double u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
    }

    static double easing(int e, double u) {
        return switch (e) {
            case SQ -> u * u;
            case P22 -> Math.pow(Math.max(0, u), 2.2);
            case LIN -> u;
            case SIN -> Math.sin(0.5 * Math.PI * u);
            default -> {
                double c = Math.max(0, Math.min(1, u));
                yield (1 - Math.cos(Math.PI * c)) / 2;
            }
        };
    }

    /** (time, values...) keys, cosine eased unless the arriving key says otherwise. */
    static final class Keys {

        private final double[] t = new double[16];
        private final double[][] v = new double[16][];
        private final int[] e = new int[16];
        private int n;

        /** A key arriving with its own easing (named apart: k(t, 20, -8) would take 20 for an easing). */
        Keys ke(double time, int ease, double... values) {
            t[n] = time;
            e[n] = ease;
            v[n++] = values;
            return this;
        }

        Keys k(double time, double... values) {
            return ke(time, COS, values);
        }

        void clear() {
            n = 0;
        }

        double[] at(double time, double[] out) {
            int m = v[0].length;
            if (time <= t[0]) {
                System.arraycopy(v[0], 0, out, 0, m);
                return out;
            }
            for (int i = 0; i + 1 < n; ++i) {
                if (time <= t[i + 1]) {
                    double u = easing(e[i + 1], (time - t[i]) / (t[i + 1] - t[i]));
                    for (int j = 0; j < m; ++j) {
                        out[j] = v[i][j] + (v[i + 1][j] - v[i][j]) * u;
                    }
                    return out;
                }
            }
            System.arraycopy(v[n - 1], 0, out, 0, m);
            return out;
        }

        double at(double time) {
            return at(time, ONE)[0];
        }

        private final double[] ONE = new double[1];

    }

    /** A profile: (t, value) pairs, smoothstepped between. */
    static double prof(double[][] pairs, double t) {
        if (t <= pairs[0][0]) {
            return pairs[0][1];
        }
        for (int i = 0; i + 1 < pairs.length; ++i) {
            if (t <= pairs[i + 1][0]) {
                double u = (t - pairs[i][0]) / (pairs[i + 1][0] - pairs[i][0]);
                return pairs[i][1] + (pairs[i + 1][1] - pairs[i][1]) * u * u * (3 - 2 * u);
            }
        }
        return pairs[pairs.length - 1][1];
    }

    // ---------------------------------------------------------------- 3d (rotations as row-major 3x3)

    public static double[] rx(double deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new double[] { 1, 0, 0, 0, c, -s, 0, s, c };
    }

    public static double[] ry(double deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new double[] { c, 0, s, 0, 1, 0, -s, 0, c };
    }

    public static double[] rz(double deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new double[] { c, -s, 0, s, c, 0, 0, 0, 1 };
    }

    static final double[] I = { 1, 0, 0, 0, 1, 0, 0, 0, 1 };

    public static double[] mul(double[] a, double[] b) {
        double[] r = new double[9];
        for (int i = 0; i < 3; ++i) {
            for (int j = 0; j < 3; ++j) {
                r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
            }
        }
        return r;
    }

    static double[] transpose(double[] a) {
        return new double[] { a[0], a[3], a[6], a[1], a[4], a[7], a[2], a[5], a[8] };
    }

    public static double[] apply(double[] m, double[] p) {
        return new double[] { m[0] * p[0] + m[1] * p[1] + m[2] * p[2], m[3] * p[0] + m[4] * p[1] + m[5] * p[2],
                m[6] * p[0] + m[7] * p[1] + m[8] * p[2] };
    }

    static double[] add(double[] a, double[] b) {
        return new double[] { a[0] + b[0], a[1] + b[1], a[2] + b[2] };
    }

    static double[] sub(double[] a, double[] b) {
        return new double[] { a[0] - b[0], a[1] - b[1], a[2] - b[2] };
    }

    static double[] scale(double[] a, double k) {
        return new double[] { a[0] * k, a[1] * k, a[2] * k };
    }

    static double[] addScaled(double[] a, double[] b, double k) {
        return new double[] { a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k };
    }

    static double len(double[] a) {
        return Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    }

    public static double[] unit(double[] a) {
        double l = len(a);
        return l < 1e-12 ? new double[] { 0, 0, 1 } : scale(a, 1 / l);
    }

    static double[] cross(double[] a, double[] b) {
        return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    static double angle(double[] a, double[] b) {
        double c = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]) / Math.max(1e-12, len(a) * len(b));
        return Math.acos(Math.max(-1, Math.min(1, c)));
    }

    /** An arm's rotation in the world: pitch 0 hanging, 90 forward, 180 up; yaw + toward the clone's left. */
    static double[] armRot(double pitch, double yaw) {
        return mul(rz(yaw), rx(-pitch));
    }

    /** (pitch, yaw) of a direction, as armRot takes them. */
    static double[] pitchYaw(double[] d) {
        double[] u = unit(d);
        double h = Math.hypot(u[0], u[1]);
        return new double[] { Math.toDegrees(Math.atan2(h, -u[2])), Math.toDegrees(Math.atan2(u[0], -u[1])) };
    }

    /**
     * A part's place: its rest pixels to the world (blocks), w(p) = PX R p + t. rigid(R, pivot): turned by R round its
     * pivot.
     */
    public static final class Rigid {

        public final double[] r = I.clone(), t = new double[3];

        void set(double[] rot, double[] pivotPx) {
            System.arraycopy(rot, 0, r, 0, 9);
            double[] rp = apply(rot, pivotPx);
            for (int k = 0; k < 3; ++k) {
                t[k] = (pivotPx[k] - rp[k]) * PX;
            }
        }

        /** Then moved by G(q) = about + rot (q - about) (the world: blocks to blocks). */
        void then(double[] rot, double[] about) {
            double[] nr = mul(rot, r);
            double[] nt = add(about, apply(rot, sub(t, about)));
            System.arraycopy(nr, 0, r, 0, 9);
            System.arraycopy(nt, 0, t, 0, 3);
        }

        /** A rest point (pixels) in the world. */
        public double[] at(double[] px) {
            return add(scale(apply(r, px), PX), t);
        }

    }

    // ---------------------------------------------------------------- a figure

    /** The clone at a moment of an attack: its parts and the liquid of its arm (the animatic's frame). */
    public static final class Figure {

        public final Rigid[] parts = { new Rigid(), new Rigid(), new Rigid(), new Rigid(), new Rigid(), new Rigid() };
        /** Its right forearm is liquid (the arm cut at the elbow, pixels below the pivot: ELBOW). */
        public boolean cut;
        /** The liquid: its points from inside the upper arm to its end, their radii. */
        public final double[][] pts = new double[64][];
        public final double[] radius = new double[64];
        public int n;
        /** The whip's blade: how grown (0: none), its base and direction. */
        public double blade;
        public double[] bladeAt, bladeDir;
        /** The javelin in the sling: how formed (0: none), its grip and direction. */
        public double javelin;
        public double[] javelinAt, javelinDir;
        /** The hammer's head: its scale (0: none), where its haft meets the liquid, its direction. */
        public double head;
        public double[] headAt, headDir;
        /** The body lifted after the blow: the yaw the legs turn by. */
        public double legsYaw;

        void clear() {
            cut = false;
            n = 0;
            blade = javelin = head = 0;
            legsYaw = 0;
        }

    }

    public static final double ELBOW_PX = ELBOW, AXIS_PX = AXIS_X;

    // ---------------------------------------------------------------- the whip and the javelin: the arm drives the liquid

    /**
     * An attack where the arm drives the liquid (the whip's lash, the javelin's sling): each piece of the liquid points
     * where the arm pointed a little earlier and falls under its weight where the arm no longer drives it.
     */
    public static final class Sling {

        public final int kind;
        final Keys arm = new Keys(), len = new Keys(), body = new Keys(), left = new Keys();
        final double tau, droop, whole0, whole1;
        /** The lash's end and length (solved for its target: see aim). */
        public double p, y, l;
        private final double[] tmp2 = new double[2];

        public Sling(int kind) {
            this.kind = kind;
            boolean whip = kind != JAVELIN;
            tau = whip ? 0.13 : 0.03;
            droop = whip ? 0.6 : 0.12;
            whole0 = whip ? 0.15 : 0.10;
            whole1 = whip ? 1.40 : 1.62;
            p = kind == OVER ? 120 : 100;
            y = -5;
            l = 3.0;
            build();
        }

        void build() {
            arm.clear();
            len.clear();
            body.clear();
            left.clear();
            double dur = duration(kind);
            if (kind == SIDE) {
                arm.k(0.00, 20, -8).k(0.30, 32, -22).k(0.66, 86, -106).k(0.70, 87, -110).ke(0.82, SQ, p, y)
                        .k(0.95, p - 4, y + 6).k(1.15, 75, 4);
                len.k(0.0, 0.35).k(0.30, 0.35).k(0.66, 1.9).k(0.70, 1.9).k(0.90, l).k(1.02, l);
                body.k(0.0, 0, 0).k(0.30, 0, 0).k(0.66, -22, -6).k(0.70, -24, -7).ke(0.82, SQ, 12, 8).k(0.95, 14, 10)
                        .k(1.15, 4, 4);
                left.k(0.0, 10).k(0.66, 55).ke(0.82, SQ, -30).k(0.95, -35).k(1.15, 0);
            } else if (kind == OVER) {
                arm.k(0.00, 20, -8).k(0.30, 70, -14).k(0.62, 192, -4).k(0.70, 198, -4).ke(0.82, P22, p, y)
                        .k(0.95, p - 8, y).k(1.15, 75, 0);
                len.k(0.0, 0.35).k(0.30, 0.35).k(0.62, 1.5).k(0.70, 1.5).k(0.90, l).k(1.02, l);
                body.k(0.0, 0, 0).k(0.30, 0, -2).k(0.62, -6, -10).k(0.70, -6, -12).ke(0.82, SQ, 4, 12).k(0.95, 4, 14)
                        .k(1.15, 2, 8);
                left.k(0.0, 10).k(0.62, -20).k(0.70, -25).ke(0.82, SQ, 30).k(0.95, 35).k(1.15, 0);
            } else {
                arm.k(0.0, 20, -8).k(0.10, 24, -8).k(0.60, 200, -2).k(TSET, 206, -2).k(0.96, 214, -2)
                        .ke(TR, P22, PJ, YJ).k(1.25, 85, 0).k(1.65, 30, -6).k(dur, 20, -8);
                len.k(0.0, 0.35).k(0.12, 0.35).k(0.55, LS).k(TR, LS).k(1.55, 0.35).k(dur, 0.35);
                body.k(0.0, 0, 0).k(0.60, -4, -6).k(TSET, -6, -8).k(0.96, -10, -12).ke(TR, SQ, 8, 14).k(1.30, 6, 12)
                        .k(1.70, 0, 2).k(dur, 0, 0);
                left.k(0.0, 10).k(TSET, 50).k(0.96, 60).ke(TR, SQ, -25).k(1.50, 5).k(dur, 10);
                return;
            }
            // the arm back down, the liquid back in
            arm.k(1.45, 30, -6).k(dur, 20, -8);
            len.k(1.30, 0.35).k(dur, 0.35);
            body.k(1.40, 0, 0).k(dur, 0, 0);
            left.k(1.40, 10).k(dur, 10);
        }

        /** The torso's rotation at t: turned by its yaw, leaning (+ forward) about the hips. */
        double[] upper(double t) {
            double[] b = body.at(t, tmp2);
            return mul(rz(b[0]), rx(b[1]));
        }

        double[] armDir(double t) {
            double[] a = arm.at(t, new double[2]);
            return apply(armRot(a[0], a[1]), new double[] { 0, 0, -1 });
        }

        /** How hard the arm drives the liquid at t (its turning speed, 0..1). */
        double drive(double t) {
            double h = 0.01;
            return Math.min(1, angle(armDir(t - h), armDir(t + h)) / (2 * h) / 6);
        }

        /** The elbow (the world) at t. */
        double[] elbow(double t) {
            double[] a = arm.at(t, new double[2]);
            double[] ru = upper(t);
            double[] shoulder = add(HIP, apply(ru, sub(scale(PIVOT_R, PX), HIP)));
            return add(shoulder, scale(apply(armRot(a[0], a[1]), new double[] { AXIS_X - PIVOT_R[0], 0, -ELBOW }), PX));
        }

        /** The liquid's points from the elbow (the world): N + 1 of them into out. */
        void rope(double t, double[][] out) {
            out[0] = elbow(t);
            double length = len.at(t);
            double seg = length / N;
            double[] flat = { 0, -1, 0 };
            for (int i = 0; i < N; ++i) {
                double s = (i + 0.5) / N;
                double tt = t - tau * Math.pow(s, 1.3);
                double[] d = armDir(tt);
                double g = droop * Math.pow(s, 1.5) * (1 - drive(tt));
                d = unit(new double[] { d[0] * (1 - g), d[1] * (1 - g), d[2] * (1 - g) - g });
                if (Math.abs(d[2]) < 0.999) {
                    flat = unit(new double[] { d[0], d[1], 0 });
                }
                double[] q = addScaled(out[i], d, seg);
                if (q[2] < 0.04) { // on the ground it runs along it, never through it
                    q = addScaled(out[i], flat, seg);
                    q[2] = 0.04;
                }
                out[i + 1] = q;
            }
        }

        private final double[][] work = new double[N + 1][];

        /** The lash's end and length so that the bent liquid's tip lands on its target (the animatic's frame) at T1. */
        public double aim(double[] target) {
            if (kind == JAVELIN) {
                return 0;
            }
            for (int it = 0; it < 8; ++it) {
                rope(T1, work);
                double[] e = work[0], tip = work[N];
                double[] w = pitchYaw(sub(target, e)), h = pitchYaw(sub(tip, e));
                double dy = w[1] - h[1];
                dy -= 360 * Math.round(dy / 360);
                p += w[0] - h[0];
                y = Math.max(-150, Math.min(150, y + dy));
                l = Math.max(0.6, Math.min(6.5, l * len(sub(target, e)) / Math.max(1e-6, len(sub(tip, e)))));
                build();
            }
            rope(T1, work);
            return len(sub(work[N], target));
        }

        /** Where the liquid's end is at t (the javelin leaves the sling there at TR). */
        public double[] end(double t) {
            rope(t, work);
            return work[N];
        }

        /** The clone at t, its javelin pointing at target (the javelin only). */
        public void figure(double t, double[] target, Figure f) {
            f.clear();
            double[] b = body.at(t, tmp2);
            double by = b[0], lean = b[1];
            double[] ru = mul(rz(by), rx(lean));
            double[] legs = rz(0.3 * by);
            double leftPitch = left.at(t);
            pose(f.parts[BODY], I, BODY, ru, HIP);
            pose(f.parts[HEAD], mul(rz(-0.6 * by), rx(-0.7 * lean)), HEAD, ru, HIP);
            pose(f.parts[ARM_L], mul(rx(-leftPitch), ry(-6)), ARM_L, ru, HIP);
            pose(f.parts[LEG_R], rx(14), LEG_R, legs, new double[3]);
            pose(f.parts[LEG_L], rx(-14), LEG_L, legs, new double[3]);
            f.legsYaw = 0.3 * by;
            double[] a = arm.at(t, new double[2]);
            double[] local = mul(transpose(ru), armRot(a[0], a[1]));
            pose(f.parts[ARM_R], local, ARM_R, ru, HIP);
            if (t < whole0 || t > whole1) {
                return;
            }
            f.cut = true;
            rope(t, work);
            double[] d0 = unit(sub(work[1], work[0]));
            int n = N + 1;
            for (int i = 0; i < n; ++i) {
                f.pts[i] = work[i];
            }
            f.pts[0] = addScaled(work[0], d0, -0.035); // (starting inside the upper arm)
            f.n = n;
            double length = len.at(t);
            for (int i = 0; i < n; ++i) {
                double u = i / (double) (n - 1);
                f.radius[i] = kind == JAVELIN ? prof(SLING, u * length / LS) : prof(WHIP, u * length / l);
            }
            double[] end = f.pts[n - 1], along = unit(sub(end, f.pts[n - 3]));
            if (kind != JAVELIN) {
                double grow = ease((length - 1.2) / 0.8);
                if (grow > 0.02) {
                    f.blade = grow;
                    f.bladeAt = addScaled(end, along, -0.012);
                    f.bladeDir = along;
                }
            } else if (t > TFJ && t < TR) { // the javelin, held by the sling's end closed round it
                double g = ease((t - TFJ) / (TSET - TFJ));
                if (g > 0.02) {
                    f.javelin = g;
                    f.javelinAt = end;
                    f.javelinDir = unit(sub(target, end));
                }
            }
        }

    }

    /** A part turned by rot round its pivot, then the whole by world round about. */
    private static void pose(Rigid r, double[] rot, int part, double[] world, double[] about) {
        r.set(rot, PIVOTS[part]);
        r.then(world, about);
    }

    // ---------------------------------------------------------------- the hammer

    static final Keys TORSO = new Keys().k(0.0, 0, 0).k(0.08, 0, 0).k(SET, -18, -4).k(HOLD, -20, -7)
            .ke(HIT, P22, 22, 14).k(MELT, 22, 14).k(WHOLE_H, 0, 0);
    static final Keys LEFT_ARM = new Keys().k(0.0, 6, -4).k(0.08, 6, -4).k(SET, 60, -16).k(HOLD, 66, -14)
            .ke(1.12, SQ, 30, -10).ke(HIT, LIN, -120, -18).ke(1.31, SIN, -142, -22).k(1.62, -128, -18).k(2.10, 4, -4)
            .k(2.7, 6, -4);
    /** The lever's pitch at the impact, where its head touches the ground (in front), the head's front. */
    public static final double P_HIT;
    public static final double[] IMPACT;
    public static final double FRONT;
    /** The right shoulder at the blow (the lift turns the body round it). */
    static final double[] S_R;
    static final Keys RIGHT;

    static {
        S_R = add(HIP, apply(torso(HIT), sub(scale(PIVOT_R, PX), HIP)));
        double[] found = null;
        double pHit = 60;
        double[] pv = S_R;
        for (int i = 900; i > 0; --i) {
            double p = i / 10.0;
            double[] ra = armRot(p, 0);
            double[] a = apply(ra, new double[] { 0, 0, -1 });
            double[] e = add(pv, scale(apply(ra, new double[] { AXIS_X - PIVOT_R[0], 0, -ELBOW }), PX));
            double[][] pts = headPoints(addScaled(e, a, L_LIQ - 0.02), a, KH);
            double[] low = pts[0];
            double front = pts[0][1];
            for (double[] q : pts) {
                if (q[2] < low[2]) {
                    low = q;
                }
                front = Math.min(front, q[1]);
            }
            if (low[2] <= 0.012) {
                pHit = p;
                found = new double[] { low[0], low[1], 0.01, front };
                break;
            }
        }
        P_HIT = pHit;
        IMPACT = found == null ? new double[] { -0.3, -1.9, 0.01 } : new double[] { found[0], found[1], found[2] };
        FRONT = found == null ? -2.1 : found[3];
        RIGHT = new Keys().k(0.0, 10).k(0.08, 10).k(SET, -95).k(0.88, -98).k(HOLD, -92).ke(HIT, P22, P_HIT - 360)
                .k(MELT + 0.10, P_HIT - 360).k(WHOLE_H, -355);
    }

    /** The torso before the lift: turned (yaw) and leaning (+ forward) about the hips. */
    static double[] torso(double t) {
        double[] v = TORSO.at(t, new double[2]);
        return mul(rz(v[0]), rx(v[1]));
    }

    /** 0..1: thrown up fast after the impact, held, falling back. */
    static double lift(double t) {
        if (t < HIT) {
            return 0;
        }
        if (t < UP) {
            return Math.sin(0.5 * Math.PI * (t - HIT) / (UP - HIT)) * 0.97;
        }
        if (t < TOP) {
            return 0.97 + 0.03 * Math.sin(0.5 * Math.PI * (t - UP) / (TOP - UP));
        }
        if (t < DOWN) {
            double u = (t - TOP) / (DOWN - TOP);
            return 1 - u * u * (3 - 2 * u);
        }
        return 0;
    }

    /** The liquid from the elbow: the forearm growing into the haft, stretched by the slam, drawn back in after. */
    static double liquidLen(double t) {
        double l = FOREARM + (L_LIQ - FOREARM) * ease((t - 0.05) / 0.55);
        if (HOLD < t && t < HIT) {
            l *= 1 + 0.08 * Math.sin(Math.PI * (t - HOLD) / (HIT - HOLD));
        }
        return FOREARM + (l - FOREARM) * (1 - ease((t - MELT) / 0.30));
    }

    /** How far the far end trails behind the arm (degrees of pitch). */
    static double lag(double t) {
        if (0.08 < t && t < SET) {
            return 5 * Math.sin(Math.PI * (t - 0.08) / (SET - 0.08));
        }
        if (HOLD < t && t < HIT) {
            return 9 * Math.sin(Math.PI * (t - HOLD) / (HIT - HOLD));
        }
        return 0;
    }

    /** The liquid rings after the blow: its middle bows across, both ends still. */
    static double haftRing(double t) {
        if (t < HIT) {
            return 0;
        }
        double dt = t - HIT;
        return 0.06 * Math.exp(-dt / 0.14) * Math.sin(2 * Math.PI * 5 * dt);
    }

    /** The head's scale: it swells from 0.3 s, sets on the tung with a small overshoot, shivers (v6), melts. */
    static double headK(double t) {
        double k;
        if (t < 0.30) {
            k = 0;
        } else if (t < SET) {
            k = KH * ease((t - 0.30) / (SET - 0.30));
        } else {
            double dt = t - SET;
            k = KH * (1 + 0.05 * Math.exp(-dt / 0.06) * Math.cos(dt * 60));
            if (dt < 1) {
                k *= 1 + 0.012 * Math.exp(-dt / 0.45) * Math.sin(2 * Math.PI * 2.5 * dt);
            }
            if (t >= HIT) {
                k *= 1 + 0.025 * Math.exp(-(t - HIT) / 0.25) * Math.sin(2 * Math.PI * 2.5 * (t - HIT));
            }
        }
        return k * (1 - ease((t - MELT) / 0.22));
    }

    /** The corners of hammer B's head on a haft ending at end along d. */
    static double[][] headPoints(double[] end, double[] d, double k) {
        double[] u = unit(cross(X, d));
        double[] w = cross(d, u);
        double[] c = addScaled(end, d, (ZC_HEAD - HAFT_END) * k);
        double[][] out = new double[16][];
        int i = 0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (double[] o : OCT) {
                out[i++] = add(add(add(c, scale(u, sx * A_FACE * k)), scale(w, o[0] * k)), scale(d, o[1] * k));
            }
        }
        return out;
    }

    /** The clone swinging its liquid hammer at t; after the blow its body is lifted round the right shoulder. */
    public static void hammer(double t, Figure f) {
        f.clear();
        double[] tv = TORSO.at(t, new double[2]);
        double[] rt = mul(rz(tv[0]), rx(tv[1]));
        double yaw = tv[0];
        double li = lift(t);
        double jolt = t >= DOWN ? 2 * Math.exp(-(t - DOWN) / 0.09) * Math.sin((t - DOWN) * 30) : 0;
        double[] rUp = rx(TORSO_MAX * li + jolt);
        double[] rLegs = rx(TORSO_MAX * li + jolt + LEGS_MAX * lift(t - 0.06));
        double spread = SPREAD * lift(t - 0.08);
        // the upper body: the torso about the hips, then the lift round the right shoulder at the blow
        Rigid body = f.parts[BODY];
        body.set(I, PIVOTS[BODY]);
        body.then(rt, HIP);
        body.then(rUp, S_R);
        double[] hip = body.at(new double[] { 0, 0, 12 }), neck = body.at(new double[] { 0, 0, 24 });
        // the head upright, carried by the neck
        Rigid head = f.parts[HEAD];
        head.set(I, PIVOTS[HEAD]);
        double[] off = sub(neck, NECK);
        for (int k = 0; k < 3; ++k) {
            head.t[k] += off[k];
        }
        // the legs: the right back and out, the left forward and out; the hips folding after the lift
        for (int part = LEG_R; part <= LEG_L; ++part) {
            double sg = part == LEG_R ? 1 : -1;
            double[] rLeg = mul(mul(rz(0.3 * yaw), rx(12 * sg)), ry(sg * (6 + spread)));
            Rigid r = f.parts[part];
            r.set(rLeg, PIVOTS[part]);
            // hip + rLegs (top + rLeg (p PX - top) - HIP): the rest hip moved onto the lifted one
            r.then(rLegs, HIP);
            double[] d = sub(hip, HIP);
            for (int k = 0; k < 3; ++k) {
                r.t[k] += d[k];
            }
        }
        f.legsYaw = 0.3 * yaw;
        // the arms: their shoulders carried by the upper body, turned in the world
        double p = RIGHT.at(t);
        double[] ra = armRot(p, 0);
        double[] la = LEFT_ARM.at(t, new double[2]);
        armAt(f.parts[ARM_R], ra, body, ARM_R);
        armAt(f.parts[ARM_L], armRot(la[0], la[1]), body, ARM_L);
        if (t > WHOLE_H) {
            return;
        }
        f.cut = true;
        // the lever: the right arm and its liquid in one straight line from the shoulder
        double[] pv = add(HIP, apply(rt, sub(scale(PIVOT_R, PX), HIP)));
        double[] a = apply(ra, new double[] { 0, 0, -1 });
        double[] e = add(pv, scale(apply(ra, new double[] { AXIS_X - PIVOT_R[0], 0, -ELBOW }), PX));
        double l = liquidLen(t), lg = lag(t), ring = haftRing(t);
        double[] side = unit(cross(X, a));
        f.pts[0] = addScaled(e, a, -0.035);
        f.pts[1] = e;
        double[] q = e;
        for (int i = 0; i < NL; ++i) {
            double s = (i + 0.5) / NL;
            q = addScaled(q, apply(armRot(p + lg * Math.pow(s, 1.5), 0), new double[] { 0, 0, -1 }), l / NL);
            f.pts[i + 2] = addScaled(q, side, ring * Math.sin(Math.PI * (i + 1) / NL));
        }
        int n = NL + 2;
        f.n = n;
        for (int i = 0; i < n; ++i) { // by the distance along it
            double u = i / (double) (n - 1);
            f.radius[i] = prof(LEVER_R, Math.max(0, (u * (NL + 1) - 1) * l / NL));
        }
        double k = headK(t);
        if (k > 0.03 && l > FOREARM + 0.25) {
            double[] dd = unit(sub(f.pts[n - 1], f.pts[n - 2]));
            f.head = k;
            f.headAt = addScaled(f.pts[n - 1], dd, -0.02);
            f.headDir = dd;
        }
    }

    /** An arm turned by rot (the world) at its shoulder, carried by the upper body. */
    private static void armAt(Rigid r, double[] rot, Rigid body, int part) {
        double[] pw = body.at(PIVOTS[part]);
        r.set(rot, PIVOTS[part]);
        double[] at = r.at(PIVOTS[part]);
        double[] d = sub(pw, at);
        for (int k = 0; k < 3; ++k) {
            r.t[k] += d[k];
        }
    }

}
