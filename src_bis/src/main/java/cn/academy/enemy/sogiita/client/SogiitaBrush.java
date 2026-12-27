package cn.academy.enemy.sogiita.client;

import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import cn.academy.enemy.sogiita.client.SogiitaPaint.Path;
import cn.academy.enemy.sogiita.client.SogiitaPaint.Way;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Curve;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Dust;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Stones;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Thing;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;

import static cn.academy.enemy.sogiita.client.SogiitaSmoke.UP;
import static cn.academy.enemy.sogiita.client.SogiitaSmoke.clamp;
import static cn.academy.enemy.sogiita.client.SogiitaSmoke.smooth;

/**
 * The strokes of the brush that say what Sogiita Gunha is about to do, the air his blows cut, and what they throw off the ground
 * (client only), as the approved clips draw them (tools/sogiita/animatic.py and animatic2.py). A stroke runs: its head, then its
 * tail, that wipes it out.
 */
final class SogiitaBrush {

    private SogiitaBrush() {}

    /** The brush has the colour of the blow to come (in the order of SogiitaSmoke.SMOKE); the charge's red. */
    static final double[][] INK = { { 214, 48, 70 }, { 244, 222, 66 }, { 52, 196, 104 }, { 70, 104, 206 }, { 240, 150, 196 }, { 136, 70, 170 } };
    static final double[] CHARGE = { 196, 35, 70 }, WHITE = { 252, 252, 252 };
    static final double[] EARTH = { 112, 92, 70 }, DARK_STONE = { 66, 58, 66 }, STONE = { 124, 121, 118 };

    /** A place and the way he faces there. The clips' space: x to his left, y behind him, z up. */
    record Place(Vec3d at, Vec3d left, Vec3d front) {

        static Place of(Vec3d at, double yaw) {
            double a = Math.toRadians(yaw), c = Math.cos(a), s = Math.sin(a);
            return new Place(at, new Vec3d(c, 0, s), new Vec3d(-s, 0, c));
        }

        /** front: only its way on the ground counts. */
        static Place facing(Vec3d at, Vec3d front) {
            Vec3d f = new Vec3d(front.x, 0, front.z).normalize();
            return new Place(at, new Vec3d(f.z, 0, -f.x), f);
        }

        Vec3d way(double x, double y, double z) {
            return new Vec3d(left.x * x - front.x * y, z, left.z * x - front.z * y);
        }

        Vec3d point(double x, double y, double z) {
            return at.add(way(x, y, z));
        }

    }

    // ---------------------------------------------------------------- strokes

    private static final int POINTS = 90;

    /** A path that winds around a point (what it is counted from): angles in degrees, 0 in front of him, 90 on his left; its radius, its height. */
    static Way helix(Place p, double a0, double turn, DoubleUnaryOperator r, DoubleUnaryOperator h) {
        double[] q = new double[3 * POINTS], w = new double[3 * POINTS];
        for (int i = 0; i < POINTS; ++i) {
            double t = i / (POINTS - 1.0), a = Math.toRadians(a0 + turn * t), x = Math.sin(a) * r.applyAsDouble(t), z = Math.cos(a) * r.applyAsDouble(t);
            q[3 * i] = p.left.x * x + p.front.x * z;
            q[3 * i + 1] = h.applyAsDouble(t);
            q[3 * i + 2] = p.left.z * x + p.front.z * z;
        }
        for (int i = 0; i < POINTS; ++i) {   // across: up along the wall it is painted on
            int b = 3 * Math.max(0, i - 1), c = 3 * Math.min(POINTS - 1, i + 1);
            double a = Math.toRadians(a0 + turn * i / (POINTS - 1.0));
            Vec3d out = p.left.multiply(Math.sin(a)).add(p.front.multiply(Math.cos(a)));
            Vec3d v = out.crossProduct(new Vec3d(q[c] - q[b], q[c + 1] - q[b + 1], q[c + 2] - q[b + 2])).normalize();
            w[3 * i] = v.x;
            w[3 * i + 1] = v.y;
            w[3 * i + 2] = v.z;
        }
        return new Way(q, w);
    }

