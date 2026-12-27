package cn.academy.ability.vanilla.hydrohand;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * How the water of Hydro Hand moves (POWER_DESIGN.md § 9.6), the approved animatics (tools/hydrohand/animatic.py,
 * animatic2.py) in Java: a current is a head on a way with eased speeds, its body the last stretch of the head's way.
 * <p>
 * The frame of the sheets: x and y level, z up, in blocks, round the player's feet. In the game its axes are the
 * world's (x = x, y = -z, z = y): the currents swim round the player whichever way he looks. The sheets' player faces
 * -y; a blow, the ball, a typhoon are built in that frame and turned by psi to where the player aims (attack frame).
 * <p>
 * Common: the server reads from it how long a blow takes (when it hits).
 */
public final class HydroMotion {

    private HydroMotion() {}

    public static final double TAU = Math.PI * 2;
    /** Blocks/s²: how drops fall. */
    public static final double G = -14.0;
    /** Rad/s: the currents swim round the player in about four seconds. */
    public static final double OMEGA = 1.55;
    /** Blocks: a current's length. */
    public static final double BODY = 2.0;

    /**
     * The orbits: height, radius, centre angle and span (degrees, from +x, counter-clockwise seen from above), wave.
     * The four of the sheets, then two more for the fifth and sixth currents.
     */
    public static final double[][] ORBITS = {
            { 1.55, 1.05, 118, 115, 0.10 },
            { 0.92, 1.15, 300, 125, 0.08 },
            { 2.18, 0.95, 25, 105, 0.07 },
            { 1.22, 1.20, 232, 95, 0.09 },
            { 1.86, 1.10, 170, 100, 0.08 },
            { 0.62, 1.25, 60, 110, 0.07 },
    };

    public static final int MAX = ORBITS.length;

    // ---------------------------------------------------------------- vectors, curves

    public static final class V3 {

        public static final V3 ZERO = new V3(0, 0, 0), X = new V3(1, 0, 0), Y = new V3(0, 1, 0), Z = new V3(0, 0, 1);

        public final double x, y, z;

