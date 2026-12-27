package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import cn.academy.ability.vanilla.darkmatter.entity.EntityDMFx;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the short effects of Dark Matter (client only), third version: line B of POWER_DESIGN.md § 10 as the approved
 * clips draw it (tools/darkmatter/animatic.py): Glittering Gale's gust (3B: strands of wind spiralling forward, rings
 * riding them, flakes carried along), Wing Strike's cut across what the blade hits (2B), Wing Lance's hits (5A: a puff
 * of flakes, a flash), Sunlight Prism's light on what it hits (8B) and Matter Sphere's burst (6D: a flash, a spray of
 * flakes thrown out that comes apart and falls, loose feathers tumbling, lines thrown out at the first instant). The
 * sparkles and the converging matter (the beetle's) are still the second version's.
 */
public class DMFxRender extends LegacyEntityRender<EntityDMFx> {

    /** Glittering Gale: the gust leaves GUST_AT after the cast at GUST_V blocks a second, its tail BACK_AT later at
     * BACK_V; its dashes ride forward at FLOW_V; the spiral turns at SPIN and its strands turn once every PITCH. */
    private static final double GUST_AT = 0.17, GUST_V = 28, BACK_AT = 0.6, BACK_V = 13, FLOW_V = 5, SPIN = 4, PITCH = 3.6;
    /** The wind's white. */
    private static final float WR = 250 / 255f, WG = 252 / 255f, WB = 253 / 255f;

    private final Matter.Sink sink = new Matter.Sink();
    private final Map<EntityDMFx, Object> memory = new WeakHashMap<>();
    private final Rand fr = new Rand();
    private final double[] line = new double[3 * 32], tmp = new double[3], feather = new double[WingRig.STRIDE];

    public DMFxRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    private static double smooth(double x) {
        return Matter.smooth(x);
    }

    @Override
    public void doRender(EntityDMFx e, double x, double y, double z, float yaw, float partialTicks) {
        if (e.kind == EntityDMFx.SPARKLE || e.kind == EntityDMFx.CONVERGE) {
            v2(e, x, y, z, partialTicks);
            return;
        }
        double u = (e.age + partialTicks - e.delay) / 20.0;        // seconds since the effect began
        if (u < 0) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d origin = e.getLerpedPos(partialTicks);
        Matter.Sink s = sink.begin(origin, Matter.clock.getAsDouble());
        switch (e.kind) {
            case EntityDMFx.GALE -> gale(s, e, u);
            case EntityDMFx.CUT -> cut(s, e, u, partialTicks, origin);
            case EntityDMFx.LANCE_HIT -> lanceHit(s, e, u);
            case EntityDMFx.PRISM_HIT -> prismHit(s, e, u, partialTicks, origin);
            case EntityDMFx.EXPLOSION -> explosion(s, e, u);
            default -> {}
        }
        s.flush(currentVertexConsumers, GL11.getMatrices().peek().getPositionMatrix());
        GL11.glPopMatrix();
    }

    // ---------------------------------------------------------------- 3B · Glittering Gale

    /** A gust's strands of dashes and its flakes, drawn once for its length (animatic.raf_setup). */
    private static final class Gust {
        final double len;
        /** Per dash: strand, start, length, line (0 the bright one), phase, radius. */
        final double[] dashes;
        final int dashCount;
        /** Per flake: start, strand, jitter, radius, size, speed, seed. */
        final double[] flakes;
        final int flakeCount;

        Gust(double len) {
            this.len = len;
            Rand r = new Rand(13);
            double[] d = new double[6 * 600];
            int n = 0;
            for (int h = 0; h < 5; ++h) {
                double at = r.uniform(-2.0, 0.6);
                while (at < len - 0.5 && n < 600) {
                    double ln = r.uniform(1.1, 2.3);
                    for (int q = 0; q < 3 && n < 600; ++q, ++n) {
                        d[6 * n] = h;
                        d[6 * n + 1] = at;
                        d[6 * n + 2] = ln;
                        d[6 * n + 3] = q;
                        d[6 * n + 4] = r.uniform(-0.12, 0.12);
                        d[6 * n + 5] = r.uniform(-0.08, 0.08);
                    }
                    at += ln + r.uniform(0.25, 0.8);
                }
            }
            dashes = d;
            dashCount = n;
            flakeCount = (int) Math.round(1300 * len / 7.6);       // as dense as the clip's, 1300 over 7.6 blocks
            flakes = new double[7 * flakeCount];
            for (int i = 0; i < flakeCount; ++i) {
                flakes[7 * i] = len * Math.pow(r.next(), 1.15) - 1.5;
                flakes[7 * i + 1] = r.below(5);
                flakes[7 * i + 2] = r.gauss() * 0.3;
                flakes[7 * i + 3] = r.gauss();
                flakes[7 * i + 4] = r.uniform(0.018, 0.039);
                flakes[7 * i + 5] = r.uniform(0.8, 1.25);
                flakes[7 * i + 6] = r.uniform(0, 100);
            }
        }
    }

    /** The gust's frame: its start (from the sink's origin), along the look; e1 the player's left, e2 up across it. */
    private double gx, gy, gz, ax, ay, az, e1x, e1y, e1z, e2x, e2y, e2z;

    /** A point of the gust (redesign.gust_point): d along it, at angle ang round it, its radius widening with d. */
    private void gustPoint(double d, double ang, double rAdd, double[] out, int o) {
        double r = 0.30 + 0.22 * d + 0.05 * Math.sin(1.7 * d + ang) + rAdd, c = Math.cos(ang) * r, sn = Math.sin(ang) * r;
        out[o] = gx + ax * d + e1x * c + e2x * sn;
        out[o + 1] = gy + ay * d + e1y * c + e2y * sn;
        out[o + 2] = gz + az * d + e1z * c + e2z * sn;
    }

    /** How much of the wind is at dd: between its tail and its front, soft at both ends. */
    private static double seen(double dd, double front, double back) {
        return dd > 0 ? smooth((front - dd) / 0.8) * smooth((dd - back) / 0.8) : 0;
    }

    /** Glittering Gale's gust (animatic.raf_frame), u s after the cast. */
    private void gale(Matter.Sink s, EntityDMFx e, double u) {
        double len = Math.max(4, e.size - 0.4);                   // 7.6 at the first level (range 8)
        Gust g = (Gust) memory.get(e);
        if (g == null || g.len != len) {
            memory.put(e, g = new Gust(len));
        }
        double go = u - GUST_AT;
        if (go <= 0) {
            return;
        }
        s.light(e.yaw);
        gx = e.at.x - s.ox;
        gy = e.at.y - s.oy;
        gz = e.at.z - s.oz;
        Vec3d a = e.look.lengthSquared() < 1e-6 ? new Vec3d(0, 0, 1) : e.look.normalize();
        ax = a.x;
        ay = a.y;
        az = a.z;
        double lx = a.z, lz = -a.x, ll = Math.sqrt(lx * lx + lz * lz);   // up x axis: the player's left
        if (ll < 1e-3) {
            double yaw = Math.toRadians(e.yaw);
            lx = Math.cos(yaw);
            lz = Math.sin(yaw);
            ll = 1;
        }
        e1x = lx / ll;
        e1y = 0;
        e1z = lz / ll;
        e2x = ay * e1z - az * e1y;
        e2y = az * e1x - ax * e1z;
        e2z = ax * e1y - ay * e1x;
        double front = Math.min(len, GUST_V * go), back = Math.max(0, BACK_V * (u - BACK_AT));
        double ride = FLOW_V * go, spin = SPIN * u;
        // the strands of wind: thin dashed lines turning round the flow
        for (int i = 0; i < g.dashCount; ++i) {
            double h = g.dashes[6 * i], d0 = g.dashes[6 * i + 1], ln = g.dashes[6 * i + 2], q = g.dashes[6 * i + 3],
                    ph = g.dashes[6 * i + 4], dr = g.dashes[6 * i + 5];
            double k = 0;
            for (int j = 0; j < 25; ++j) {
                double dd = d0 + ride + ln * j / 24;
                gustPoint(Math.max(0, dd), 2 * Math.PI * h / 5 + ph + 2 * Math.PI * dd / PITCH + spin, dr, line, 3 * j);
                k = Math.max(k, seen(dd, front, back));
            }
            if (k < 0.03) {
                continue;
            }
            double fade = 1 - 0.45 * Math.max(0, d0 + ride) / len;
            s.streak(Matter.SOLID, line, 25, 0.012 + (q == 0 ? 0.006 : 0), (float) ((q == 0 ? 0.85 : 0.55) * fade * k), WR, WG, WB, 0.6);
        }
        // rings round the flow, riding it
        for (int j = 0; j < 4; ++j) {
            double dd = new double[] { 1.0, 2.4, 3.9, 5.4 }[j] * len / 7.6 + ride * 0.6, k = seen(dd, front, back);
            if (k < 0.03) {
                continue;
            }
            double a0 = 1.3 * j + spin;
            for (int i = 0; i <= 30; ++i) {
                gustPoint(dd + 0.05 * Math.sin(4 * i / 30.0), a0 + 1.25 * Math.PI * i / 30, 0, line, 3 * i);
            }
            s.streak(Matter.SOLID, line, 31, 0.018, (float) (0.8 * k), WR, WG, WB, 0.6);
        }
        // the flakes carried by the wind
        for (int i = 0; i < g.flakeCount; ++i) {
            double[] f = g.flakes;
            double dd = f[7 * i] + ride * f[7 * i + 5], k = seen(dd, front, back);
            if (k < 0.03) {
                continue;
            }
            double ang = 2 * Math.PI * f[7 * i + 1] / 5 + 2 * Math.PI * dd / PITCH + spin + f[7 * i + 2];
            gustPoint(dd, ang, f[7 * i + 3] * (0.08 + 0.02 * dd), tmp, 0);
            fr.seed(f[7 * i + 6], s.frame);
            Matter.Sink.tilted(-ax, -ay, -az, fr, 1.6, feather);
            float al = (float) ((0.95 - 0.45 * dd / len) * k);
            s.flake(tmp[0], tmp[1], tmp[2], feather[0], feather[1], feather[2], f[7 * i + 4], fr, 0.06, al, al);
        }
    }

    // ---------------------------------------------------------------- 2B · the cut

    /**
     * The bright line of Wing Strike's cut across what the blade hit, moving with it (animatic.coup_frame): on its side
     * that faces the camera, from high on the camera's left, above its head, to its chest on the right; fading in 0.4 s.
     */
    private void cut(Matter.Sink s, EntityDMFx e, double u, float pt, Vec3d origin) {
        if (u >= 0.4) {
            return;
        }
        Entity t = e.target;
        double h = t == null ? 1.95 : t.getHeight(), w = t == null ? 0.6 : t.getWidth();
        double bx = 0, by = 0, bz = 0;
        if (t != null) {
            Vec3d p = t.getLerpedPos(pt);
            bx = p.x - origin.x;
            by = p.y - origin.y;
            bz = p.z - origin.z;
        }
        double hx = s.cx, hz = s.cz, hl = Math.sqrt(hx * hx + hz * hz);
        if (hl < 1e-3) {
            hx = 1;
            hz = 0;
            hl = 1;
        }
        hx /= hl;
        hz /= hl;
        double off = w / 2 + 0.07, k = 1 - smooth(u / 0.4);
        double x0 = bx - hx * off - s.rx * 0.22, y0 = by + h * 2.02 / 1.95, z0 = bz - hz * off - s.rz * 0.22;
        double x1 = bx - hx * off + s.rx * 0.26, y1 = by + h * 1.38 / 1.95, z1 = bz - hz * off + s.rz * 0.26;
        for (int j = 0; j <= 12; ++j) {
            line[3 * j] = x0 + (x1 - x0) * j / 12;
            line[3 * j + 1] = y0 + (y1 - y0) * j / 12;
            line[3 * j + 2] = z0 + (z1 - z0) * j / 12;
        }
        s.streak(Matter.SOLID, line, 13, 0.03, (float) k, 1, 1, 1, 0.4);
        s.halo(line, 13, 0.09, (float) (0.6 * k), true);
    }

    // ---------------------------------------------------------------- 5A · the lance's hits

    /** A lance hit's flakes, born on its first image. */
    private static final class Puff {
        final Flakes flakes = new Flakes(160);
        double last = Double.NaN;
    }

    /** Where Wing Lance goes through something (animatic.lance_setup, lance_frame): a puff of flakes, a flash. */
    private void lanceHit(Matter.Sink s, EntityDMFx e, double u) {
        Puff p = (Puff) memory.get(e);
        if (p == null) {
            memory.put(e, p = new Puff());
            Rand r = new Rand(e.seed);
            for (int i = 0; i < 140; ++i) {
                double dx = r.gauss(), dy = r.gauss(), dz = r.gauss(), l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (l < 1e-9) {
                    continue;
                }
                dx /= l;
                dy /= l;
                dz /= l;
                double v = r.uniform(1.0, 3.2);
                p.flakes.add(e.at.x + dx * 0.1, e.at.y + dy * 0.1, e.at.z + dz * 0.1, dx * v, dy * v, dz * v, r, 0.4, 1.0,
                        0.012, 0.028, 3.0, Matter.ground);
            }
        }
        double now = s.time;
        if (!Double.isNaN(p.last) && now > p.last) {
            p.flakes.step(Math.min(0.5, now - p.last));
        }
        p.last = now;
        if (u < 0.35) {
            Vec3d c = e.at.subtract(s.ox, s.oy, s.oz);
            s.glowDisc(c.x - s.cx * 0.4, c.y - s.cy * 0.4, c.z - s.cz * 0.4, 0.55, (float) (0.8 * (1 - smooth(u / 0.35))));
        }
        s.flakes(p.flakes);
    }

    // ---------------------------------------------------------------- 8B · the prism's light on what it hits

    /** A soft white light on what Sunlight Prism hits, until its next hit (animatic.prism_frame). */
    private void prismHit(Matter.Sink s, EntityDMFx e, double u, float pt, Vec3d origin) {
        Entity t = e.target;
        double h = t == null ? 1.95 : t.getHeight(), bx = 0, by = 0, bz = 0;
        if (t != null) {
            Vec3d p = t.getLerpedPos(pt);
            bx = p.x - origin.x;
            by = p.y - origin.y;
            bz = p.z - origin.z;
        }
        double k = smooth(u / 0.05) * (1 - smooth((u - 0.45) / 0.1));
        double r = 1.3 * Math.max(0.5, Math.min(2, h / 1.95));
        s.glowDisc(bx - s.cx * 0.5, by + 1.1 * h / 1.95 - s.cy * 0.5, bz - s.cz * 0.5, r, (float) (0.75 * k));
    }

    // ---------------------------------------------------------------- 6D · Matter Sphere's burst

    /** A burst's spray, loose feathers and lines (animatic.exp_setup), and the ground under it. */
    private static final class Burst {
        static final int SPRAY = 2600, LOOSE = 30, RAYS = 26;
        /** Per flake: direction (3), distance, size, life, seed, fall, drift (3). */
        final double[] spray = new double[11 * SPRAY];
        /** Per feather: direction (3), distance, length, life, axis (3), spin, seed. */
        final double[] loose = new double[11 * LOOSE];
        final double[] rays = new double[3 * RAYS];
        double floor = Double.NEGATIVE_INFINITY;

        Burst(long seed, double R) {
            Rand r = new Rand(seed);
            for (int i = 0; i < SPRAY; ++i) {
                double[] v = unit(r, r.gauss(), Math.abs(r.gauss()) * 0.8 + 0.1, r.gauss());
                int o = 11 * i;
                spray[o] = v[0];
                spray[o + 1] = v[1];
                spray[o + 2] = v[2];
                spray[o + 3] = R * (0.55 + 0.45 * Math.pow(r.next(), 0.4));
                spray[o + 4] = r.uniform(0.016, 0.04) * 1.6;      // seen from afar, as the clip's (SPRAY_K)
                spray[o + 5] = r.uniform(0.7, 1.6);
                spray[o + 6] = r.uniform(0, 100);
                spray[o + 7] = r.uniform(0.5, 1.4);
                double[] d = unit(r, r.gauss(), r.gauss(), r.gauss());
                double k = r.uniform(0.3, 1.0);
                spray[o + 8] = d[0] * k;
                spray[o + 9] = d[1] * k;
                spray[o + 10] = d[2] * k;
            }
            for (int i = 0; i < LOOSE; ++i) {
                double[] v = unit(r, r.gauss(), Math.abs(r.gauss()), r.gauss());
                int o = 11 * i;
                loose[o] = v[0];
                loose[o + 1] = v[1];
                loose[o + 2] = v[2];
                loose[o + 3] = R * r.uniform(0.5, 0.95);
                loose[o + 4] = r.uniform(0.3, 0.5);
                loose[o + 5] = r.uniform(1.2, 1.9);
                double[] a = unit(r, r.gauss(), r.gauss(), r.gauss());
                loose[o + 6] = a[0];
                loose[o + 7] = a[1];
                loose[o + 8] = a[2];
                loose[o + 9] = r.uniform(-5, 5);
                loose[o + 10] = r.below(1000000);
            }
            for (int i = 0; i < RAYS; ++i) {
                double[] v = unit(r, r.gauss(), Math.abs(r.gauss()) * 0.9, r.gauss());
                rays[3 * i] = v[0];
                rays[3 * i + 1] = v[1];
                rays[3 * i + 2] = v[2];
            }
        }

        private static double[] unit(Rand r, double x, double y, double z) {
            double l = Math.sqrt(x * x + y * y + z * z);
            return l < 1e-9 ? new double[] { 0, 1, 0 } : new double[] { x / l, y / l, z / l };
        }
    }

    /** Matter Sphere's burst (animatic.exp_frame), u s after it; its radius is the effect's size (3 at first). */
    private void explosion(Matter.Sink s, EntityDMFx e, double u) {
        double R = e.size, k3 = R / 3;
        Burst b = (Burst) memory.get(e);
        if (b == null) {
            memory.put(e, b = new Burst(61L + e.seed, R));
            double g = Matter.ground.below(e.at.x, e.at.y + 0.5, e.at.z);
            b.floor = Double.isNaN(g) ? Double.NEGATIVE_INFINITY : g;
        }
        Vec3d c = e.at.subtract(s.ox, s.oy, s.oz);
        double floor = b.floor - s.oy;
        double ease = WingState.easeOutCubic(Math.min(1, u / 0.35));
        s.glowDisc(c.x - s.cx * 0.5, c.y - s.cy * 0.5, c.z - s.cz * 0.5, 1.4 * (0.6 + 0.4 * ease) * k3, (float) (1 - smooth(u / 0.45)));
        s.glowDisc(c.x - s.cx * 0.9, c.y - s.cy * 0.9, c.z - s.cz * 0.9, 3.4 * (0.5 + 0.5 * ease) * k3,
                (float) (0.45 * (1 - smooth(u / 0.8))));
        // the spray: a shell of flakes thrown out, that comes apart in the air and falls
        double late = Math.max(0, u - 0.35), fall = Math.max(0, u - 0.3);
        for (int i = 0; i < Burst.SPRAY; ++i) {
            int o = 11 * i;
            double life = b.spray[o + 5];
            if (u > life) {
                continue;
            }
            double dd = b.spray[o + 3], out = dd * ease * (1 + 0.15 * late);
            double px = c.x + b.spray[o] * out + b.spray[o + 8] * 0.9 * late;
            double py = c.y + b.spray[o + 1] * out + b.spray[o + 9] * 0.9 * late - 1.2 * b.spray[o + 7] * fall * fall;
            double pz = c.z + b.spray[o + 2] * out + b.spray[o + 10] * 0.9 * late;
            py = Math.max(floor + 0.04, py);
            fr.seed(b.spray[o + 6], s.frame);
            Matter.Sink.tilted(b.spray[o], b.spray[o + 1], b.spray[o + 2], fr, 1.3, tmp);
            float a = (float) ((0.6 + 0.4 * dd / R) * Math.min(1, (life - u) / (0.4 * life)));
            s.flake(px, py, pz, tmp[0], tmp[1], tmp[2], b.spray[o + 4], fr, 0.05, a, a);
        }
        // loose feathers thrown out, tumbling
        for (int i = 0; i < Burst.LOOSE; ++i) {
            int o = 11 * i;
            double life = b.loose[o + 5];
            if (u > life) {
                continue;
            }
            double dist = b.loose[o + 3];
            double px = c.x + b.loose[o] * dist * ease, py = c.y + b.loose[o + 1] * dist * ease - 0.5 * late * late,
                    pz = c.z + b.loose[o + 2] * dist * ease;
            if (py < floor + 0.1) {
                continue;
            }
            looseFeather(s, b.loose, o, u, px, py, pz, (float) Math.min(1, (life - u) / (0.4 * life)));
        }
        // the first instant: lines thrown out from the impact
        if (u < 0.25) {
            double q0 = 0.1 + 0.7 * ease, q1 = 0.4 + 0.6 * ease;
            for (int i = 0; i < Burst.RAYS; ++i) {
                double vx = b.rays[3 * i] * R, vy = b.rays[3 * i + 1] * R, vz = b.rays[3 * i + 2] * R;
                for (int q = 0; q <= 8; ++q) {
                    double t = q0 + (q1 - q0) * q / 8;
                    line[3 * q] = c.x + vx * t;
                    line[3 * q + 1] = c.y + vy * t;
                    line[3 * q + 2] = c.z + vz * t;
                }
                s.streak(Matter.SOLID, line, 9, 0.014, (float) (0.6 * (1 - u / 0.25)), 1, 1, 1, 0.8);
            }
        }
    }

    /**
     * One loose feather of the burst at p (redesign2.feather_on, flakes_from): a line-B feather 0.11 wide pointing along
     * its direction turned round its axis by its spin, a few flakes breaking off its trailing edge; faded by k.
     */
    private void looseFeather(Matter.Sink s, double[] L, int o, double u, double px, double py, double pz, float k) {
        // its direction d: v turned round axis by spin u (Rodrigues); its vanes along a = d x axis
        double vx = L[o], vy = L[o + 1], vz = L[o + 2], kx = L[o + 6], ky = L[o + 7], kz = L[o + 8];
        double ang = L[o + 9] * u, c = Math.cos(ang), sn = Math.sin(ang), dot = vx * kx + vy * ky + vz * kz;
        double dx = vx * c + (ky * vz - kz * vy) * sn + kx * dot * (1 - c);
        double dy = vy * c + (kz * vx - kx * vz) * sn + ky * dot * (1 - c);
        double dz = vz * c + (kx * vy - ky * vx) * sn + kz * dot * (1 - c);
        double ax = dy * kz - dz * ky, ay = dz * kx - dx * kz, az = dx * ky - dy * kx, al = Math.sqrt(ax * ax + ay * ay + az * az);
        if (al <= 0.1) {
            if (Math.abs(dx) < 0.6) {
                ax = 0;
                ay = dz;
                az = -dy;
            } else {
                ax = -dz;
                ay = 0;
                az = dx;
            }
            al = Math.sqrt(ax * ax + ay * ay + az * az);
        }
        ax /= al;
        ay /= al;
        az /= al;
        double len = L[o + 4], w = 0.11;
        double[] f = feather;
        for (int j = 0; j < 3; ++j) {
            f[3 * j] = px + dx * len * j / 2;
            f[3 * j + 1] = py + dy * len * j / 2;
            f[3 * j + 2] = pz + dz * len * j / 2;
            f[9 + 3 * j] = ax;
            f[10 + 3 * j] = ay;
            f[11 + 3 * j] = az;
        }
        f[18] = w;
        f[19] = len;
        Rand r = fr.seed((long) L[o + 10]);
        s.feather(f, 0, 0, r.uniform(0, 6.28), k, 10);
        // its flakes (redesign2.flakes_from, 4 of them)
        double nx = dy * az - dz * ay, ny = dz * ax - dx * az, nz = dx * ay - dy * ax, nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= nl;
        ny /= nl;
        nz /= nl;
        for (int q = 0; q < 4; ++q) {
            double t = Math.pow(r.uniform(0.25, 1.0), 0.7);
            double x = r.next() < 0.55 ? r.uniform(-0.6, 0.4) : r.uniform(-1.4, -0.5);
            double drift = Math.max(0, -x - 0.6), dk = Math.min(1, drift);
            double cx = px + dx * len * t + ax * w * x, cy = py + dy * len * t + ay * w * x, cz = pz + dz * len * t + az * w * x;
            double off = r.uniform(-0.01, 0.02);
            cx += nx * off + r.gauss() * 0.04 * drift;
            cy += ny * off + r.gauss() * 0.04 * drift;
            cz += nz * off + r.gauss() * 0.04 * drift;
            double rr = r.uniform(0.010, 0.026) * (1 - 0.4 * dk);
            Matter.Sink.tilted(nx, ny, nz, r, 0.9, tmp);
            float a = (float) (k * (1 - 0.5 * dk));
            s.flake(cx, cy, cz, tmp[0], tmp[1], tmp[2], rr, r, 0.07, a, a);
        }
    }

    // ---------------------------------------------------------------- the second version's sparkles

    /** The sparkles and the converging matter (the beetle's, the antimatter ball's): additive light, as in v2. */
    private void v2(EntityDMFx e, double x, double y, double z, float partialTicks) {
        float p = e.progress(partialTicks);
        if (p < 0) {
            return;
        }
        MatterDraw.beginSoft();
        MatterDraw.additive(true);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d origin = e.getLerpedPos(partialTicks);
        GL11.glTranslated(-origin.x, -origin.y, -origin.z); // world coordinates from here
        Vector3f cam = MatterDraw.camera();
        double time = (e.age + partialTicks) / 20.0;
        if (e.kind == EntityDMFx.SPARKLE) {
            sparkle(e, p, cam, time);
        } else {
            converge(e, p, cam, time);
        }
        GL11.glPopMatrix();
        MatterDraw.end();
    }

    private static void sparkle(EntityDMFx e, float p, Vector3f cam, double time) {
        int n = 6 + (int) (e.size * 10);
        for (int i = 0; i < n; ++i) {
            double th = MatterDraw.hash(e.seed + i) * Math.PI, ph = MatterDraw.hash(e.seed + i + 50) * Math.PI * 2;
            Vec3d dir = new Vec3d(Math.sin(th) * Math.cos(ph), Math.cos(th) * 0.6 + 0.3, Math.sin(th) * Math.sin(ph));
            float twinkle = (float) (0.5 + 0.5 * Math.sin(time * 10 + i));
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, e.at.add(dir.multiply(e.size * 0.9 * p)), 0.18 * e.size + 0.08,
                    time * 3 + i, 1, 1, 1, twinkle * (1 - p));
        }
        MatterDraw.billboard(MatterDraw.GLOW, cam, e.at, e.size * 1.2 * (1 - p), 0, 1, 1, 1, 0.6f * (1 - p));
    }

    /** Matter gathering at a point (the creation of the beetle), then a flash. */
    private static void converge(EntityDMFx e, float p, Vector3f cam, double time) {
        for (int i = 0; i < 28; ++i) {
            double a = i * 2.399 + p * 7, r = 2.6 * (1 - p) * (0.6 + 0.4 * MatterDraw.hash(e.seed + i));
            double yy = (MatterDraw.hash(e.seed + i + 70) - 0.5) * 2.4 * (1 - p);
            Vec3d at = e.at.add(Math.cos(a) * r, yy, Math.sin(a) * r);
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, at, 0.3, time * 3 + i, 1, 1, 1, Math.min(1, p * 4));
        }
        if (p > 0.75) {
            float f = (p - 0.75f) / 0.25f;
            MatterDraw.billboard(MatterDraw.GLOW, cam, e.at, 4.5 * f, 0, 1, 1, 1, 1 - f);
        }
    }

}
