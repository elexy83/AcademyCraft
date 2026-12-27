package cn.academy.enemy.sogiita.client;

import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import cn.academy.enemy.sogiita.EntitySogiita;
import cn.academy.enemy.sogiita.client.SogiitaBrush.Place;
import cn.academy.enemy.sogiita.client.SogiitaPaint.Way;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Dust;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Floor;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Stones;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Thing;
import net.minecraft.util.math.Vec3d;

import java.util.function.Supplier;

import static cn.academy.enemy.sogiita.client.SogiitaSmoke.UP;
import static cn.academy.enemy.sogiita.client.SogiitaSmoke.clamp;
import static cn.academy.enemy.sogiita.client.SogiitaSmoke.smooth;

/**
 * His Super Sugoi Punch and its charge (client only), as the approved clip draws them (tools/sogiita/animatic.py, Charge; the
 * beam: fx.py, shell): he stamps his foot, the red brush turns at his feet and climbs, what lies there rises, the light gathers in
 * his fist; then the blow, the only thing of his that gives light: a white body, a yellow band inside its pale edge.
 */
final class SogiitaLight {

    private SogiitaLight() {}

    /** Seconds of the clip: when he stamps his foot, when the blow leaves (a shorter charge goes through them quicker). */
    private static final double STAMP = .25, GO = 1.5;
    /** Of the three strokes: from where, how far they turn (degrees), their radii, their heights, their width, their picture, how late they are. */
    private static final double[][] STROKES = { { -125, 415, 1.15, 1.70, .20, 4.2, .74, 0, 0 }, { 55, 330, 1.10, 1.45, .16, 3.7, .56, 3, .06 },
            { -40, 150, 1.45, 1.75, .14, .75, .34, 1, .02 } };

    static final class Charge implements Thing {

        private final EntitySogiita e;
        private final Supplier<Place> him;
        private final int id;
        /** quick: how many seconds of the clip in one of the game. */
        private final double t0, quick;
        private final Dust dust;
        private final Stones stones;
        private double cut = Double.NaN;

        Charge(EntitySogiita e, Supplier<Place> him, double t0, int ticks, long seed) {
            this.e = e;
            this.him = him;
            this.t0 = t0;
            id = e.clientActionId;
            quick = GO * 20 / Math.max(1, ticks);
            Place at = him.get();
            Floor floor = new Floor(at.at().y);
            dust = new Dust(seed, floor);
            stones = new Stones(seed + 1, SogiitaBrush.STONE, floor);
            Rand r = new Rand(seed + 2);
            SogiitaBrush.stamp(dust, seed, at.point(-.12, -.15, 0), t0 + STAMP / quick, 22, .20, .36, 3);
            for (double t = STAMP + .1; t < GO; t += .035) {   // what turns with the brush, at his feet
                double b = r.uniform(0, 6.28), q = r.uniform(2, 2.3), c = Math.cos(b), s = Math.sin(b);
                dust.add(t0 + t / quick, at.point(q * c, q * s, .10), at.way(-2.2 * s + .5 * c, 2.2 * c + .5 * s, .1), r.uniform(.14, .26), .6, .62, .5, 3.5, .12);
            }
            for (int i = 0; i < 16; ++i) {   // small stones his power lifts
                double b = r.uniform(0, 6.28), q = r.uniform(.7, 1.7);
                stones.add(t0 + (STAMP + r.uniform(.05, .35)) / quick, at.point(q * Math.cos(b), q * Math.sin(b), .05), new Vec3d(0, r.uniform(.6, 3.4), 0), r.uniform(.03, .075), .4,
                        t0 + (GO - .02) / quick);
            }
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            boolean falls = dust.draw(p, now) | stones.draw(p, now);
            if (Double.isNaN(cut) && (e.isRemoved() || e.clientActionId != id && e.clientAction != EntitySogiita.ACT_SUPER)) {
                cut = now;   // he had to stop
            }
            double x = (now - t0) * quick, t = x < GO ? x : GO + now - t0 - GO / quick;
            Place h = him.get();
            for (double[] s : STROKES) {
                double y = t - STAMP - s[8];
                if (y <= 0 || y >= GO - STAMP + .35) {
                    continue;
                }
                double rise = smooth((y - .18) / .50), k = 1 - clamp(y / .42), tail = Math.max(smooth((t - GO + .12) / .34), Double.isNaN(cut) ? 0 : smooth((now - cut) / .25));
                Way way = SogiitaBrush.helix(h, s[0] - 190 + 230 * y, s[1] * (.62 + .38 * rise), u -> s[2] + (s[3] - s[2]) * u,
                        u -> s[4] + (s[5] - s[4]) * (.25 * u + .75 * Math.pow(u, 2.2)) * rise + .30 * u * (1 - rise));
                p.stroke(way, h.at(), u -> s[6] * (.80 + .45 * Math.sin(Math.PI * Math.min(1, 1.15 * u)) - .45 * u), SogiitaBrush.CHARGE, (int) s[7], 1 - k * k, tail, 1, false);
            }
            double b = t - GO, r = .30 * smooth((b + .62) / .55) * (1 + .06 * Math.sin(40 * t)) * (1 - smooth(b / .06));
            if (Double.isNaN(cut) && r > .01) {
                ball(p, SogiitaBody.of(e).fist(-1), r);
            }
            return falls || t < GO + .4 && !(now > cut + .3);
        }

    }

