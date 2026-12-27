package cn.academy.enemy.sogiita.client;

import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;

/**
 * What Sogiita Gunha's blows leave (client only), as the approved clips move it (tools/sogiita/living.py): the drawn smoke of a
 * blow (Cloud), of his second breath's wall (Column), of what he strikes on the ground (Ring), of his way (Trail); the ground's
 * dust and stones. Each thing is made once, then says what it is at any time (seconds of SogiitaBody.clock).
 */
final class SogiitaSmoke {

    private SogiitaSmoke() {}

    interface Thing {
        /** False once it is over. */
        boolean draw(SogiitaPaint p, double now);
    }

    interface Curve {
        Vec3d at(double t);
    }

    static final Vec3d UP = new Vec3d(0, 1, 0);

    static double smooth(double x) {
        return SogiitaBody.smooth(x);
    }

    static double clamp(double x) {
        return MathHelper.clamp(x, 0, 1);
    }

    /** 0 to 1, quick then slower and slower (what the air does to something thrown). */
    static double out(double t, double k) {
        return t <= 0 ? 0 : 1 - Math.exp(-k * t);
    }

    // ---------------------------------------------------------------- the ground

    /** The ground around a place, each of its columns looked at once. */
    static final class Floor {

        final double y;
        private final Long2DoubleOpenHashMap seen = new Long2DoubleOpenHashMap();

        /** y: the height it is looked for from. */
        Floor(double y) {
            this.y = y;
        }

        /** The top of the ground under a place, NaN if there is none near. */
        double at(double x, double z) {
            int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
            long k = BlockPos.asLong(bx, 0, bz);
            if (!seen.containsKey(k)) {
                seen.put(k, SogiitaPaint.ground.at(bx + .5, y, bz + .5));
            }
            return seen.get(k);
        }

        /** The same without its steps: a slope from a column to the next. */
        double slope(double x, double z) {
            double u = x - .5, v = z - .5, bx = Math.floor(u), bz = Math.floor(v), h = 0;
            for (int i = 0; i < 4; ++i) {
                double q = at(bx + (i & 1) + .5, bz + (i >> 1) + .5), w = ((i & 1) == 0 ? 1 - (u - bx) : u - bx) * ((i >> 1) == 0 ? 1 - (v - bz) : v - bz);
                h += w * (Double.isNaN(q) ? y : q);
            }
            return h;
        }

        /** The height of something h high at least above the ground. */
        double rest(double x, double y, double z, double h) {
            double g = at(x, z);
            return Double.isNaN(g) ? y : Math.max(y, g + h);
        }

    }

    /** What a lobe leaves under its middle when it lies on the ground, for half its width. */
    private static final double LIES = .84;

    // ---------------------------------------------------------------- the tones

    /** What the episodes show (SOGIITA_GUNHA.md, R.1): the light tone, the tone of the creases. In the order of SogiitaEffects. */
    static final double[][] SMOKE = {
            { 240, 132, 140, 200, 74, 90 }, { 251, 250, 144, 212, 209, 83 }, { 119, 237, 162, 80, 186, 106 },
            { 150, 181, 235, 73, 96, 165 }, { 246, 199, 225, 203, 138, 176 }, { 204, 176, 227, 126, 96, 156 } };
    static final int RED = 0, YELLOW = 1, GREEN = 2, BLUE = 3, PINK = 4, VIOLET = 5;
    private static final double[] PLUM = { 152, 88, 166, 108, 50, 120 }, MAGENTA = { 224, 104, 164, 170, 52, 110 };
    private static final double[] DEEP = { 40, 20, 50 };

    interface Tones {
        /** The light tone and the tone of the creases; t: from him (0) to its end (1), out: from its axis to its rim, near: how much it faces the eye (-1 to 1). */
        double[] at(double t, double out, double near);
    }

    private static double[] mix(double[] a, double[] b, double k) {
        double[] c = new double[a.length];
        for (int i = 0; i < c.length; ++i) {
            c[i] = a[i] + (b[i] - a[i]) * k;
        }
        return c;
    }

