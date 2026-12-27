package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.liquidshadow.entity.EntityLSFx;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the short effects of Liquid Shadow in liquid chrome (client only, LiquidShapes). Computed in world coordinates,
 * drawn relative to the effect entity:
 * <ul>
 *     <li>splash: drops thrown out, stretched along their flight, falling</li>
 *     <li>travel: a stream of liquid flying back to its owner (a recovered weapon), drops trailing</li>
 *     <li>ring: the slam of the hammer: a crown of liquid rising around the impact, a wave spreading, a puddle,
 *     drops</li>
 *     <li>streak: to the sky, a jet of liquid shooting up; down, a needle of Spike Rain falling, planted in the ground
 *     for a moment, then melting into a little puddle</li>
 *     <li>puddle: what is left of a clone melted (its death), shrinking into the ground</li>
 * </ul>
 */
public class LSFxRender extends LegacyEntityRender<EntityLSFx> {

    public LSFxRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    private static double hash(int n) {
        double s = Math.sin(n * 12.9898 + 3.71) * 43758.5453;
        return s - Math.floor(s);
    }

    private static Vec3d center(Entity e, float partialTicks) {
        return e.getLerpedPos(partialTicks).add(0, e.getHeight() * 0.6, 0);
    }

    private static double[] a(Vec3d v) {
        return new double[] { v.x, v.y, v.z };
    }

    @Override
    public void doRender(EntityLSFx e, double x, double y, double z, float yaw, float partialTicks) {
        float p = e.progress(partialTicks);
        double time = (e.age + partialTicks) / 20.0;
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d origin = e.getLerpedPos(partialTicks);
        GL11.glTranslated(-origin.x, -origin.y, -origin.z); // world coordinates from here
        double dist = new Vec3d(x, y, z).length();
        LiquidShapes.Sink sink = LiquidMetal.sink(currentVertexConsumers, currentLight, LiquidMetal.outlineWidth(dist));
        switch (e.kind) {
            case EntityLSFx.SPLASH -> splash(sink, e.from, e.size, p, e.seed);
            case EntityLSFx.TRAVEL -> travel(sink, e, p, partialTicks, time);
            case EntityLSFx.RING -> ring(sink, e, p, time);
            case EntityLSFx.STREAK -> streak(sink, e, partialTicks, time);
            case EntityLSFx.PUDDLE -> puddle(sink, e, partialTicks, time);
            case EntityLSFx.BURST -> burst(e, time);
            default -> {}
        }
        GL11.glPopMatrix();
    }

    /** White streaks bursting out of a blow (a clone's javelin through a foe, into a block), for 0.1 s: Flash. */
    private void burst(EntityLSFx e, double time) {
        if (!Flash.bursting(time, 0)) {
            return;
        }
        Vector3f eye = LiquidMetal.camera();
        Flash.burst(Flash.buffer(currentVertexConsumers), new Matrix4f(GL11.getMatrices().peek().getPositionMatrix()),
                a(e.from), time, 0, e.flight, e.size, e.reach, e.width, new double[] { eye.x, eye.y, eye.z });
    }

    /** Drops thrown out and falling, stretched along their flight. */
    private static void splash(LiquidShapes.Sink sink, Vec3d at, float size, float p, int seed) {
        int n = 6 + (int) (size * 8);
        for (int i = 0; i < n; ++i) {
            double ang = Math.PI * 2 * (i + hash(seed + i)) / n;
            double speed = size * (0.7 + 0.6 * hash(seed + i * 7));
            double up = 1.0 + 1.2 * hash(seed + i * 13);
            double h = (up * p - 2.4 * p * p) * size * 0.8, dh = (up - 4.8 * p) * size * 0.8;
            double cx = Math.cos(ang), cz = Math.sin(ang);
            double[] pos = { at.x + cx * speed * p, at.y + h, at.z + cz * speed * p };
            double[] vel = { cx * speed, dh, cz * speed };
            double r = (0.055 + 0.035 * size) * (1 - p * 0.7);
            LiquidShapes.drop(sink, pos, vel, r, 1 + 0.8 * Math.min(1, Math.sqrt(vel[0] * vel[0] + vel[1] * vel[1] + vel[2] * vel[2]) / 2));
        }
    }

    /** A stream flying back to its owner along an arc, drops trailing. */
    private static void travel(LiquidShapes.Sink sink, EntityLSFx e, float p, float partialTicks, double time) {
        Vec3d to = e.target != null ? center(e.target, partialTicks) : e.to;
        double eased = p * p * (3 - 2 * p);
        Vec3d mid = e.from.lerp(to, 0.5).add(0, 1.0 + 0.1 * e.from.distanceTo(to), 0);
        int n = 7;
        double[][] pts = new double[n][];
        for (int j = 0; j < n; ++j) {
            double s = Math.max(0, eased - 0.045 * j), u = 1 - s;
            Vec3d q = e.from.multiply(u * u).add(mid.multiply(2 * u * s)).add(to.multiply(s * s));
            pts[j] = a(q);
        }
        LiquidShapes.stream(sink, pts, n, 0.11 * (1 - 0.4 * p) + 0.03, 0.02);
        for (int k = 0; k < 2; ++k) {
            double s = Math.max(0, eased - 0.36 - 0.07 * k), u = 1 - s;
            Vec3d q = e.from.multiply(u * u).add(mid.multiply(2 * u * s)).add(to.multiply(s * s));
            LiquidShapes.drop(sink, a(q), new double[] { pts[0][0] - q.x, pts[0][1] - q.y, pts[0][2] - q.z }, 0.03 - 0.008 * k, 1.8);
        }
    }