    /** The light in his fist: a white heart, a yellow edge, its light around. */
    private static void ball(SogiitaPaint p, Vec3d c, double r) {
        Vec3d e = p.fwd.multiply(-1);
        p.disc(c.add(e.multiply(.02)), r, SogiitaPaint.RIM);
        p.disc(c.add(e.multiply(.032)), r * .92, SogiitaPaint.INNER);
        p.disc(c.add(e.multiply(.044)), r * .70, SogiitaPaint.CORE);
        p.flare(c.add(e.multiply(.06)), r * 2.6, .75, false);
        p.flare(c.add(e.multiply(.07)), r * 5.5, .35, true);
    }

    // ---------------------------------------------------------------- the beam

    /** Its head goes 24 blocks away in OUT seconds, slower and slower; it leaves the fist after LEAVE, its tail then takes GONE. EntitySogiita: beamHead. */
    private static final double START = .06, LEAVE = .56, GONE = .27, WIDE = 1.25;
    private static final double[] STREAK = { 233, 236, 132 }, STREAK_PALE = { 255, 255, 250 };

    static final class Beam implements Thing {

        private final double t0, reach;
        private final boolean wall;
        private final Vec3d f, p0, d;
        private final Floor floor;
        private final Dust dust;
        private final Stones stones;
        private final double[][] streaks = new double[16][];