    /** Pale in the middle, its dark tone at the rim, on the far side and near him. */
    private static double[] shaded(double[] c, double light, double dark) {
        double[] q = new double[6];
        for (int i = 0; i < 3; ++i) {
            q[i] = c[i] + (c[3 + i] - c[i]) * light;
            q[3 + i] = c[3 + i] + (DEEP[i] - c[3 + i]) * dark;
        }
        return q;
    }

    /** The tones of a blow of a colour. The violet one is the anime's (E01 17m40s): lilac, plum at the rim and behind, magenta near him. */
    static Tones tones(int color) {
        double[] c = SMOKE[color];
        if (color == VIOLET) {
            return (t, out, near) -> mix(mix(c, PLUM, Math.min(1, .80 * smooth((out - .45) / .5) + .45 * smooth(-near))), MAGENTA, .9 * smooth((.34 - t) / .22));
        }
        return (t, out, near) -> {
            double k = Math.min(1, .44 * smooth((out - .45) / .5) + .2475 * smooth(-near) + .55 * smooth((.30 - t) / .22));
            return shaded(c, .75 * k, .22 * k);
        };
    }

    /** The tones of a column of the wall. */
    static Tones columnTones(int color) {
        double[] c = SMOKE[color];
        return (t, out, near) -> {
            double k = Math.min(1, .60 * smooth((out - .5) / .5) + .40 * smooth(-near) + .20 * (1 - t));
            return shaded(c, .40 * k, .16 * k);
        };
    }

    // ---------------------------------------------------------------- the lobes

    /** What a lobe keeps all its life: where it is on its cloud (a: NaN in its heart), its size, its picture, its turn, how it breathes. */
    private static final class Lobe {

        final double t, a, k, turn, spin, w, ph, rnd;
        final int look;
        final boolean flip;

        Lobe(Rand r, double t, double a, double k) {
            this.t = t;
            this.a = a;
            this.k = k;
            turn = r.uniform(-16, 16);
            spin = r.uniform(-16, 16);
            look = r.below(4);
            flip = r.next() < .5;
            w = r.uniform(.94, 1.06);
            ph = r.uniform(0, 6.28);
            rnd = r.next();
        }

    }

    private static final double SPIRAL = 2.39996;

    /** The skin of a cloud around its axis: the way out of it at an angle, and the axis' own way. */
    private static Vec3d outwards(Curve axis, double t, double a) {
        Vec3d w = axis.at(Math.min(1, t + .02)).subtract(axis.at(Math.max(0, t - .02))).normalize();
        Vec3d u = w.crossProduct(Math.abs(w.y) < .9 ? new Vec3d(.3, 1, -.1) : new Vec3d(1, 0, 0)).normalize(), v = w.crossProduct(u);
        return u.multiply(Math.cos(a)).add(v.multiply(Math.sin(a)));
    }

    /** The drawn smoke of a blow: it bursts out in one block, slows down, then its lobes shrink and come apart. */
    static final class Cloud implements Thing {

        private final Curve axis;
        private final DoubleUnaryOperator radius;
        private final Tones tones;
        private final Lobe[] lobes;
        private final double t0;
        /** How quick it opens; how long it holds, and its end after its beginning; how long a lobe takes to go. */
        double quick = 9, hold = .62, late = .55, gone = .45;
        /** How it goes up; how wide it is when it comes out (a part of its width). */
        double rise = .22, first = .22;
        /** How far its lobes are thrown as they go; how much sooner those before the eye go (seconds). */
        double burst, opens;
        /** What it lies on, not cut by it, or null. */
        Floor floor;

        /** axis, radius: functions of 0 to 1, the cloud once it has opened. */
        Cloud(long seed, double t0, Curve axis, DoubleUnaryOperator radius, int n, Tones tones) {
            this(seed, t0, axis, radius, n, tones, .52, .42);
        }

        Cloud(long seed, double t0, Curve axis, DoubleUnaryOperator radius, int n, Tones tones, double least, double more) {
            Rand r = new Rand(seed);
            this.t0 = t0;
            this.axis = axis;
            this.radius = radius;
            this.tones = tones;
            int m = Math.max(5, n / 5);
            lobes = new Lobe[m + n];
            for (int i = 0; i < m; ++i) {   // its heart, that nobody must see first when it opens
                lobes[i] = new Lobe(r, (i + .5) / m, Double.NaN, .92);
            }
            for (int i = 0; i < n; ++i) {
                lobes[m + i] = new Lobe(r, (i + r.next()) / n, SPIRAL * i + r.uniform(-.4, .4), least + more * Math.pow(r.next(), 1.6));
            }
        }

