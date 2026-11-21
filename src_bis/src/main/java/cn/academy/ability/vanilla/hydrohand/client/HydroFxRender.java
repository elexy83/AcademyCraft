package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroFx;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Draws the short effects of Hydro Hand (client only). Everything is computed in world coordinates, then drawn
 * relative to the effect entity.
 */
public class HydroFxRender extends LegacyEntityRender<EntityHydroFx> {

    public HydroFxRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityHydroFx e, double x, double y, double z, float yaw, float partialTicks) {
        float p = e.progress(partialTicks);
        if (p < 0) {
            return;
        }
        WaterDraw.begin();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d origin = e.getLerpedPos(partialTicks);
        GL11.glTranslated(-origin.x, -origin.y, -origin.z); // world coordinates from here
        Vector3f cam = WaterDraw.camera();
        double time = e.age + partialTicks;
        switch (e.kind) {
            case EntityHydroFx.STRIKE -> strike(e, p, partialTicks, cam, time);
            case EntityHydroFx.TRAVEL -> travel(e, p, partialTicks, cam, time);
            case EntityHydroFx.SPLASH -> splash(e.to, e.size, p, e.seed, cam);
            case EntityHydroFx.DROP -> drop(e, time, cam);
            case EntityHydroFx.BURST -> burst(e, p, partialTicks, cam, time);
            case EntityHydroFx.FALL -> fall(e, p, cam, time);
            default -> {}
        }
        GL11.glPopMatrix();
        WaterDraw.end();
    }

    private static Vec3d center(Entity e, float partialTicks) {
        return e.getLerpedPos(partialTicks).add(0, e.getHeight() * 0.6, 0);
    }

    private static Vec3d bezier(Vec3d a, Vec3d c, Vec3d b, double t) {
        double u = 1 - t;
        return a.multiply(u * u).add(c.multiply(2 * u * t)).add(b.multiply(t * t));
    }

    /** A point at the player's side, at a height and side given by the seed. */
    private static Vec3d launch(Vec3d feet, double yaw, int seed) {
        double side = WaterDraw.hash(seed) < 0.5 ? -1 : 1;
        double a = Math.toRadians(yaw) + side * (1.2 + 0.5 * WaterDraw.hash(seed + 1));
        return feet.add(-Math.sin(a) * 0.75, 0.9 + 1.3 * WaterDraw.hash(seed + 2), Math.cos(a) * 0.75);
    }

    /**
     * A serpent leaving its orbit, swooping through the target from the side (the hit, at half the effect: the server
     * hurts the target then) and looping back to the player. The whole serpent travels, its body following its head.
     */
    private static void strike(EntityHydroFx e, float p, float partialTicks, Vector3f cam, double time) {
        if (e.player == null) {
            return;
        }
        Vec3d start = launch(e.player.getLerpedPos(partialTicks), e.player.getYaw(partialTicks), e.seed);
        Vec3d target = e.target != null ? center(e.target, partialTicks) : e.to;
        Vec3d dir = target.subtract(start);
        double dist = dir.length();
        if (dist < 0.5) {
            return;
        }
        dir = dir.multiply(1 / dist);
        Vec3d side = dir.crossProduct(new Vec3d(0, 1, 0));
        side = side.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : side.normalize();
        if (WaterDraw.hash(e.seed + 4) < 0.5) {
            side = side.multiply(-1);
        }
        double swing = Math.min(2.2, 0.6 + dist * 0.2);
        // Out from the orbit, in from the side through the target, out the other side, and back in a loop
        Vec3d[] way = {
                start,
                start.add(side.multiply(swing * 0.7)).add(dir.multiply(dist * 0.3)).add(0, 0.5, 0),
                target.subtract(dir.multiply(1.3)).add(side.multiply(swing * 0.55)).add(0, 0.2, 0),
                target,
                target.add(dir.multiply(1.5)).subtract(side.multiply(swing * 0.5)).add(0, 0.5, 0),
                start.lerp(target, 0.45).subtract(side.multiply(swing)).add(0, 1.4, 0),
                start
        };
        int per = 10, n = (way.length - 1) * per + 1;
        Vec3d[] path = new Vec3d[n];
        double[] len = new double[n];
        for (int seg = 0; seg < way.length - 1; ++seg) {
            for (int q = 0; q < per; ++q) {
                path[seg * per + q] = catmullRom(way, seg, q / (double) per);
            }
        }
        path[n - 1] = start;
        for (int i = 1; i < n; ++i) {
            len[i] = len[i - 1] + path[i].distanceTo(path[i - 1]);
        }
        double hit = len[3 * per], total = len[n - 1];
        // Accelerating to the hit, slowing down on the way back
        double head = p < 0.5 ? hit * Math.pow(p * 2, 1.25) : hit + (total - hit) * (1 - Math.pow(1 - (p - 0.5) * 2, 1.6));
        double body = 1.8;
        int k = 14;
        Vec3d[] pts = new Vec3d[k + 1];
        double[] radii = new double[k + 1];
        for (int j = 0; j <= k; ++j) {
            double s = j / (double) k;
            pts[j] = along(path, len, head - body * s);
            radii[j] = 0.13 * Math.pow(1 - s, 0.75);
        }
        WaterDraw.tube(pts, radii, cam, 0.82f, -time * 0.4);
    }

    /** Catmull-Rom spline through the points, on the segment [i, i + 1]. */
    private static Vec3d catmullRom(Vec3d[] w, int i, double t) {
        Vec3d p0 = w[Math.max(0, i - 1)], p1 = w[i], p2 = w[i + 1], p3 = w[Math.min(w.length - 1, i + 2)];
        double t2 = t * t, t3 = t2 * t;
        return p1.multiply(2).add(p2.subtract(p0).multiply(t))
                .add(p0.multiply(2).subtract(p1.multiply(5)).add(p2.multiply(4)).subtract(p3).multiply(t2))
                .add(p1.multiply(3).subtract(p0).subtract(p2.multiply(3)).add(p3).multiply(t3))
                .multiply(0.5);
    }

    /** The point at the given arc length along a sampled path. */
    private static Vec3d along(Vec3d[] path, double[] len, double at) {
        if (at <= 0) {
            return path[0];
        }
        int last = path.length - 1;
        if (at >= len[last]) {
            return path[last];
        }
        int i = 1;
        while (len[i] < at) {
            ++i;
        }
        double seg = len[i] - len[i - 1];
        return path[i - 1].lerp(path[i], seg < 1e-9 ? 0 : (at - len[i - 1]) / seg);
    }

    /** Serpents flying between the player and a point (to it, or back from it when e.back). */
    private static void travel(EntityHydroFx e, float p, float partialTicks, Vector3f cam, double time) {
        Vec3d chest = e.player != null ? e.player.getLerpedPos(partialTicks).add(0, 1.3, 0) : e.from;
        Vec3d a = e.back ? e.to : chest, b = e.back ? chest : e.to;
        double eased = p * p * (3 - 2 * p);
        for (int i = 0; i < e.count; ++i) {
            double side = (i - (e.count - 1) / 2.0) * 0.9;
            Vec3d dir = b.subtract(a);
            Vec3d lateral = dir.crossProduct(new Vec3d(0, 1, 0));
            lateral = lateral.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : lateral.normalize();
            Vec3d ctrl = a.lerp(b, 0.5).add(0, 1.2 + 0.25 * dir.length() * 0.1, 0).add(lateral.multiply(side));
            int k = 10;
            Vec3d[] pts = new Vec3d[k + 1];
            double[] radii = new double[k + 1];
            for (int j = 0; j <= k; ++j) {
                double s = Math.max(0, eased - 0.3 * j / k);
                pts[j] = bezier(a, ctrl, b, s);
                radii[j] = 0.12 * Math.pow(1 - j / (double) k, 0.75);
            }
            float alpha = 0.8f * (float) Math.min(1, (1 - p) * 6);
            WaterDraw.tube(pts, radii, cam, alpha, -time * 0.25);
        }
    }

    /** A ring of foam and droplets thrown out and falling back. */
    private static void splash(Vec3d at, float size, float p, int seed, Vector3f cam) {
        WaterDraw.ring(at.add(0, -0.2 * size, 0), size * (0.3 + 0.9 * p), 0.7f * (1 - p), seed * 37);
        int n = 8 + (int) (size * 6);
        for (int i = 0; i < n; ++i) {
            double a = Math.PI * 2 * (i + WaterDraw.hash(seed + i)) / n;
            double speed = size * (0.8 + 0.6 * WaterDraw.hash(seed + i * 7 + 1));
            double up = 1.2 + 1.2 * WaterDraw.hash(seed + i * 13 + 2);
            Vec3d d = new Vec3d(Math.cos(a) * speed * p, (up * p - 2.6 * p * p) * size * 0.7, Math.sin(a) * speed * p);
            WaterDraw.droplet(cam, at.add(d), 0.09 + 0.06 * size, 0.85f * (1 - p));
        }
    }

    /** A rain drop pulled down to its target, then its small splash. */
    private static void drop(EntityHydroFx e, double time, Vector3f cam) {
        double flight = Math.max(1, e.life - 6);
        double q = Math.min(1, (time - e.delay) / flight);
        Vec3d dir = e.to.subtract(e.from);
        Vec3d head = e.from.add(dir.multiply(q));
        if (q < 1) {
            Vec3d tail = head.subtract(dir.normalize().multiply(1.4));
            WaterDraw.streak(cam, tail, head, 0.09, 0.85f);
        } else {
            float after = (float) Math.min(1, (time - e.delay - flight) / 6);
            splash(e.to, 0.45f, after, e.seed, cam);
        }
    }

    /** Water spiralling out of the hand into serpents (summon), or back into the bucket (e.back). */
    private static void burst(EntityHydroFx e, float p, float partialTicks, Vector3f cam, double time) {
        if (e.player == null) {
            return;
        }
        Vec3d feet = e.player.getLerpedPos(partialTicks);
        double yaw = Math.toRadians(e.player.getYaw(partialTicks));
        Vec3d hand = feet.add(-Math.sin(yaw) * 0.45 + Math.cos(yaw) * 0.35, 1.0, Math.cos(yaw) * 0.45 + Math.sin(yaw) * 0.35);
        double grow = e.back ? 1 - p : p;
        for (int i = 0; i < 3; ++i) {
            int k = 12;
            Vec3d[] pts = new Vec3d[k + 1];
            double[] radii = new double[k + 1];
            for (int j = 0; j <= k; ++j) {
                double s = grow * (1 - j / (double) k);
                double a = i * Math.PI * 2 / 3 + s * 5 + time * 0.2;
                double r = 0.15 + 1.0 * s;
                pts[j] = hand.add(Math.cos(a) * r, s * 1.3 - 0.2, Math.sin(a) * r);
                radii[j] = 0.11 * Math.pow(1 - j / (double) k, 0.75);
            }
            WaterDraw.tube(pts, radii, cam, 0.75f * (float) Math.min(1, (1 - p) * 4), -time * 0.3);
        }
        WaterDraw.ring(feet.add(0, 0.05, 0), 0.6 + 0.8 * p, 0.5f * (1 - p), time * 9);
    }

    /** The serpents falling apart: drops falling from their heights, a splash at the feet. */
    private static void fall(EntityHydroFx e, float p, Vector3f cam, double time) {
        for (int i = 0; i < 24; ++i) {
            double a = WaterDraw.hash(e.seed + i) * Math.PI * 2, r = 0.9 + 0.4 * WaterDraw.hash(e.seed + i + 50);
            double h0 = 0.85 + 1.4 * WaterDraw.hash(e.seed + i + 100);
            double t = time / 20.0;
            double yy = Math.max(0.05, h0 - 4.9 * t * t);
            WaterDraw.droplet(cam, e.from.add(Math.cos(a) * r, yy, Math.sin(a) * r), 0.13, 0.8f * (1 - p));
        }
        WaterDraw.ring(e.from.add(0, 0.05, 0), 0.8 + 1.4 * p, 0.6f * (1 - p), e.seed);
    }

}