        /** f: his fist as it strikes; end: where the beam stops; wall: on a wall. */
        Beam(double t0, Vec3d f, Vec3d end, boolean wall, long seed) {
            this.t0 = t0;
            this.f = f;
            this.wall = wall;
            d = end.subtract(f).normalize();
            p0 = f.add(d.multiply(.25));
            reach = Math.max(2, end.subtract(f).length() - .25);
            floor = new Floor(Math.min(f.y, end.y) - .8);
            dust = new Dust(seed, floor);
            stones = new Stones(seed + 1, SogiitaBrush.STONE, floor);
            Rand r = new Rand(seed + 2);
            Vec3d u = d.crossProduct(UP).normalize();
            for (int i = 0; i < 348; ++i) {   // what it tears off the ground as its head goes by, as much on both sides
                double k = (i + r.next()) / 348, y = .1 + 22.5 * k, grow = smooth(5 * k), side = (i & 1) == 0 ? -1 : 1, h = height(y);
                double z = Math.pow(r.next(), 1.8) * (.20 + .75 * grow), near = 1 - smooth((h - 1.6) / 1.6);
                if (y > reach || !(r.next() < near)) {
                    continue;
                }
                Vec3d c = p0.add(d.multiply(y)).add(u.multiply(side * (1.35 + .5 * r.next())));
                dust.add(passes(y) + r.uniform(0, .05), new Vec3d(c.x, p0.y + d.y * y - h + z * .6 + .08, c.z), u.multiply(side * r.uniform(1, 3.4)).add(d.multiply(r.uniform(0, 2.5))).add(0, r.uniform(0, .8), 0),
                        r.uniform(.38, .78) * (.5 + .6 * grow), r.uniform(1, 1.7), r.uniform(.50, .80), .55, 2.6, .20);
            }
            for (int i = 0; i < 96; ++i) {
                double y = .5 + 21 * r.next(), side = (i & 1) == 0 ? -1 : 1, h = height(y);
                if (y > reach || !(r.next() < 1 - smooth((h - 1.6) / 1.6))) {
                    continue;
                }
                Vec3d c = p0.add(d.multiply(y)).add(u.multiply(side * r.uniform(.9, 1.6)));
                stones.add(passes(y), new Vec3d(c.x, p0.y + d.y * y - h + .08, c.z), u.multiply(side * r.uniform(.3, 2.6)).add(d.multiply(r.uniform(.5, 5))).add(0, r.uniform(3.5, 9.5), 0),
                        r.uniform(.05, .22) * r.uniform(.5, 1), .7);
            }
            if (wall) {   // it crushes itself on it
                Vec3d v = u.crossProduct(d);
                for (int i = 0; i < 54; ++i) {
                    double a = r.uniform(0, 2 * Math.PI), q = r.uniform(.3, 1.2), go = r.uniform(2, 6.5);
                    Vec3d w = u.multiply(Math.cos(a)).add(v.multiply(Math.sin(a)));
                    if (i % 3 > 0) {
                        dust.add(passes(reach) + r.uniform(0, .30), end.add(w.multiply(q)).subtract(d.multiply(.3)), w.multiply(go).subtract(d.multiply(r.uniform(.5, 2.5))), r.uniform(.40, .80),
                                r.uniform(1, 1.7), r.uniform(.55, .80), .7, 3, .20);
                    } else {
                        stones.add(passes(reach) + r.uniform(0, .20), end.add(w.multiply(q)).subtract(d.multiply(.2)), w.multiply(go * .7).subtract(d.multiply(r.uniform(1, 4))).add(0, r.uniform(1, 4), 0),
                                r.uniform(.05, .20) * r.uniform(.6, 1), .7);
                    }
                }
            }
            for (int i = 0; i < streaks.length; ++i) {   // where each one is around it, where it starts from, how long, how wide it is
                streaks[i] = new double[] { 2 * Math.PI * (i + r.uniform(0, .6)) / streaks.length, r.next(), r.uniform(4.5, 8.5), r.uniform(.24, .5) };
            }
        }

        /** How high its axis is above the ground, y blocks from his fist (a lot if there is none near). */
        private double height(double y) {
            Vec3d c = p0.add(d.multiply(y));
            double g = new Floor(c.y - .6).at(c.x, c.z);
            return Double.isNaN(g) ? 99 : Math.max(.3, c.y - g);
        }

        /** When its head passes. */
        private double passes(double y) {
            return t0 + START + EntitySogiita.beamTime(y);
        }

        @Override
        public boolean draw(SogiitaPaint p, double now) {
            boolean falls = dust.draw(p, now) | stones.draw(p, now);
            double y = now - t0 - START;
            if (y <= 0) {
                return true;
            }
            double head = Math.min(EntitySogiita.beamHead(y), reach + (wall ? 1 : 0)), tail = EntitySogiita.BEAM_RANGE * Math.pow(clamp((y - LEAVE) / GONE), 1.25);
            if (head > .5 && tail < Math.min(head - .4, reach - 1)) {
                double off = smooth((y - LEAVE) / .10), thin = 1 - .55 * smooth((y - LEAVE) / (GONE + .05));
                double rad = WIDE * (.60 + .40 * smooth(y / .10)) * (1 + .03 * Math.sin(46 * y)) * thin;
                shell(p, new Shape(head, Math.min(4.2, .85 * (head - tail)), tail, .26 * (1 - off), rad), 62 * y);
            }
            double a = 1 - smooth((y - LEAVE + .05) / .18);
            p.flare(f.add(d.multiply(.3)), .95, .95 * a, false);
            p.flare(f.add(d.multiply(.3)), 2.4, .55 * a, true);
            if (wall && EntitySogiita.beamHead(y) >= reach) {
                double b = smooth((now - passes(reach)) / .05) * (1 - smooth((y - LEAVE - .02) / .20));
                p.flare(p0.add(d.multiply(reach - .35)), 3.2, .60 * b, true);
            }
            return falls || y < LEAVE + GONE + .1;
        }