        Cloud lasts(double hold, double late, double gone) {
            this.hold = hold;
            this.late = late;
            this.gone = gone;
            return this;
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            if (now <= t0) {
                return true;
            }
            for (Lobe q : lobes) {
                double x = now - t0 - (first < .5 ? .03 * q.rnd : 0);
                if (x <= 0) {
                    continue;
                }
                boolean heart = Double.isNaN(q.a);
                double t = q.t * out(x, quick), R = radius.applyAsDouble(q.t) * (first + (1 - first) * out(x, 7)) * (1 + .05 * x);
                double die = t0 + hold + late * q.t + (heart ? -.12 : .24 * q.rnd);
                Vec3d c = axis.at(t).add(0, rise * Math.max(0, x - .25), 0), eye = p.eye.subtract(c).normalize();
                if (heart) {
                    double d = clamp((now - die + opens) / gone);
                    if (d < 1) {
                        c = c.subtract(eye.multiply(R * .25));
                        p.lobe(c.x, c.y, c.z, R * q.k * (1 - Math.pow(d, 1.5)) * q.w, tones.at(q.t, .7, -1), q.turn + .4 * q.spin * x, q.look, q.flip);
                    }
                    continue;
                }
                Vec3d n = outwards(axis, t, q.a);
                double near = n.dotProduct(eye), d = clamp((now - die + opens * Math.max(0, near)) / gone);
                if (d >= 1) {
                    continue;
                }
                double shrink = 1 - Math.pow(d, 1.5), s = R * q.k * (1 + .10 * near) * (1 + .035 * Math.sin(4.4 * x + q.ph));
                c = c.add(n.multiply((R - .55 * s) * (1 + (.40 + burst) * out(d, 3) / out(1, 3)) + .10 * d));
                double y = floor == null ? c.y : floor.rest(c.x, c.y, c.z, LIES * s * shrink);
                p.lobe(c.x, y, c.z, s * shrink * q.w, tones.at(q.t, 1 - Math.abs(near), near), q.turn + q.spin * x, q.look, q.flip);
            }
            return now < t0 + hold + late + .24 + gone;
        }

    }

    /** A column of the wall: it shoots up, its lobes keep climbing, then it goes out from its foot. */
    static final class Column implements Thing {

        private final Curve axis;
        private final double t0, t1, wide, climb = .34, quick = 6;
        private final Tones tones;
        private final DoubleUnaryOperator shape;
        private final Lobe[] lobes, foot;
        private final Vec3d[] feet;
        private final Vec3d left, front;