    /** Thicker a moment after its tail, thin at its head. */
    private static double swell(double u) {
        return .75 + .45 * Math.sin(Math.PI * Math.min(1, 1.15 * u)) - .35 * u;
    }

    private static double runs(double x, double length) {
        double k = 1 - clamp(x / length);
        return 1 - k * k;
    }

    /** A stroke that winds around him, the colour of the blow to come. */
    static final class Coil implements Thing {

        private final Supplier<Vec3d> around;
        private final Way way;
        private final double t0, width, length, stay, gone;
        private final int color;

        /** length, stay, gone: seconds: what its head takes, what it stays once it has started, what its tail takes. */
        Coil(Supplier<Vec3d> around, Way way, int color, double t0, double width, double length, double stay, double gone) {
            this.around = around;
            this.way = way;
            this.color = color;
            this.t0 = t0;
            this.width = width;
            this.length = length;
            this.stay = stay;
            this.gone = gone;
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            double x = now - t0;
            if (x > 0) {
                p.stroke(way, around.get(), u -> width * swell(u), INK[color], 1, runs(x, length), smooth((x - stay) / gone), 1, false);
            }
            return x < stay + gone;
        }

    }

    /** The air his arm cuts, white: arcs around a point of his space. */
    static final class Arc implements Thing {

        private final Supplier<Place> him;
        private final double x, y, z, t0, a0, a1, r, width;
        private final int u, v;
        private final boolean flat;

        static final int ABOVE = 0, UNDER = 1, AHEAD = 2, RIGHT = 3, LEFT = 4;

        private static Vec3d way(Place p, int w) {
            return switch (w) {
                case ABOVE -> UP;
                case UNDER -> new Vec3d(0, -1, 0);
                case AHEAD -> p.front;
                case RIGHT -> p.left.multiply(-1);
                default -> p.left;
            };
        }

        /** u, v: where 0 and 90 degrees are; flat: a stroke painted on a wall around him, not turned to the eye. */
        Arc(Supplier<Place> him, double x, double y, double z, int u, int v, double a0, double a1, double r, double width, double t0, boolean flat) {
            this.him = him;
            this.x = x;
            this.y = y;
            this.z = z;
            this.u = u;
            this.v = v;
            this.a0 = Math.toRadians(a0);
            this.a1 = Math.toRadians(a1);
            this.r = r;
            this.width = width;
            this.t0 = t0;
            this.flat = flat;
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            double x = now - t0;
            if (x > 0) {
                Place h = him.get();
                Vec3d c = h.point(this.x, y, z), e = way(h, u), f = way(h, v), w = e.crossProduct(f);
                for (int k = 0; k < 2; ++k) {
                    double q = r + (flat ? .16 : .17) * k, side = flat ? -.05 + .16 * k : -.08 + .18 * k, wide = width / (flat ? 1 + k : 1 + .8 * k);
                    Path path = t -> {
                        double b = a0 + (a1 - a0) * t;
                        return c.add(e.multiply(Math.cos(b) * q)).add(f.multiply(Math.sin(b) * q)).add(w.multiply(side));
                    };
                    Way l = p.facing(path, 44);
                    if (flat) {
                        for (int i = 0; i < l.across().length; ++i) {
                            l.across()[i] = i % 3 == 1 ? 1 : 0;
                        }
                    }
                    p.stroke(l, Vec3d.ZERO, t -> wide * (1 - .4 * t), WHITE, k, runs(x, .13), smooth((x - .05) / .24), .96, false);
                }
            }
            return x < .29;
        }

    }

    /** The air, white, wound around his arm as the blow leaves: fist: where it is then, in his space; way: where it goes. */
    static final class ArmStrokes implements Thing {

        private final Supplier<Place> him;
        private final Vec3d fist, d;
        private final double t0, length, r0;