        private static final double THROAT = 2.6, HALO = .34 * 1.5;

        /** length: where its head is; head: how long its round end is; foot: how wide it is where it starts (tail), a part of rad. */
        private record Shape(double length, double head, double tail, double foot, double rad) {

            double r(double s) {
                double a = foot + (1 - foot) * Math.pow(Math.min(1, Math.max(0, s - tail) / THROAT), .55), k = Math.max(0, (s - (length - head)) / head);
                return rad * a * Math.pow(Math.max(0, 1 - Math.pow(k, 2.1)), .72);
            }

            /** How far its light goes around it, how strong it is there. */
            double wide(double s) {
                return rad * 1.9 * (.4 + .6 * smooth((s - tail) / THROAT));
            }

            double strong(double s) {
                return HALO * smooth((s - tail) / 1.2);
            }

        }

        private static final int LONG = 48, ROUND = 32;

        private void shell(SogiitaPaint p, Shape q, double run) {
            Vec3d u = d.crossProduct(UP).normalize(), v = d.crossProduct(u);
            double in = p.eye.subtract(p0).dotProduct(d), deep = in < q.tail || in > q.length ? -1 : q.r(in) - p.eye.subtract(p0.add(d.multiply(in))).length();
            double inside = smooth((deep + .15) / .45);   // who is in it is dazzled, and still sees where he goes
            p.veil(.42 * inside);
            double[] at = new double[LONG];
            for (int i = 0; i < LONG; ++i) {   // more of them at its round end
                int h = LONG / 2;
                at[i] = i < h ? q.tail + (q.length - q.head - q.tail) * i / h : q.length - q.head * (1 - Math.sin(Math.PI / 2 * (i - h) / (h - 1)));
            }
            double[] was = null;
            for (int i = 0; i < LONG; ++i) {
                double s = at[i], R = q.r(s), e = .02, slope = (q.r(Math.min(q.length, s + e)) - q.r(Math.max(q.tail, s - e))) / (Math.min(q.length, s + e) - Math.max(q.tail, s - e));
                Vec3d c = p0.add(d.multiply(s));
                double[] now = new double[4 * (ROUND + 1)];
                for (int j = 0; j <= ROUND; ++j) {
                    double a = 2 * Math.PI * j / ROUND;
                    Vec3d o = u.multiply(Math.cos(a)).add(v.multiply(Math.sin(a))), x = c.add(o.multiply(R));
                    now[4 * j] = x.x;
                    now[4 * j + 1] = x.y;
                    now[4 * j + 2] = x.z;
                    now[4 * j + 3] = Math.abs(o.subtract(d.multiply(slope)).normalize().dotProduct(p.eye.subtract(x).normalize()));
                }
                for (int j = 0; was != null && inside < .98 && j < ROUND; ++j) {
                    int a = 4 * j, b = a + 4;
                    p.body(new double[] { was[a], was[a + 1], was[a + 2], now[a], now[a + 1], now[a + 2], now[b], now[b + 1], now[b + 2], was[b], was[b + 1], was[b + 2] },
                            new double[] { was[a + 3], now[a + 3], now[b + 3], was[b + 3] }, 1 - inside);
                }
                was = now;
            }
            for (int i = 0; i < streaks.length; ++i) {   // strokes of a yellow barely darker, that run from his fist to its head and say which way it goes
                double[] k = streaks[i];
                double l = k[2], s0 = (k[1] * (24 + l) + run) % (24 + l) - l, from = Math.max(s0, q.tail + .2), to = Math.min(s0 + l, q.length - 1.2);
                if (to - from < .6) {
                    continue;
                }
                Vec3d o = u.multiply(Math.cos(k[0])).add(v.multiply(Math.sin(k[0]))), across = v.multiply(Math.cos(k[0])).subtract(u.multiply(Math.sin(k[0])));
                int n = 24;
                double[] w = new double[3 * n], c = new double[3 * n];
                for (int j = 0; j < n; ++j) {
                    double s = from + (to - from) * j / (n - 1);
                    Vec3d x = d.multiply(s).add(o.multiply(q.r(s) + .012));
                    w[3 * j] = x.x;
                    w[3 * j + 1] = x.y;
                    w[3 * j + 2] = x.z;
                    c[3 * j] = across.x;
                    c[3 * j + 1] = across.y;
                    c[3 * j + 2] = across.z;
                }
                p.stroke(new Way(w, c), p0, t -> k[3] * Math.pow(Math.min(1, 6 * t), .7), (i & 1) == 0 ? STREAK : STREAK_PALE, i, 1, 0, .75, true);
            }
            halo(p, q, at);
        }