        /** axis: from its foot (0) to its top (1); wide: its radius; shape: along it; left, front: his, its foot spreads along them. */
        Column(long seed, double t0, double t1, Curve axis, double wide, Tones tones, int n, DoubleUnaryOperator shape, Vec3d left, Vec3d front) {
            Rand r = new Rand(seed);
            this.t0 = t0;
            this.t1 = t1;
            this.axis = axis;
            this.wide = wide;
            this.tones = tones;
            this.shape = shape;
            this.left = left;
            this.front = front;
            lobes = new Lobe[7 + n];
            for (int i = 0; i < 7; ++i) {
                lobes[i] = new Lobe(r, (i + .5) / 7, Double.NaN, .90);
            }
            for (int i = 0; i < n; ++i) {
                lobes[7 + i] = new Lobe(r, (i + r.next()) / n, SPIRAL * i + r.uniform(-.4, .4), .52 + .42 * Math.pow(r.next(), 1.6));
            }
            foot = new Lobe[9];
            feet = new Vec3d[foot.length];
            for (int i = 0; i < foot.length; ++i) {
                feet[i] = new Vec3d(r.uniform(-1, 1), r.uniform(.05, 1.3), 1 + .5 * r.next());
                foot[i] = new Lobe(r, 0, 0, r.uniform(.42, .62));
            }
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            double x = now - t0;
            if (x <= 0) {
                return true;
            }
            double up = out(x, quick) * (1 + .05 * Math.sin(Math.min(1, x / .9) * Math.PI));
            for (Lobe q : lobes) {
                double s = (q.t + climb * x) % 1;
                if (s < (now - t1) * climb) {
                    continue;   // it would have come out after the end
                }
                double d = clamp((now - t1 - .85 * s - .25 * q.rnd) / .50), live = smooth(s / .07) * (1 - smooth((s - .93) / .07)) * (1 - Math.pow(d, 1.5));
                if (live <= .02) {
                    continue;
                }
                double t = s * Math.min(up, 1), R = wide * shape.applyAsDouble(s) * (.35 + .65 * out(x, 8)) * (1 + .12 * d);
                Vec3d c = axis.at(t).add(0, (up - Math.min(up, 1)) * s * 4, 0), eye = p.eye.subtract(c).normalize();
                if (Double.isNaN(q.a)) {
                    c = c.subtract(eye.multiply(R * .25));
                    p.lobe(c.x, c.y, c.z, R * q.k * live, tones.at(s, .7, -1), q.turn, q.look, q.flip);
                    continue;
                }
                Vec3d n = outwards(axis, t, q.a);
                double near = n.dotProduct(eye), r = R * q.k * (1 + .10 * near) * (1 + .035 * Math.sin(4.4 * x + q.ph));
                c = c.add(n.multiply((R - .55 * r) * (1 + .35 * d)));
                p.lobe(c.x, c.y, c.z, r * live * q.w, tones.at(s, 1 - Math.abs(near), near), q.turn + q.spin * .5 * Math.sin(.9 * x + q.ph), q.look, q.flip);
            }
            Vec3d c0 = axis.at(0);
            for (int i = 0; i < foot.length; ++i) {   // its foot, wide
                Lobe q = foot[i];
                Vec3d f = feet[i];
                double d = clamp((now - t1 - .15 * q.rnd) / .45), r = wide * q.k * out(x, 9) * (1 - Math.pow(d, 1.5)) * (1 + .05 * Math.sin(4 * x + q.ph));
                Vec3d c = c0.add(left.multiply(f.x * wide * 1.05 * out(x, 9))).add(front.multiply(f.z)).add(0, f.y * (1.15 - Math.abs(f.x)), 0);
                p.lobe(c.x, c.y, c.z, r, tones.at(.1, .55, .4), q.turn, q.look, q.flip);
            }
            return now < t1 + 1.75;
        }

    }

    /** A wave of smoke that runs along the ground, all around a point. */
    static final class Ring implements Thing {

        private final double t0, stop, gone, first = .45;
        private final Vec3d at;
        private final DoubleUnaryOperator r, size;
        private final Tones tones;
        private final Lobe[] lobes;
        /** Of each lobe: how late it is, how high it is, how far from the crest, how late it dies. */
        private final double[][] own;
        private final Floor floor;
        /** How far it still goes once it has stopped. */
        double on = .5;