        ArmStrokes(Supplier<Place> him, Vec3d fist, Vec3d d, double t0, double length, double r0) {
            this.him = him;
            this.fist = fist;
            this.d = d;
            this.t0 = t0;
            this.length = length;
            this.r0 = r0;
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            Place h = him.get();
            Vec3d f = h.point(fist.x, fist.y, fist.z), w = h.way(d.x, d.y, d.z).normalize();
            Vec3d u = w.crossProduct(Math.abs(w.y) < .9 ? UP : new Vec3d(1, 0, 0)).normalize(), v = u.crossProduct(w);
            for (int k = 0; k < 3; ++k) {
                double x = now - t0 - .018 * k, r = r0 + .10 * k;
                if (x <= 0 || x >= length + .14) {
                    continue;
                }
                int n = k;
                Way way = p.facing(t -> {
                    double b = -.6 + 3.5 * t + 1.9 * n;
                    return f.add(u.multiply(Math.cos(b) * r)).add(v.multiply(Math.sin(b) * r)).add(w.multiply(-.22 + .30 * 3.5 * t + .16 * n));
                }, 40);
                p.stroke(way, Vec3d.ZERO, t -> .16 * (1 - .6 * t), WHITE, k, runs(x, length), smooth((x - .05) / (length + .06)), .96, false);
            }
            return now < t0 + length + .18;
        }

    }

    /** The air behind him when he rushes: a few white lines, as long as what he has just crossed. */
    static final class SpeedLines implements Thing {

        private final Supplier<Place> him;
        private final BooleanSupplier on;
        private final double t0, length, width;
        private final double[][] spots;
        private final List<Vec3d> been = new ArrayList<>();
        private final List<Double> when = new ArrayList<>();
        private double end = Double.NaN;

        /** on: he still rushes; spots: from where in his space they come (x, y, z), how long each is, a part of length (blocks a second x a twentieth). */
        SpeedLines(Supplier<Place> him, BooleanSupplier on, double t0, double length, double width, double[][] spots) {
            this.him = him;
            this.on = on;
            this.t0 = t0;
            this.length = length;
            this.width = width;
            this.spots = spots;
        }

        private Vec3d place(double t) {
            int i = when.size() - 1;
            while (i > 0 && when.get(i - 1) > t) {
                --i;
            }
            if (i == 0) {
                return been.get(0);
            }
            double a = when.get(i - 1), b = when.get(i);
            return been.get(i - 1).lerp(been.get(i), clamp((t - a) / Math.max(1e-6, b - a)));
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            Place h = him.get();
            boolean goes = Double.isNaN(end) && on.getAsBoolean();
            if (goes) {
                been.add(h.at);
                when.add(now);
            } else if (Double.isNaN(end)) {
                end = when.isEmpty() ? now : when.get(when.size() - 1);
            }
            if (when.isEmpty() || now <= t0) {
                return goes;
            }
            double b = goes ? now : end, wiped = goes ? 0 : smooth((now - end) / .16);
            for (int k = 0; k < spots.length; ++k) {
                double[] s = spots[k];
                double a = Math.max(Math.max(t0, when.get(0)), b - s[3] * length / 20);
                double from = a + (b - a) * wiped;
                if (b - from < .02) {
                    continue;
                }
                Vec3d o = h.way(s[0], s[1], s[2]);
                p.stroke(p.facing(t -> place(from + (b - from) * t).add(o), 24), Vec3d.ZERO, t -> width * (.25 + .9 * t), WHITE, k, 1, 0, .80, false);
            }
            return goes || now < end + .16;
        }

    }

    /** The five painted ribbons that turn at his feet before the wall comes out (E02 2m51s). */
    static final class Ribbons implements Thing {

        private static final int[] ORDER = { SogiitaSmoke.PINK, SogiitaSmoke.GREEN, SogiitaSmoke.YELLOW, SogiitaSmoke.BLUE, SogiitaSmoke.RED };

        private final Supplier<Place> him;
        private final double t0, t1;

        Ribbons(Supplier<Place> him, double t0, double t1) {
            this.him = him;
            this.t0 = t0;
            this.t1 = t1;
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            Place h = him.get();
            for (int k = 0; k < 5; ++k) {
                double y = now - t0 - .025 * k, rise = smooth((y - .1) / .3);
                if (y > 0) {
                    p.stroke(helix(h, 72 * k + 210 * y, 190, u -> 1.15 + .45 * u, u -> .08 + 1.1 * Math.pow(u, 2.2) * rise), h.at,
                            u -> .32 * Math.pow(1 - u, .75) + .04, INK[ORDER[k]], k, runs(y, .30), smooth((now - t1 - .05 * k) / .35), 1, false);
                }
            }
            return now < t1 + .6;
        }

    }