    /** The slam of the hammer: a crown of liquid rising around the impact and falling, a wave spreading, drops. */
    private static void ring(LiquidShapes.Sink sink, EntityLSFx e, float p, double time) {
        double r = 0.5 + (e.size - 0.5) * (1 - Math.pow(1 - p, 2));
        double[] c = a(e.from.add(0, 0.02, 0));
        double rise = Math.sin(Math.PI * Math.min(1, p * 1.4));
        LiquidShapes.crown(sink, new double[] { c[0], c[1], c[2] }, 0.45 + 0.5 * p, 0.55 * rise, 18, e.seed);
        LiquidShapes.ringWave(sink, c, r, 0.12 * (1 - p) + 0.025, time);
        LiquidShapes.puddle(sink, c, 0.55 * (1 - p * 0.6), 0.03 * (1 - p), time, 0.1);
        splash(sink, e.from.add(0, 0.2, 0), 1.4f, p, e.seed);
    }

    /**
     * To the sky (to above from): a jet shooting up. Down: a needle falling, planted in the ground (tilted a little)
     * for a moment, then melting into a little puddle.
     */
    private static void streak(LiquidShapes.Sink sink, EntityLSFx e, float partialTicks, double time) {
        double flight = Math.max(1, e.flight);
        double age = e.age + partialTicks;
        double q = Math.min(1, age / flight);
        Vec3d dir = e.to.subtract(e.from);
        if (e.to.y > e.from.y) {
            // the jet to the sky: a drop with a long thinning tail
            Vec3d head = e.from.add(dir.multiply(q * q * (3 - 2 * q) * 0.6 + q * 0.4));
            Vec3d back = dir.normalize();
            double[][] pts = new double[6][];
            for (int k = 0; k < 6; ++k) {
                pts[k] = a(head.subtract(back.multiply(0.5 * k * (0.3 + q))));
            }
            LiquidShapes.stream(sink, pts, 6, 0.07, 0.012);
            if (age < 4) {
                splash(sink, e.from, 0.3f, (float) (age / 4), e.seed);
            }
            return;
        }
        // a needle of Spike Rain (the model of the sheet: a fine pin, a drop for a head), its tip first
        double tilt = 0.16;
        Vec3d fall = dir.normalize().add((hash(e.seed) - 0.5) * 2 * tilt, 0, (hash(e.seed + 3) - 0.5) * 2 * tilt).normalize();
        double k = 0.8 + 0.3 * hash(e.seed + 5);
        double[] up = a(fall.negate());
        if (q < 1) {
            NEEDLE_POSE.set(a(e.from.add(dir.multiply(q))), up, LiquidShapes.perp(up), k);
            sink.model(LiquidModel.get(LiquidModel.NEEDLE), NEEDLE_POSE, null);
            return;
        }
        double after = age - flight;
        double melt = Math.max(0, Math.min(1, (after - 22) / 12));
        // planted, its tip a little in the ground (models_b.rain_scene); melting, it sinks into its puddle
        if (melt < 1) {
            NEEDLE_POSE.set(a(e.to.add(fall.multiply(0.08))), up, LiquidShapes.perp(up), k);
            SINK.melt = melt;
            sink.model(LiquidModel.get(LiquidModel.NEEDLE), NEEDLE_POSE, melt > 0 ? SINK : null);
        }
        double pr = 0.07 + 0.12 * melt * (1 - Math.max(0, (after - 34) / 6));
        if (after < 40) {
            LiquidShapes.puddle(sink, a(e.to.add(0, 0.004, 0)), Math.max(0.02, pr), 0.012 + 0.01 * melt, time, 0.15);
        }
        if (after < 5) {
            splash(sink, e.to.add(0, 0.05, 0), 0.35f, (float) (after / 5), e.seed);
        }
    }

    private static final LiquidModel.Pose NEEDLE_POSE = new LiquidModel.Pose();
    private static final Sinking SINK = new Sinking();

    /** A needle melting: it shortens toward its tip (in the ground) and swells a little. */
    private static final class Sinking implements LiquidModel.Deform {

        double melt;

        @Override
        public void apply(float x, float y, float z, float[] out) {
            double w = 1 + 0.6 * melt;
            out[0] = (float) (x * w);
            out[1] = (float) (y * w);
            out[2] = (float) (z * (1 - 0.92 * melt));
        }

    }

    /** What is left of a melted clone: its puddle, shrinking into the ground (after its death animation). */
    private static void puddle(LiquidShapes.Sink sink, EntityLSFx e, float partialTicks, double time) {
        double age = e.age + partialTicks;
        if (age < 20) {
            return; // the clone itself melts into it (CloneRender)
        }
        double k = Math.min(1, (age - 20) / Math.max(1, e.life - 20));
        double r = 0.69 * (1 - k * k), h = 0.04 * (1 - k);
        LiquidShapes.puddle(sink, a(e.from.add(0, 0.003, 0)), r, Math.max(0.006, h), time, 0.1);
    }

}