        /**
         * r: how far its crest is, x seconds after the blow, until it stops (stop) and comes apart (gone). size: half the width of
         * its lobes, at a distance; tall: how high the upper ones are; drag: how many follow the crest, lower and smaller.
         */
        Ring(long seed, double t0, Vec3d at, DoubleUnaryOperator r, Tones tones, int n, DoubleUnaryOperator size, double tall, double stop, double gone, int drag, Floor floor) {
            Rand g = new Rand(seed);
            this.t0 = t0;
            this.at = at;
            this.r = r;
            this.tones = tones;
            this.size = size;
            this.stop = stop;
            this.gone = gone;
            this.floor = floor;
            lobes = new Lobe[n + drag];
            own = new double[n + drag][];
            for (int i = 0; i < n + drag; ++i) {
                boolean low = (i & 1) == 0, crest = i < n;
                double a = 2 * Math.PI * (crest ? (i + g.uniform(-.3, .3)) / n : (i - n + g.uniform(-.5, .5)) / drag);
                own[i] = crest ? new double[] { .012 * g.next(), low ? .42 + .16 * g.next() : tall * g.uniform(.82, 1.12), low ? 0 : -.22, 0 } :
                        new double[] { g.uniform(.03, .10), g.uniform(.18, .55), -g.uniform(.2, .8), -.16 };
                lobes[i] = new Lobe(g, 1, a, !crest ? g.uniform(.40, .72) : low ? g.uniform(.86, 1.12) : g.uniform(.66, .92));
            }
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            for (int i = 0; i < lobes.length; ++i) {
                Lobe q = lobes[i];
                double[] o = own[i];
                double x = now - t0 - o[0];
                if (x <= 0) {
                    continue;
                }
                double d = clamp((now - t0 - stop - o[3] - .24 * q.rnd) / gone);
                if (d >= 1) {
                    continue;
                }
                double y = Math.max(0, x - stop), R = Math.max(.05, r.applyAsDouble(Math.min(x, stop)) + on * out(y, 5) + o[2] * smooth(x / .12)), opens = first + (1 - first) * out(x, 9);
                double nx = Math.sin(q.a), nz = Math.cos(q.a), cx = at.x + nx * R, cz = at.z + nz * R;
                double ex = p.eye.x - cx, ey = p.eye.y - at.y, ez = p.eye.z - cz, near = (nx * ex + nz * ez) / Math.sqrt(ex * ex + ey * ey + ez * ez + 1e-6);
                double s = size.applyAsDouble(R) * q.k * opens * (1 - Math.pow(d, 1.5)) * (1 + .05 * Math.sin(5 * x + q.ph));
                double cy = floor.rest(cx, floor.slope(cx, cz) + o[1] * opens + .35 * y, cz, LIES * s);
                p.lobe(cx, cy, cz, s * q.w, tones.at(1, 1 - Math.abs(near), near), q.turn + q.spin * x, q.look, q.flip);
            }
            return now < t0 + stop + gone + .25;
        }

    }

    interface Leave {
        void at(double t, Vec3d p);
    }

    /** What something leaves along its way, every so often (seconds), while it goes on, until t1. */
    static final class Along implements Thing {

        private final Supplier<Vec3d> where;
        private final BooleanSupplier on;
        private final double t1, every;
        private final Leave leave;
        private Vec3d was;
        private double at, next;

        Along(Supplier<Vec3d> where, BooleanSupplier on, double t0, double t1, double every, Leave leave) {
            this.where = where;
            this.on = on;
            next = t0;
            this.t1 = t1;
            this.every = every;
            this.leave = leave;
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            if (!on.getAsBoolean()) {
                return false;
            }
            Vec3d is = where.get();
            if (was == null || is.squaredDistanceTo(was) > 64) {   // it starts, or it is suddenly elsewhere
                was = is;
                at = now;
                next = Math.max(next, now);
            }
            for (; next < t1 && next <= now; next += every) {
                leave.at(next, was.lerp(is, clamp((next - at) / Math.max(1e-6, now - at))));
            }
            was = is;
            at = now;
            return now < t1;
        }

    }

    /** The small lobes something leaves along its way (Along: leave). */
    static final class Trail implements Thing {

        private final Rand g;
        private final double t1, least, most, spread, life, rise;
        private final Tones tones;
        private final Floor floor;
        private final List<Lobe> lobes = new ArrayList<>();
        /** Of each lobe: when, where it was left, how long it lasts, what its tones are taken from. */
        private final List<double[]> own = new ArrayList<>();

        /** t1: nothing is left after; least, most: half their width; spread: how far from the way; life: how long they stay. */
        Trail(long seed, double t1, Tones tones, double least, double most, double spread, double life, double rise, Floor floor) {
            g = new Rand(seed);
            this.t1 = t1;
            this.tones = tones;
            this.least = least;
            this.most = most;
            this.spread = spread;
            this.life = life;
            this.rise = rise;
            this.floor = floor;
        }