    // ---------------------------------------------------------------- what is thrown off the ground

    /** The dust of the foot he stamps, or of a jump. */
    static void stamp(Dust dust, long seed, Vec3d at, double t0, int n, double least, double most, double speed) {
        Rand r = new Rand(seed);
        double a0 = r.next();
        for (int i = 0; i < n; ++i) {
            double a = 2 * Math.PI * i / n + a0, q = r.uniform(.6, 1), c = Math.cos(a), s = Math.sin(a);
            dust.add(t0 + r.uniform(0, .03), at.add(.2 * c, .08, .2 * s), new Vec3d(speed * q * c, .15, speed * q * s), r.uniform(least, most), .75, .75, .8, 4, .12);
        }
    }

    /** The dust the smoke raises under it, as it passes: side: how far on each side, at its beginning, then more and more. */
    static void alongGround(Dust dust, long seed, double t0, Curve axis, int n, double quick, double side, double more, double least, double most) {
        Rand r = new Rand(seed);
        for (int i = 0; i < n; ++i) {
            double t = r.next(), w = r.gauss() * (side + more * t);
            Vec3d c = axis.at(t), d = axis.at(Math.min(1, t + .02)).subtract(axis.at(Math.max(0, t - .02))).multiply(1, 0, 1).normalize(), s = UP.crossProduct(d);
            double g = dust.floor.at(c.x, c.z);
            if (Double.isNaN(g) || c.y - g > 3) {
                continue;   // (nothing to raise so far under it)
            }
            dust.add(t0 - Math.log(1 - .97 * t) / quick, new Vec3d(c.x + s.x * w * .6, g + .18 + .30 * Math.pow(r.next(), 2), c.z + s.z * w * .6),
                    s.multiply(Math.signum(w) * r.uniform(.3, 1.3)).add(d.multiply(r.uniform(.4, 1.6))), r.uniform(least, most), r.uniform(1, 1.6), r.uniform(.55, .80), .55, 3.2, .16);
        }
    }

    /** What a blow on the ground throws all around. least: the slowest of its dust, a part of speed (high: the middle clears). */
    record Burst(int n, double speed, double small, double wide, double least, int rocks, double slow, double fast, double low, double high, double big) {

        Burst(int n, double speed, int rocks) {
            this(n, speed, .28, .55, .45, rocks, 1.2, 4.2, 3, 7, .13);
        }

        void out(Dust dust, Stones stones, Vec3d at, double t0, long seed) {
            Rand r = new Rand(seed);
            double a0 = r.next();
            for (int i = 0; i < n; ++i) {
                double a = 2 * Math.PI * i / n + a0, q = r.uniform(least, 1), c = Math.cos(a), s = Math.sin(a);
                dust.add(t0 + r.uniform(0, .04), at.add(.3 * c, .12, .3 * s), new Vec3d(speed * q * c, r.uniform(.1, .9), speed * q * s), r.uniform(small, wide),
                        r.uniform(.8, 1.4), .72, .8, 3.2, .18);
            }
            for (int i = 0; i < rocks; ++i) {
                double a = r.uniform(0, 2 * Math.PI), q = r.uniform(slow, fast), c = Math.cos(a), s = Math.sin(a);
                stones.add(t0, at.add(.25 * c, .08, .25 * s), new Vec3d(q * c, r.uniform(low, high), q * s), r.uniform(.04, big) * r.uniform(.6, 1), .5);
            }
        }

    }

    /** 1, then the round end of a cloud. */
    static double rounded(double t, double at, double w, double least) {
        return t < at ? 1 : Math.sqrt(Math.max(least, 1 - MathHelper.square((t - at) / w)));
    }

    static double rounded(double t) {
        return rounded(t, .80, .235, .10);
    }

}