        public V3(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public V3 add(V3 o) {
            return new V3(x + o.x, y + o.y, z + o.z);
        }

        /** this + o * k */
        public V3 add(V3 o, double k) {
            return new V3(x + o.x * k, y + o.y * k, z + o.z * k);
        }

        public V3 add(double dx, double dy, double dz) {
            return new V3(x + dx, y + dy, z + dz);
        }

        public V3 sub(V3 o) {
            return new V3(x - o.x, y - o.y, z - o.z);
        }

        public V3 mul(double k) {
            return new V3(x * k, y * k, z * k);
        }

        public double dot(V3 o) {
            return x * o.x + y * o.y + z * o.z;
        }

        public V3 cross(V3 o) {
            return new V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
        }

        public double len() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        public double dist(V3 o) {
            double dx = x - o.x, dy = y - o.y, dz = z - o.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        public V3 norm() {
            double l = len();
            return l < 1e-12 ? this : new V3(x / l, y / l, z / l);
        }

        public V3 lerp(V3 b, double u) {
            return new V3(x + (b.x - x) * u, y + (b.y - y) * u, z + (b.z - z) * u);
        }

        /** Turned by a round the z axis. */
        public V3 rotZ(double a) {
            double c = Math.cos(a), s = Math.sin(a);
            return new V3(x * c - y * s, x * s + y * c, z);
        }

        public V3 level() {
            return new V3(x, y, 0);
        }

        @Override
        public String toString() {
            return String.format("(%.3f, %.3f, %.3f)", x, y, z);
        }
    }

    public static V3 v(double x, double y, double z) {
        return new V3(x, y, z);
    }

    /** Points along a polyline by arc length. */
    public static final class Path {

        public final V3[] p;
        public final double[] s;

        public Path(List<V3> pts) {
            p = pts.toArray(new V3[0]);
            s = new double[p.length];
            for (int i = 1; i < p.length; ++i) {
                s[i] = s[i - 1] + p[i].dist(p[i - 1]);
            }
        }

        public double length() {
            return s.length == 0 ? 0 : s[s.length - 1];
        }

        private int seg(double d) {
            int j = Arrays.binarySearch(s, d);
            if (j < 0) {
                j = -j - 2;
            }
            return Math.max(0, Math.min(p.length - 2, j));
        }

        public V3 at(double d) {
            if (p.length == 1) {
                return p[0];
            }
            d = Math.max(0, Math.min(length(), d));
            int j = seg(d);
            double f = (d - s[j]) / Math.max(1e-9, s[j + 1] - s[j]);
            return p[j].lerp(p[j + 1], f);
        }

        public V3 dir(double d) {
            if (p.length == 1) {
                return V3.Z;
            }
            int j = seg(Math.max(0, Math.min(length(), d)));
            return p[j + 1].sub(p[j]).norm();
        }
    }

    public static double length(List<V3> pts) {
        double L = 0;
        for (int i = 1; i < pts.size(); ++i) {
            L += pts.get(i).dist(pts.get(i - 1));
        }
        return L;
    }

    public static double ease(double u) {
        u = Math.min(1.0, Math.max(0.0, u));
        return u * u * (3 - 2 * u);
    }

    public static double smooth(double a, double b, double t) {
        return ease((t - a) / (b - a));
    }

    public static double lerp(double a, double b, double u) {
        return a + (b - a) * u;
    }

    /** 1 between t0 and t1, easing in and out over rise. */
    public static double bump(double t, double t0, double t1, double rise) {
        return ease((t - t0) / rise) * (1 - ease((t - t1) / rise));
    }

    public static List<V3> bezier(V3 p0, V3 p1, V3 p2, V3 p3, int n) {
        List<V3> out = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; ++i) {
            double t = (double) i / n, s = 1 - t;
            out.add(p0.mul(s * s * s).add(p1, 3 * s * s * t).add(p2, 3 * s * t * t).add(p3, t * t * t));
        }
        return out;
    }

    @SafeVarargs
    public static List<V3> polyline(List<V3>... parts) {
        List<V3> out = new ArrayList<>();
        for (List<V3> part : parts) {
            for (V3 q : part) {
                if (out.isEmpty() || q.dist(out.get(out.size() - 1)) > 1e-6) {
                    out.add(q);
                }
            }
        }
        return out;
    }

    /** A smooth curve through the points (Catmull-Rom), n points a stretch. */
    public static List<V3> spline(List<V3> points, int n) {
        List<V3> P = new ArrayList<>();
        P.add(points.get(0).mul(2).sub(points.get(1)));
        P.addAll(points);
        int m = points.size();
        P.add(points.get(m - 1).mul(2).sub(points.get(m - 2)));
        List<V3> out = new ArrayList<>();
        for (int i = 1; i < P.size() - 2; ++i) {
            V3 p0 = P.get(i - 1), p1 = P.get(i), p2 = P.get(i + 1), p3 = P.get(i + 2);
            int count = n + (i == P.size() - 3 ? 1 : 0);
            for (int j = 0; j < count; ++j) {
                double u = (double) j / n;
                V3 a = p1.mul(2), b = p2.sub(p0).mul(u), c = p0.mul(2).sub(p1.mul(5)).add(p2.mul(4)).sub(p3).mul(u * u),
                        d = p1.mul(3).sub(p0).sub(p2.mul(3)).add(p3).mul(u * u * u);
                out.add(a.add(b).add(c).add(d).mul(0.5));
            }
        }
        return out;
    }

    /** The whip's waves: pts moved up and down along their length, dying out at both ends. */
    public static List<V3> waveZ(List<V3> pts, double amp, double wavelength, double a, double b) {
        double L = length(pts), s = 0;
        List<V3> out = new ArrayList<>(pts.size());
        for (int i = 0; i < pts.size(); ++i) {
            if (i > 0) {
                s += pts.get(i).dist(pts.get(i - 1));
            }
            double f = s / Math.max(1e-9, L);
            out.add(pts.get(i).add(0, 0, amp * Math.sin(TAU * s / wavelength) * smooth(0.0, a, f) * (1 - smooth(b, 1.0, f))));
        }
        return out;
    }