        void leave(double t, Vec3d p) {
            own.add(new double[] { t, p.x + g.gauss() * spread, p.y + g.gauss() * spread, p.z + g.gauss() * spread, life * g.uniform(.75, 1.30), g.next(), g.uniform(-1, 1) });
            lobes.add(new Lobe(g, 1, 0, g.uniform(least, most)));
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            boolean lives = now < t1;
            for (int i = 0; i < lobes.size(); ++i) {
                Lobe q = lobes.get(i);
                double[] o = own.get(i);
                double x = now - o[0];
                if (x >= o[4]) {
                    continue;
                }
                lives = true;
                double s = q.k * out(x, 34) * (1 - Math.pow(clamp((x / o[4] - .30) / .70), 1.5)) * q.w;
                p.lobe(o[1], floor.rest(o[1], o[2] + rise * x, o[3], LIES * s), o[3], s, tones.at(1, o[5], o[6]), q.turn + q.spin * x, q.look, q.flip);
            }
            return lives;
        }

    }

    // ---------------------------------------------------------------- the ground's dust and stones

    private static final double[] DUST = { 214, 204, 186 }, DUST_DARK = { 160, 149, 132 };

    /** Soft puffs, pale, thrown and slowed by the air. */
    static final class Dust implements Thing {

        private final Rand r;
        final Floor floor;
        private final List<double[]> puffs = new ArrayList<>();
        private final List<double[]> colors = new ArrayList<>();
        private double end;

        Dust(long seed, Floor floor) {
            r = new Rand(seed);
            this.floor = floor;
        }

        void add(double t0, Vec3d p, Vec3d v, double half, double life, double a, double grow, double drag, double lift) {
            puffs.add(new double[] { t0, p.x, p.y, p.z, v.x, v.y, v.z, half, life, a, grow, drag, lift, r.below(4), r.uniform(-25, 25) });
            double k = r.uniform(0, .55), w = Math.max(0, r.uniform(-.06, .16));
            double[] c = new double[3];
            for (int i = 0; i < 3; ++i) {
                double q = DUST[i] + (DUST_DARK[i] - DUST[i]) * k;
                c[i] = q + (255 - q) * w;
            }
            colors.add(c);
            end = Math.max(end, t0 + life);
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            for (int i = 0; i < puffs.size(); ++i) {
                double[] q = puffs.get(i);
                double x = now - q[0], f = x / q[8];
                if (x <= 0 || f >= 1) {
                    continue;
                }
                double s = q[7] * (.45 + .55 * out(x, 14)) * (1 + q[10] * f), go = out(x, q[11]) / q[11];
                double cx = q[1] + q[4] * go, cz = q[3] + q[6] * go, cy = floor.rest(cx, q[2] + q[5] * go + q[12] * x, cz, .62 * s);
                p.puff(cx, cy, cz, s, colors.get(i), q[9] * smooth(x / .05) * (1 - smooth((f - .30) / .70)), q[14] + 10 * x, (int) q[13]);
            }
            return now < end;
        }

    }

    /** Thrown up, they fall, hop once, stay a moment. */
    static final class Stones implements Thing {

        private static final double G = 17;

        private static final class Stone {
            double t0, size, stay, hang, turn, spin, ph, land, hop;
            Vec3d p, v, axis, from, at, v2;
            final double[] corners = new double[24], tones = new double[6];
            boolean ready;
        }

        private final Rand r;
        private final double[] color;
        private final Floor floor;
        private final List<Stone> all = new ArrayList<>();
        private final double[] turned = new double[24];
        private double end;

        Stones(long seed, double[] color, Floor floor) {
            r = new Rand(seed);
            this.color = color;
            this.floor = floor;
        }

        void add(double t0, Vec3d p, Vec3d v, double size, double stay) {
            add(t0, p, v, size, stay, Double.NaN);
        }

        /** hang: until when it hangs in the air, lifted by his power (then it drops), or NaN. */
        void add(double t0, Vec3d p, Vec3d v, double size, double stay, double hang) {
            Stone s = new Stone();
            s.t0 = t0;
            s.p = p;
            s.v = v;
            s.size = size;
            s.stay = stay;
            s.hang = hang - t0;
            double[] k = { r.uniform(.55, 1), r.uniform(.55, 1), r.uniform(.55, 1) };
            for (int i = 0; i < 8; ++i) {   // the corners of a cube, moved a little (the faces: SogiitaPaint)
                int x = i & 3;
                s.corners[3 * i] = (x == 1 || x == 2 ? 1 : -1) * k[0] * r.uniform(.80, 1.1);
                s.corners[3 * i + 1] = (i > 3 ? 1 : -1) * k[1] * r.uniform(.80, 1.1);
                s.corners[3 * i + 2] = (x > 1 ? -1 : 1) * k[2] * r.uniform(.80, 1.1);
            }
            for (int i = 0; i < 6; ++i) {
                s.tones[i] = r.uniform(.82, 1.12);
            }
            s.axis = new Vec3d(r.gauss(), r.gauss(), r.gauss()).normalize();
            s.turn = r.uniform(0, 6.28);
            s.spin = r.uniform(3, 9) * (r.next() < .5 ? -1 : 1);
            s.ph = r.uniform(0, 6.28);
            all.add(s);
            end = Math.max(end, t0 + 4 + stay + (Double.isNaN(hang) ? 0 : hang - t0));
        }