        private static final double[] ROWS = { 0, .12, .28, .50, .70, .86, 1 };

        /** Its light: a ribbon that follows its outline and turns round its tip; where the ground cuts it, the ground takes over. */
        private void halo(SogiitaPaint p, Shape q, double[] at) {
            int n = 2 * LONG;
            Vec3d[] edge = new Vec3d[n];
            Vec3d plane = null, first = null;
            for (int i = 0; i < LONG; ++i) {
                Vec3d c = p0.add(d.multiply(at[i])), a = d.crossProduct(p.eye.subtract(c)).normalize();
                if (i == 0) {
                    first = a;
                    plane = d.crossProduct(a);
                }
                edge[i] = c.add(a.multiply(q.r(at[i])));
                edge[n - 1 - i] = c.subtract(a.multiply(q.r(at[i])));
            }
            double sign = 0;
            double[][] was = null;
            for (int i = 0; i < n; ++i) {
                Vec3d t = edge[Math.min(n - 1, i + 1)].subtract(edge[Math.max(0, i - 1)]);
                Vec3d out = t.crossProduct(plane).normalize();
                if (i == 0) {
                    sign = Math.signum(out.dotProduct(first));
                }
                double s = at[i < LONG ? i : n - 1 - i], w = q.wide(s) * sign, k = q.strong(s);
                double[][] now = new double[ROWS.length][];
                for (int e = 0; e < ROWS.length; ++e) {
                    now[e] = new double[] { edge[i].x + out.x * w * ROWS[e], edge[i].y + out.y * w * ROWS[e], edge[i].z + out.z * w * ROWS[e], k * Math.pow(1 - ROWS[e], 2.2) };
                }
                for (int e = 0; was != null && e + 1 < ROWS.length; ++e) {
                    p.glow(was[e], now[e], now[e + 1], was[e + 1]);
                }
                was = now;
            }
            pool(p, q);
        }

        /** The light on the ground, from the line where it cuts the ribbon towards the eye: as strong as it there. */
        private void pool(SogiitaPaint p, Shape q) {
            Vec3d side = d.crossProduct(UP).normalize();
            side = side.multiply(Math.signum(side.dotProduct(p.eye.subtract(p0))));
            double from = q.tail - 1.8, to = q.length + 2.4;
            double[][] was = null;
            for (int i = 0; i <= 60; ++i) {
                double x = from + (to - from) * i / 60, y = Math.max(q.tail, Math.min(q.length, x));
                Vec3d c = p0.add(d.multiply(x)), a = d.crossProduct(p.eye.subtract(c)).normalize();
                a = a.y > 0 ? a.multiply(-1) : a;
                double g = floor.at(c.x, c.z), s = Double.isNaN(g) || a.y > -.05 ? 99 : (c.y - g - .012) / -a.y;
                double k = q.strong(y) * Math.pow(clamp(1 - Math.hypot(Math.max(0, s - q.r(y)), x - y) / q.wide(y)), 2.2);
                double[][] now = null;
                if (k > .002 && s > 0) {
                    Vec3d foot = c.add(a.multiply(s));
                    now = new double[8][];
                    for (int e = 0; e < 8; ++e) {
                        double w = e / 7.0, l = q.rad * 2.6 * w;
                        now[e] = new double[] { foot.x + side.x * l, foot.y, foot.z + side.z * l, k * Math.pow(1 - w, 2.2) };
                    }
                }
                for (int e = 0; was != null && now != null && e < 7; ++e) {
                    p.glow(was[e], now[e], now[e + 1], was[e + 1]);
                }
                was = now;
            }
        }

    }

}