    /** The part of the path from arc length s0 to s1 (clamped), n + 1 points. */
    public static List<V3> window(Path path, double s0, double s1, int n) {
        s0 = Math.max(0, s0);
        s1 = Math.min(path.length(), s1);
        List<V3> out = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; ++i) {
            out.add(path.at(s0 + (s1 - s0) * i / n));
        }
        return out;
    }

    /** n + 1 points along pts, evenly spaced (at least 16 a block); its length in out[0] if out isn't null. */
    public static List<V3> resample(List<V3> pts, int n, double[] length) {
        Path path = new Path(pts);
        double L = path.length();
        n = Math.max(n, (int) (L * 16));
        List<V3> out = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; ++i) {
            out.add(path.at(L * i / n));
        }
        if (length != null) {
            length[0] = L;
        }
        return out;
    }

    // ---------------------------------------------------------------- the ways of the heads

    /** Where a head is at a time. */
    public interface Head {
        V3 at(double t);
    }

    public static Head still(V3 p) {
        return t -> p;
    }

    /** A head going along pts from t0 to t1, leaving at speed v0 and arriving at speed v1 (blocks/s). */
    public static Head leg(List<V3> pts, double t0, double t1, double v0, double v1) {
        Path path = new Path(pts);
        double L = path.length(), D = Math.max(1e-4, t1 - t0);
        if (L < 1e-6) {
            V3 p = pts.get(pts.size() - 1);
            return t -> p;
        }
        // (the speeds at the ends kept within what keeps the head going forward)
        double a0 = Math.min(3.0, v0 * D / L), a1 = Math.min(3.0, v1 * D / L);
        return t -> {
            double u = Math.min(1.0, Math.max(0.0, (t - t0) / D));
            double h = (u * u * u - 2 * u * u + u) * a0 + (-2 * u * u * u + 3 * u * u) + (u * u * u - u * u) * a1;
            return path.at(h * L);
        };
    }

    /** s(t): how far along a way of length L a head has gone (the same easing as leg()). */
    public static double progress(double L, double t0, double t1, double v0, double v1, double t) {
        double D = Math.max(1e-4, t1 - t0), a0 = Math.min(3.0, v0 * D / Math.max(1e-6, L)),
                a1 = Math.min(3.0, v1 * D / Math.max(1e-6, L));
        double u = Math.min(1.0, Math.max(0.0, (t - t0) / D));
        return L * ((u * u * u - 2 * u * u + u) * a0 + (-2 * u * u * u + 3 * u * u) + (u * u * u - u * u) * a1);
    }

    /** (start time, head) in time order: the head is the last one started. */
    public static Head way(double[] starts, Head[] heads) {
        return t -> {
            int k = 0;
            for (int i = 0; i < starts.length; ++i) {
                if (t >= starts[i]) {
                    k = i;
                }
            }
            return heads[k].at(t);
        };
    }

    /** The body: the last `length` blocks of the head's way, tail first; before t0 the head was not out yet. */
    public static List<V3> trail(Head head, double t, double length, double t0, double dt) {
        List<V3> pts = new ArrayList<>();
        V3 last = head.at(t);
        pts.add(last);
        double acc = 0, tau = t;
        int guard = 0;
        while (acc < length && tau - dt >= t0 && ++guard < 4000) {
            tau -= dt;
            V3 p = head.at(tau);
            acc += p.dist(last);
            pts.add(p);
            last = p;
        }
        java.util.Collections.reverse(pts);
        return pts;
    }

    // ---------------------------------------------------------------- the orbits

    public static V3 orbitPoint(int k, double phi) {
        double[] o = ORBITS[k];
        double r = o[1] * (1 + 0.05 * Math.sin(3 * phi + k));
        return v(r * Math.cos(phi), r * Math.sin(phi), o[0] + o[4] * Math.sin(2 * phi + k));
    }

    public static V3 orbitDir(int k, double phi) {
        return orbitPoint(k, phi + 1e-3).sub(orbitPoint(k, phi - 1e-3)).norm();
    }

    public static double orbitSpeed(int k) {
        return OMEGA * ORBITS[k][1];
    }

    /** Current k's place on its orbit at time t, the summon's own turn of the orbits added. */
    public static double slot(int k, double t, double phase) {
        return Math.toRadians(ORBITS[k][2] + ORBITS[k][3] / 2) + OMEGA * t + phase;
    }

    public static Head onOrbit(int k, double phase) {
        return t -> orbitPoint(k, slot(k, t, phase));
    }

    /** phi plus whole turns, in [lo, lo + 2 pi). */
    public static double unwrapFrom(double phi, double lo) {
        double d = (phi - lo) % TAU;
        return lo + (d < 0 ? d + TAU : d);
    }

    /** The way the orbits turn at p (counter-clockwise seen from above), level. */
    public static V3 az(V3 p) {
        return v(-p.y, p.x, 0).norm();
    }

    public static List<V3> orbitArc(int k, double a0, double a1, int n) {
        List<V3> out = new ArrayList<>();
        if (a1 <= a0 + 1e-3) {
            return out;
        }
        for (int i = 0; i <= n; ++i) {
            out.add(orbitPoint(k, a0 + (a1 - a0) * i / n));
        }
        return out;
    }

    /** The arc current k swims on along its orbit from its place at t until it is in the window, and where it turns off. */
    public static final class Swim {
        public final List<V3> arc;
        public final double phi;

        Swim(List<V3> arc, double phi) {
            this.arc = arc;
            this.phi = phi;
        }
    }

    public static Swim swimTo(int k, double t, double phase, double w0, double w1) {
        double phiS = slot(k, t, phase);
        double a = unwrapFrom(phiS, w0);
        double phiE = a <= w1 ? phiS : phiS + (w0 + TAU - a);
        return new Swim(orbitArc(k, phiS, phiE, 40), phiE);
    }

    /**
     * From p0 round the player the way the orbits turn, widening or narrowing and climbing to current k's place at
     * tArr, which it joins along its orbit (it never cuts through the player).
     */
    public static List<V3> spiralHome(V3 p0, int k, double tArr, double phase, double minTurn, int n) {
        double phi0 = Math.atan2(p0.y, p0.x), r0 = Math.hypot(p0.x, p0.y);
        double phi1 = unwrapFrom(slot(k, tArr, phase), phi0 + minTurn);
        V3 o = orbitPoint(k, phi1);
        double r1 = Math.hypot(o.x, o.y);
        List<V3> pts = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; ++i) {
            double u = (double) i / n, e = ease(u), phi = phi0 + (phi1 - phi0) * u, r = r0 + (r1 - r0) * e;
            pts.add(v(r * Math.cos(phi), r * Math.sin(phi), p0.z + (o.z - p0.z) * e));
        }
        pts.set(n, o);
        return pts;
    }

    /** The way home from p0 and when the head gets there (in t[0]), swimming at about speed. */
    public static List<V3> homeLeg(V3 p0, int k, double t0, double phase, double speed, double minTurn, double[] t) {
        double tArr = t0 + 1.0;
        for (int i = 0; i < 8; ++i) {
            tArr = t0 + length(spiralHome(p0, k, tArr, phase, minTurn, 80)) / speed;
        }
        t[0] = tArr;
        return spiralHome(p0, k, tArr, phase, minTurn, 80);
    }

    /** A head swimming home from p0 (leaving at t0 at speed v0) and on along its orbit once there. */
    public static Head home(V3 p0, int k, double t0, double phase, double v0, double speed, double minTurn, double[] tArr) {
        List<V3> pts = homeLeg(p0, k, t0, phase, speed, minTurn, tArr);
        return way(new double[] { -1e9, t0, tArr[0] },
                new Head[] { still(p0), leg(pts, t0, tArr[0], v0, orbitSpeed(k)), onOrbit(k, phase) });
    }

    // ---------------------------------------------------------------- out of the bucket (Water Serpents)

    /** Blocks/s: a current swimming out of the bucket to its place. */
    public static final double SWIM = 4.0;

    /**
     * From the bucket's mouth p0: out and up like a jet, then round the player the way the orbits turn, widening and
     * climbing to current k's place at tArr, which it joins along the orbit. Its turn in turn[0].
     */
    public static List<V3> spiralOut(int k, V3 p0, double tArr, double phase, double[] turn) {
        double phi0 = Math.atan2(p0.y, p0.x);
        double phi1 = slot(k, tArr, phase);
        while (phi1 < phi0 + 0.5) {
            phi1 += TAU;
        }
        while (phi1 > phi0 + 0.5 + TAU) {
            phi1 -= TAU;
        }
        if (turn != null) {
            turn[0] = phi1 - phi0;
        }
        return spiralOut(k, p0, phi1);
    }

    /** The same, joining the orbit at angle phi1 (unwrapped: its turn round the player is phi1 less p0's angle). */
    public static List<V3> spiralOut(int k, V3 p0, double phi1) {
        double phi0 = Math.atan2(p0.y, p0.x), r0 = Math.hypot(p0.x, p0.y);
        V3 o = orbitPoint(k, phi1);
        double r1 = Math.hypot(o.x, o.y), z1 = o.z;
        List<V3> pts = new ArrayList<>(81);
        for (int i = 0; i <= 80; ++i) {
            double u = i / 80.0, e = 1 - (1 - u) * (1 - u), phi = phi0 + (phi1 - phi0) * u * u, r = r0 + (r1 - r0) * e;
            double sn = Math.sin(Math.PI * u);
            pts.add(v(r * Math.cos(phi), r * Math.sin(phi), p0.z + (z1 - p0.z) * e + 0.25 * sn * sn));
        }
        return pts;
    }

    /**
     * Current k's way out of the bucket leaving at tk: the way, when it gets there (out[0]) and its turn (out[1]). Its
     * turn round the player is chosen at the first guess and kept while the arrival is worked out, and the way is
     * drawn for the arrival found: it ends where the current's place is then (2026-12-24 in game: the turn could flip
     * from a guess to the next, and the current arrived away from its place and jumped to it).
     */
    public static List<V3> swimOut(int k, V3 p0, double tk, double phase, double[] out) {
        double phi0 = Math.atan2(p0.y, p0.x), tArr = tk + 0.8;
        double turns = Math.floor((slot(k, tArr, phase) - phi0 - 0.5) / TAU);
        for (int pass = 0; pass < 3; ++pass) {
            for (int i = 0; i < 12; ++i) {
                tArr = tk + length(spiralOut(k, p0, slot(k, tArr, phase) - TAU * turns)) / SWIM;
            }
            if (slot(k, tArr, phase) - TAU * turns >= phi0 + 0.5) {
                break;
            }
            turns -= 1;          // it would turn back: once more round
        }
        double phi1 = slot(k, tArr, phase) - TAU * turns;
        out[0] = tArr;
        out[1] = phi1 - phi0;
        return spiralOut(k, p0, phi1);
    }

    // ---------------------------------------------------------------- the blows (Serpent Strike, Hydra Rush)

    /** The four blows: A from the side, B from above, C from the ground, D the whip (E06). */
    public static final String KINDS = "ABCD";
    /** Where on its orbit a current turns off (degrees, in the attack frame). */
    private static final double[][] WINDOWS = { { 165, 235 }, { 235, 300 }, { 250, 300 }, { 250, 345 } };
    /** Its speed as it hits. */
    private static final double[] HIT_SPEED = { 14.0, 15.0, 13.0, 16.0 };
    /** The body lengthens as it strikes; the whip most of all. */
    public static final double[] STRETCH = { 0.7, 0.6, 0.6, 1.2 };
    /** About how much longer than the straight line the way of each blow is (blocks; for the server). */
    private static final double[] EXTRA = { 0.6, 3.2, 2.2, 3.6 };

    public static int kindIndex(char kind) {
        return Math.max(0, KINDS.indexOf(kind));
    }

    /** A blow's shape in the attack frame (the target at -y): its way in, where it hits, along what, and its way out. */
    private static final class Shape {
        List<V3> pts, through;
        V3 hit, axis, lift, q;
    }

    /** The target: where its feet are (attack frame), and its size against a zombie's (w across, h up). */
    private record Target(V3 Zp, double w, double h) {
        V3 off(double x, double y, double z) {
            return Zp.add(x * w, y * w, z * h);
        }
    }

    private static Shape blowA(V3 o, V3 tan, Target T) {
        Shape s = new Shape();
        s.hit = T.off(-0.25, 0.0, 1.15);
        s.pts = bezier(o, o.add(tan, 0.9), T.off(-1.25, 0.25, 1.2), s.hit, 60);
        s.through = new ArrayList<>();
        for (int i = 0; i <= 8; ++i) {
            s.through.add(s.hit.add(0.55 * T.w * i / 8, 0, 0));
        }
        s.axis = V3.X;
        s.lift = v(0.5, -0.1, 0.8);
        s.q = v(0.72, -0.62, 2.0);
        return s;
    }

    private static Shape blowB(V3 o, V3 tan, Target T) {
        Shape s = new Shape();
        s.hit = T.off(0.0, 0.02, 2.03);
        V3 apex = T.off(-0.15, 0.9, 3.35);
        s.pts = polyline(bezier(o, o.add(tan, 0.5).add(0, -0.7, 0.7), apex.add(0, 0.25, -0.7), apex, 50),
                bezier(apex, apex.add(0, -0.45, 0.35), s.hit.add(0, 0, 1.1), s.hit, 40));
        s.through = bezier(s.hit, s.hit.add(0, -0.2, -0.05), T.off(0, -0.45, 1.95), T.off(0, -0.55, 1.6), 12);
        s.axis = v(0, -0.12, -1).norm();
        s.lift = v(0, -0.45, 0.9);
        s.q = v(-0.75, -0.6, 2.2);
        return s;
    }

    private static Shape blowC(V3 o, V3 tan, Target T) {
        Shape s = new Shape();
        V3 d = v(0.15, -0.15, 0.98).norm();
        s.hit = T.off(-0.36, 0.25, 1.22);
        V3 g0 = T.off(-0.7, 1.3, 0).add(0, 0, 0.07), g1 = T.off(-0.6, 0.75, 0).add(0, 0, 0.07);
        V3 run = g1.sub(g0).norm(), side = run.cross(V3.Z).norm();
        List<V3> skim = new ArrayList<>();
        for (int i = 0; i <= 12; ++i) {
            skim.add(g0.lerp(g1, i / 12.0).add(side, 0.05 * Math.sin(Math.PI * i / 6)));
        }
        s.pts = polyline(bezier(o, o.add(tan, 0.4).add(0, -0.6, -0.4), g0.add(run, -0.5).add(0, 0, 0.35), g0, 40), skim,
                bezier(g1, g1.add(run, 0.35), s.hit.add(d, -0.6), s.hit, 30));
        s.through = bezier(s.hit, s.hit.add(d, 0.35), T.off(-0.36, 0.1, 2.0), T.off(-0.22, -0.05, 2.55), 14);
        s.axis = d;
        s.lift = v(0.0, 0.3, 0.5);
        s.q = v(-0.78, -0.55, 2.15);
        return s;
    }

    private static Shape blowD(V3 o, V3 tan, Target T) {
        Shape s = new Shape();
        V3 d = v(-0.8, 0.6, -0.08).norm();
        s.hit = T.off(-0.02, -0.14, 1.2);
        List<V3> base = spline(List.of(o, o.add(tan, 0.5).add(0, 0, 0.25), T.off(0.95, 0.75, 2.3), T.off(1.35, -0.35, 2.15),
                T.off(1.05, -0.95, 1.6), s.hit.add(d, -0.55), s.hit), 20);
        s.pts = waveZ(base, 0.16, 1.6, 0.25, 0.8);
        s.through = new ArrayList<>();
        for (int i = 0; i <= 8; ++i) {
            s.through.add(s.hit.add(d, 0.55 * T.w * i / 8));
        }
        s.axis = d;
        s.lift = v(-0.3, 0.3, 0.8);
        s.q = v(-0.8, -0.5, 2.0);
        return s;
    }

    private static Shape shape(int kind, V3 o, V3 tan, Target T) {
        return switch (kind) {
            case 1 -> blowB(o, tan, T);
            case 2 -> blowC(o, tan, T);
            case 3 -> blowD(o, tan, T);
            default -> blowA(o, tan, T);
        };
    }

    private static List<V3> turn(List<V3> pts, double psi) {
        List<V3> out = new ArrayList<>(pts.size());
        for (V3 p : pts) {
            out.add(p.rotZ(psi));
        }
        return out;
    }

    /** The attack frame: turned by psi, a target dist away (level) and dz up, its size against a zombie's. */
    public record Aim(double psi, double dist, double dz, double w, double h) {

        /** From the player's feet to the target's feet (the sheets' frame), and the target's size. */
        public static Aim of(V3 toTarget, double width, double height) {
            double dist = Math.max(0.6, Math.hypot(toTarget.x, toTarget.y));
            double psi = Math.atan2(toTarget.y, toTarget.x) + Math.PI / 2;
            return new Aim(psi, dist, toTarget.z, Math.max(0.6, Math.min(2.5, width / 0.6)),
                    Math.max(0.35, Math.min(2.5, height / 1.95)));
        }

        /** The average speed of the heads towards a target this far, and the speed scale of the hits. */
        double speed() {
            return blowSpeed(dist);
        }

        /** The window of a blow (radians, from +x in the sheets' frame round the player). */
        double w0(int kind) {
            return Math.toRadians(WINDOWS[kind][0]) + psi;
        }

        double w1(int kind) {
            return Math.toRadians(WINDOWS[kind][1]) + psi;
        }
    }

    /** One current's blow: its head, its times, where it hits and along what, the spray it throws (C). */
    public static final class Blow {
        public int k, kind;
        public Head head;
        public double dep, hit, out, back, arr;
        public V3 at, axis;
        /** Blow C skimming the ground: {t, x, y, z, vx, vy, vz, r}. */
        public final List<double[]> spray = new ArrayList<>();
        /** Where the head is when it hits (the target's feet then, in the sheets' frame). */
        public V3 feet;
    }

    private static List<V3> wayIn(int k, int kind, double tDep, double phase, Aim aim, Shape[] shapeOut) {
        Swim sw = swimTo(k, tDep, phase, aim.w0(kind), aim.w1(kind));
        V3 o = orbitPoint(k, sw.phi), tan = orbitDir(k, sw.phi);
        Target T = new Target(v(0, -aim.dist, aim.dz), aim.w, aim.h);
        Shape s = shape(kind, o.rotZ(-aim.psi), tan.rotZ(-aim.psi), T);
        if (shapeOut != null) {
            shapeOut[0] = s;
        }
        return polyline(sw.arc, turn(s.pts, aim.psi));
    }

    /**
     * Current k's way to strike the target with blow `kind`, hitting at tHit, and back to its place; it leaves when
     * its way at the average speed gets it there then, at once if that is past or nearly (now: the key was just
     * pressed, it must be seen leaving).
     */
    public static Blow blow(int k, int kind, double phase, Aim aim, double tHit, double now, long seed) {
        double vAvg = aim.speed(), v1 = HIT_SPEED[kind] * Math.max(1.0, vAvg / 9.0);
        double tDep = tHit - 0.6;
        for (int i = 0; i < 10; ++i) {
            tDep = tHit - length(wayIn(k, kind, tDep, phase, aim, null)) / vAvg;
        }
        if (tDep < now + WAIT) {
            tDep = Math.min(now, tHit - 0.08);
        }
        Shape[] sh = new Shape[1];
        List<V3> pts = wayIn(k, kind, tDep, phase, aim, sh);
        Shape s = sh[0];
        List<V3> through = turn(s.through, aim.psi);
        double tOut = tHit + length(through) / (0.85 * v1);
        V3 E = through.get(through.size() - 1), q = s.q.rotZ(aim.psi);
        List<V3> back = bezier(E, E.add(s.lift.rotZ(aim.psi)), q.add(az(q), -0.9), q, 60);
        double tQ = tOut + length(back) / 8.0;
        double[] tArr = new double[1];
        List<V3> home = homeLeg(q, k, tQ, phase, 6.0, 0.3, tArr);
        Blow b = new Blow();
        b.k = k;
        b.kind = kind;
        b.dep = tDep;
        b.hit = tHit;
        b.out = tOut;
        b.back = tQ;
        b.arr = tArr[0];
        b.at = s.hit.rotZ(aim.psi);
        b.axis = s.axis.rotZ(aim.psi);
        b.feet = v(0, -aim.dist, aim.dz).rotZ(aim.psi);
        b.head = way(new double[] { -1e9, tDep, tHit, tOut, tQ, tArr[0] },
                new Head[] { onOrbit(k, phase), leg(pts, tDep, tHit, orbitSpeed(k), v1),
                        leg(through, tHit, tOut, v1, 0.7 * v1), leg(back, tOut, tQ, 0.7 * v1, 6.0),
                        leg(home, tQ, tArr[0], 6.0, orbitSpeed(k)), onOrbit(k, phase) });
        if (kind == 2) {
            Random rnd = new Random(seed);
            for (double t = tDep; t < tHit; t += 0.02) {
                V3 p = b.head.at(t);
                if (p.z - b.feet.z < 0.16) {
                    b.spray.add(new double[] { t, p.x, p.y, p.z + 0.03, rnd.nextDouble() * 1.8 - 0.9,
                            rnd.nextDouble() * 1.8 - 0.9, 1.4 + 1.2 * rnd.nextDouble(), 0.010 + 0.007 * rnd.nextDouble() });
                }
            }
        }
        return b;
    }

    /** How far current k swims along its orbit before blow `kind` can leave it (the cheapest current strikes). */
    public static double swimCost(int k, int kind, double t, double phase, Aim aim) {
        return length(swimTo(k, t, phase, aim.w0(kind), aim.w1(kind)).arc);
    }

    // ---------------------------------------------------------------- for the server: when the blows hit

    /**
     * The average speed of a blow's head (blocks/s) towards a target dist away: quick from the key (about 0.3 s to hit
     * at 3 blocks, under 0.9 s at 16; 2026-12-24 in game: the first speeds, 0.6 to 1.3 s, felt slow to set off).
     */
    public static double blowSpeed(double dist) {
        return 14.0 + 0.8 * Math.max(0, dist - 3);
    }

    /** A blow that would wait less than this on its orbit leaves at once (a little slower). */
    private static final double WAIT = 0.25;

    /** Seconds from the key to the hit of a blow of `kind` at a target dist away (the client's heads keep to it). */
    public static double strikeSeconds(int kind, double dist) {
        return (dist + EXTRA[kind] + 0.8) / blowSpeed(dist);
    }

    /** Ticks from the key to the first blow of Hydra Rush (the others follow every gap ticks). */
    public static int rushFirstTicks(double dist) {
        return Math.max(5, (int) Math.round(20 * (dist + 2.4 + 0.8) / blowSpeed(dist)));
    }

    public static int strikeTicks(int kind, double dist) {
        return Math.max(5, (int) Math.round(20 * strikeSeconds(kind, dist)));
    }

}