        /** Its fall: from where, until when, where it hops to. */
        private void ready(Stone s) {
            s.ready = true;
            boolean hung = !Double.isNaN(s.hang);
            s.from = hung ? hanging(s, s.hang) : s.p;
            Vec3d v = hung ? Vec3d.ZERO : s.v;
            double f = s.size * .7, g = floor.at(s.from.x, s.from.z);
            for (int i = 0; i < 2; ++i) {   // the ground where it falls is not always as high as where it starts
                double z0 = Math.max(0, s.from.y - f - (Double.isNaN(g) ? s.from.y - 24 : g));
                s.land = (v.y + Math.sqrt(Math.max(0, v.y * v.y + 2 * G * z0))) / G;
                s.at = s.from.add(v.x * s.land, v.y * s.land - G / 2 * s.land * s.land, v.z * s.land);
                g = floor.at(s.at.x, s.at.z);
            }
            s.v2 = new Vec3d(v.x * .45, .30 * Math.abs(v.y - G * s.land), v.z * .45);
            s.hop = 2 * s.v2.y / G;
        }

        private static Vec3d hanging(Stone s, double y) {
            return s.p.add(s.v.multiply(out(y, 2.2) / 2.2)).add(0, .05 * Math.sin(3 * y + s.ph), 0);
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            for (Stone s : all) {
                double x = now - s.t0;
                if (x <= 0) {
                    continue;
                }
                if (!s.ready) {
                    ready(s);
                }
                Vec3d c;
                double turn, k = 1;
                if (x <= s.hang) {
                    c = hanging(s, x);
                    turn = .35 * x * s.spin;
                    k = smooth(x / .15);
                } else {
                    x -= Double.isNaN(s.hang) ? 0 : s.hang;
                    Vec3d v = Double.isNaN(s.hang) ? s.v : Vec3d.ZERO;
                    double y = x - s.land;
                    if (y < 0) {
                        c = s.from.add(v.x * x, v.y * x - G / 2 * x * x, v.z * x);
                        turn = x * s.spin;
                    } else if (y < s.hop) {
                        c = s.at.add(s.v2.x * y, s.v2.y * y - G / 2 * y * y, s.v2.z * y);
                        turn = (s.land + .6 * y) * s.spin;
                    } else {
                        c = s.at.add(s.v2.x * s.hop, 0, s.v2.z * s.hop);
                        turn = (s.land + .6 * s.hop) * s.spin;
                        k = 1 - smooth((y - s.hop - s.stay) / .25);
                    }
                }
                if (k <= .02) {
                    continue;
                }
                double a = s.turn + turn, cos = Math.cos(a), sin = Math.sin(a), size = s.size * k;
                double ax = s.axis.x, ay = s.axis.y, az = s.axis.z;
                for (int i = 0; i < 24; i += 3) {   // around its axis (Rodrigues)
                    double px = s.corners[i] * size, py = s.corners[i + 1] * size, pz = s.corners[i + 2] * size, d = (ax * px + ay * py + az * pz) * (1 - cos);
                    turned[i] = px * cos + (ay * pz - az * py) * sin + ax * d;
                    turned[i + 1] = py * cos + (az * px - ax * pz) * sin + ay * d;
                    turned[i + 2] = pz * cos + (ax * py - ay * px) * sin + az * d;
                }
                p.stone(c.x, c.y, c.z, turned, color, s.tones);
            }
            return now < end;
        }

    }

}
