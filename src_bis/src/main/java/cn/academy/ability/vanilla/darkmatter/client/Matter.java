package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.DoubleSupplier;

/**
 * Dark Matter's matter drawn in the game (client only), as the approved sheets and clips draw it (line B « plumes et
 * éclats », POWER_DESIGN.md § 10; tools/darkmatter/redesign.py, redesign2.py, animatic.py): thin white cards coloured
 * per vertex with the anime's measured whites (TONES), shaded by one light fixed to the player (from above, a little
 * behind: WING_LIGHT), soft white light facing the camera, and small shards (flakes) that glitter.
 * <p>
 * A Sink gathers what is drawn, in world coordinates from its origin, in the sheets' two batches: the matter (blended,
 * it writes the depth: the feathers hide what is behind them) and the light over it (blended, no depth). Both are full
 * bright (the anime's wings shine) and sorted far to near by the game, as the sheets' renders composite them; no alpha
 * test, the soft edges fade to nothing.
 */
public final class Matter {

    private Matter() {}

    private static RenderLayer layer(String name, boolean depth) {
        return RenderLayer.of("academy_matter_" + name, VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS,
                262144, false, true, RenderLayer.MultiPhaseParameters.builder()
                        .program(RenderPhase.LIGHTNING_PROGRAM)
                        .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                        .writeMaskState(depth ? RenderPhase.ALL_MASK : RenderPhase.COLOR_MASK)
                        .cull(RenderPhase.DISABLE_CULLING)
                        .build(false));
    }

    /** The matter (the sheets' batch b) and the light over it (their batch glow). */
    static final int SOLID = 0, GLOW = 1;
    private static final RenderLayer[] LAYERS = { layer("solid", true), layer("glow", false) };

    /** The anime's whites (Index III E06, sRGB; § 10.1): the deepest shade, shade, mid, light, white. */
    private static final float[][] TONES = { { 168, 176, 179 }, { 186, 197, 199 }, { 214, 222, 223 }, { 236, 241, 241 },
            { 251, 252, 252 } };
    /** The light's white. */
    static final float GR = 242 / 255f, GG = 248 / 255f, GB = 250 / 255f;
    /** The feathers' layers are lighter the higher they are (redesign.feather_A). */
    private static final double[] LAY = { 0, 0, 0.05, 0.1, 0.12, 0.15 };
    /** WING_LIGHT in the player's space (x his left, y up, z his front): from above, a little behind and his left. */
    static final double LX = 0.30 / 0.99905, LY = 0.84 / 0.99905, LZ = -0.45 / 0.99905;

    /** The colour of a white surface at brightness v (0 the deepest shade, 1 white), as measured. */
    static void tone(double v, float[] out) {
        v = Math.min(1, Math.max(0, v)) * 4;
        int i = Math.min(3, (int) v);
        float t = (float) (v - i);
        for (int c = 0; c < 3; ++c) {
            out[c] = (TONES[i][c] + (TONES[i + 1][c] - TONES[i][c]) * t) / 255f;
        }
    }

    static double smooth(double x) {
        x = x < 0 ? 0 : x > 1 ? 1 : x;
        return x * x * (3 - 2 * x);
    }

    /** 1 between t0 and t1, easing in and out over rise (animatic.py bump). */
    static double bump(double t, double t0, double t1, double rise) {
        return smooth((t - t0) / rise) * (1 - smooth((t - t1) / rise));
    }

    /**
     * The ground under a point of the world: the top of the first block that stops a body, from the point's block down
     * to 6 blocks under it (NaN: none). The offline previews give their own.
     */
    public static Flakes.Ground ground = (x, y, z) -> {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) {
            return Double.NaN;
        }
        BlockPos.Mutable p = new BlockPos.Mutable(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
        for (int i = 0; i < 7; ++i) {
            BlockState s = w.getBlockState(p);
            VoxelShape shape = s.getCollisionShape(w, p);
            if (!shape.isEmpty()) {
                return p.getY() + shape.getMax(Direction.Axis.Y);
            }
            p.move(Direction.DOWN);
        }
        return Double.NaN;
    };

    /** The client time of Dark Matter's drawings (the offline previews set their own). */
    public static DoubleSupplier clock = GameTimer::getTime;

    /**
     * A point of feather i of a wing (its feathers f laid out as WingRig.Wing#f; into out at o): u along it, x across it (-1 its trailing edge, 1 its leading
     * edge), as animatic.py edge_point.
     */
    static void edgePoint(double[] f, int i, double u, double x, double[] out, int o) {
        int b = i * WingRig.STRIDE;
        double prof = (0.35 + 0.65 * smooth(u / 0.24)) * Math.pow(1 - smooth((u - 0.5) / 0.5), 0.8);
        double k = f[b + 18] * prof * x;
        double iu = 1 - u;
        int a = u < 0.5 ? b + 9 : b + 12;
        double m = u < 0.5 ? 2 * u : 2 * (u - 0.5);
        double ax = f[a] + (f[a + 3] - f[a]) * m, ay = f[a + 1] + (f[a + 4] - f[a + 1]) * m, az = f[a + 2] + (f[a + 5] - f[a + 2]) * m;
        double al = Math.sqrt(ax * ax + ay * ay + az * az);
        if (al > 1e-12) {
            ax /= al;
            ay /= al;
            az /= al;
        }
        for (int c = 0; c < 3; ++c) {
            double p0 = f[b + c], p2 = f[b + 6 + c], q = 2 * f[b + 3 + c] - (p0 + p2) / 2;
            out[o + c] = iu * iu * p0 + 2 * u * iu * q + u * u * p2 + (c == 0 ? ax : c == 1 ? ay : az) * k;
        }
    }

    // ---------------------------------------------------------------- the 6A ball (Matter Sphere)

    /** The ball's flakes (animatic.py ball_flakes): u, arm, z, jit, size, arrive, s, f, fu, seed. */
    static final int BALL_N = 2300, BALL_STRIDE = 10;
    static final double[] BALL = new double[BALL_N * BALL_STRIDE];
    /** The ball turns (radians a second); its flakes take TRAVEL seconds to come from the wings. */
    static final double BALL_SPIN = 2.2, TRAVEL = 0.3;

    static {
        Rand r = new Rand(51);
        for (int i = 0; i < BALL_N; ++i) {
            int o = i * BALL_STRIDE;
            boolean shell = r.next() < 0.75;
            BALL[o] = shell ? r.uniform(0.86, 1.0) : Math.pow(r.next(), 0.6) * 0.85;
            BALL[o + 1] = r.below(3);
            BALL[o + 2] = r.uniform(-1, 1);
            BALL[o + 3] = r.gauss() * 0.22;
            BALL[o + 4] = r.uniform(0.014, 0.028);
            BALL[o + 5] = 0.42 + 0.38 * Math.pow(r.next(), 0.9);
            BALL[o + 6] = r.next() < 0.5 ? 1 : -1;
            BALL[o + 7] = r.below(23);
            BALL[o + 8] = r.uniform(0.5, 1.0);
            BALL[o + 9] = r.uniform(0, 100);
        }
    }

    // ---------------------------------------------------------------- what is drawn in a render call

    public static final class Sink {

        private final float[][] data = new float[2][];
        private final int[] count = new int[2];
        /** The origin (world) everything is given from. */
        public double ox, oy, oz;
        /** The eye (from the origin), the direction the camera looks along (the clips' cam), its right and its up. */
        double ex, ey, ez, cx, cy, cz, rx, ry, rz, ux, uy, uz;
        /** The light of the matter (unit): WING_LIGHT in the space of the player it belongs to. */
        double lx = LX, ly = LY, lz = LZ;
        /** Multiplies the opacity of what is gathered from now on. */
        public float alpha = 1;
        /** Matter nearer than this to the eye fades away (in first person), 0: none. */
        public double nearFade;
        /** The image of the clips (24 a second): the glitter is drawn anew for each. */
        public long frame;
        /** The client time. */
        public double time;
        final Rand tw = new Rand(), fr = new Rand();

        private double[] pa = new double[3 * 128], pb = new double[3 * 128], pc = new double[3 * 128], line = new double[3 * 128];
        private float[] ca = new float[4 * 128], cb = new float[4 * 128], cc = new float[4 * 128];
        private final float[] rgb = new float[3];
        private final double[] tmp = new double[3], tmp2 = new double[3];

        /** Starts gathering an image, given from origin (world) at the client time, seen by the game's camera. */
        public Sink begin(Vec3d origin, double time) {
            return begin(origin, time, MinecraftClient.getInstance().gameRenderer.getCamera());
        }

        public Sink begin(Vec3d origin, double time, Camera cam) {
            count[0] = count[1] = 0;
            alpha = 1;
            nearFade = 0;
            lx = LX;
            ly = LY;
            lz = LZ;
            ox = origin.x;
            oy = origin.y;
            oz = origin.z;
            this.time = time;
            Vec3d p = cam.getPos();
            ex = p.x - ox;
            ey = p.y - oy;
            ez = p.z - oz;
            Vector3f f = cam.getRotation().transform(new Vector3f(0, 0, -1));
            double fl = Math.sqrt(f.x * f.x + f.y * f.y + f.z * f.z);
            cx = f.x / fl;
            cy = f.y / fl;
            cz = f.z / fl;
            // right = look x up (redesign2.glow_disc: cam x Z, or x looking straight up or down), up = right x look
            double qx = -cz, qz = cx, ql = Math.sqrt(qx * qx + qz * qz);
            if (ql < 0.141) {
                rx = 1;
                rz = 0;
            } else {
                rx = qx / ql;
                rz = qz / ql;
            }
            ry = 0;
            ux = ry * cz - rz * cy;
            uy = rz * cx - rx * cz;
            uz = rx * cy - ry * cx;
            frame = (long) Math.floor(time * 24);
            tw.seed(frame, 7919);
            return this;
        }

        /** The light of the matter from now on: WING_LIGHT turned by yaw (degrees, the player's body yaw). */
        public void light(double yaw) {
            double a = Math.toRadians(-yaw), c = Math.cos(a), s = Math.sin(a);
            lx = c * LX + s * LZ;
            ly = LY;
            lz = -s * LX + c * LZ;
        }

        /** The matter's light: WING_LIGHT in the space of its player. */
        public void light(WingRig.Space sp) {
            double[] m = sp.m;
            lx = m[0] * LX + m[1] * LY + m[2] * LZ;
            ly = m[3] * LX + m[4] * LY + m[5] * LZ;
            lz = m[6] * LX + m[7] * LY + m[8] * LZ;
        }

        // ---- gathering

        private void put(int layer, double x, double y, double z, float r, float g, float b, float a) {
            float[] d = data[layer];
            int n = count[layer] * 7;
            if (d == null || n + 7 > d.length) {
                float[] grown = new float[Math.max(7 * 8192, d == null ? 0 : d.length * 2)];
                if (d != null) {
                    System.arraycopy(d, 0, grown, 0, n);
                }
                data[layer] = d = grown;
            }
            if (nearFade > 0) {
                double dx = x - ex, dy = y - ey, dz = z - ez;
                a *= (float) smooth((Math.sqrt(dx * dx + dy * dy + dz * dz) - 0.35 * nearFade) / (0.65 * nearFade));
            }
            d[n] = (float) x;
            d[n + 1] = (float) y;
            d[n + 2] = (float) z;
            d[n + 3] = r;
            d[n + 4] = g;
            d[n + 5] = b;
            d[n + 6] = a * alpha;
            ++count[layer];
        }

        /** Draws what was gathered, with the matrix of the origin. */
        public void flush(VertexConsumerProvider vcp, Matrix4f pose) {
            for (int l = 0; l < LAYERS.length; ++l) {
                if (count[l] == 0) {
                    continue;
                }
                VertexConsumer vc = vcp.getBuffer(LAYERS[l]);
                float[] d = data[l];
                for (int i = 0, n = count[l] * 7; i < n; i += 7) {
                    vc.vertex(pose, d[i], d[i + 1], d[i + 2]).color(d[i + 3], d[i + 4], d[i + 5], Math.min(1, Math.max(0, d[i + 6])));
                }
                count[l] = 0;
            }
        }

        private void need(int n) {
            if (pa.length < 3 * n) {
                int m = Math.max(n, pa.length / 3 * 2);
                pa = new double[3 * m];
                pb = new double[3 * m];
                pc = new double[3 * m];
                ca = new float[4 * m];
                cb = new float[4 * m];
                cc = new float[4 * m];
            }
        }

        private double[] line(int n) {
            if (line.length < 3 * n) {
                line = new double[3 * Math.max(n, line.length / 3 * 2)];
            }
            return line;
        }

        private static void set(double[] p, int j, double x, double y, double z) {
            p[3 * j] = x;
            p[3 * j + 1] = y;
            p[3 * j + 2] = z;
        }

        private static void col(float[] c, int j, float r, float g, float b, float a) {
            c[4 * j] = r;
            c[4 * j + 1] = g;
            c[4 * j + 2] = b;
            c[4 * j + 3] = a;
        }

        private void toneAt(float[] c, int j, double v, float a) {
            tone(v, rgb);
            col(c, j, rgb[0], rgb[1], rgb[2], a);
        }

        private void v(int layer, double[] p, int i, float[] c, int j) {
            put(layer, p[3 * i], p[3 * i + 1], p[3 * i + 2], c[4 * j], c[4 * j + 1], c[4 * j + 2], c[4 * j + 3]);
        }

        /** Quads between two polylines a and b of n points (xyz at 3i), coloured per point (rgba at 4i). */
        void strip(int layer, double[] a, float[] ca, double[] b, float[] cb, int n) {
            for (int j = 0; j + 1 < n; ++j) {
                v(layer, a, j, ca, j);
                v(layer, a, j + 1, ca, j + 1);
                v(layer, b, j + 1, cb, j + 1);
                v(layer, b, j, cb, j);
            }
        }

        /** A triangle, flat colour per corner (a quad whose last corner is its third). */
        void tri(int layer, double ax, double ay, double az, double bx, double by, double bz, double qx, double qy,
                 double qz, float r, float g, float b, float a0, float a1, float a2) {
            put(layer, ax, ay, az, r, g, b, a0);
            put(layer, bx, by, bz, r, g, b, a1);
            put(layer, qx, qy, qz, r, g, b, a2);
            put(layer, qx, qy, qz, r, g, b, a2);
        }

        // ---- the pieces of the sheets

        /** The side of a line along d seen by the camera (d x cam, unit, into out; zero if d is along the view). */
        private void side(double dx, double dy, double dz, double[] out) {
            double sx = dy * cz - dz * cy, sy = dz * cx - dx * cz, sz = dx * cy - dy * cx;
            double l = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (l < 1e-12) {
                out[0] = out[1] = out[2] = 0;
                return;
            }
            out[0] = sx / l;
            out[1] = sy / l;
            out[2] = sz / l;
        }

        /**
         * A line-B feather (redesign.feather_A, look B: width 0.92, torn 0.55): a rounded base, the widest at a third,
         * a rounded point; a narrow leading vane, a broad trailing one torn toward the point; darker at its base and
         * toward its trailing edge, lighter on its leading edge. f at b laid out as WingRig's feathers (3 spine points,
         * the 3 unit vectors across it, its width, its length); phase: where its edge is torn.
         */
        void feather(double[] f, int b, int layer, double phase, float a, int n) {
            if (a <= 0.004f) {
                return;
            }
            final double width = 0.92, torn = 0.55;
            double p0x = f[b], p0y = f[b + 1], p0z = f[b + 2], p2x = f[b + 6], p2y = f[b + 7], p2z = f[b + 8];
            double qx = 2 * f[b + 3] - (p0x + p2x) / 2, qy = 2 * f[b + 4] - (p0y + p2y) / 2, qz = 2 * f[b + 5] - (p0z + p2z) / 2;
            double w = f[b + 18], lay = LAY[layer];
            need(n + 1);
            for (int j = 0; j <= n; ++j) {
                double t = j / (double) n, it = 1 - t;
                double x = it * it * p0x + 2 * t * it * qx + t * t * p2x;
                double y = it * it * p0y + 2 * t * it * qy + t * t * p2y;
                double z = it * it * p0z + 2 * t * it * qz + t * t * p2z;
                int o = t < 0.5 ? b + 9 : b + 12;
                double m = t < 0.5 ? 2 * t : 2 * (t - 0.5);
                double ax = f[o] + (f[o + 3] - f[o]) * m, ay = f[o + 1] + (f[o + 4] - f[o + 1]) * m, az = f[o + 2] + (f[o + 5] - f[o + 2]) * m;
                double al = Math.sqrt(ax * ax + ay * ay + az * az);
                if (al > 1e-12) {
                    ax /= al;
                    ay /= al;
                    az /= al;
                }
                double prof = (0.35 + 0.65 * smooth(t / 0.24)) * Math.pow(1 - smooth((t - 0.5) / 0.5), 0.8);
                double hw = w * prof * width;
                double rag = 1 - torn * (0.5 + 0.5 * Math.sin(phase + 23 * t)) * smooth((t - 0.3) / 0.4);
                double dx = 2 * it * (qx - p0x) + 2 * t * (p2x - qx), dy = 2 * it * (qy - p0y) + 2 * t * (p2y - qy),
                        dz = 2 * it * (qz - p0z) + 2 * t * (p2z - qz);
                double nx = dy * az - dz * ay, ny = dz * ax - dx * az, nz = dx * ay - dy * ax;
                double nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
                double L = nl > 1e-12 ? Math.abs(nx * lx + ny * ly + nz * lz) / nl : 0;
                double along = smooth(t / 0.65);
                double lead = hw * 0.40, trail = hw * 0.60 * rag;
                double lxp = x + ax * lead, lyp = y + ay * lead, lzp = z + az * lead;
                double txp = x - ax * trail, typ = y - ay * trail, tzp = z - az * trail;
                set(pa, j, lxp, lyp, lzp);
                set(pc, j, txp, typ, tzp);
                set(pb, j, (lxp + txp) / 2, (lyp + typ) / 2, (lzp + tzp) / 2);
                toneAt(ca, j, 0.30 + 0.38 * along + 0.25 * L + lay + 0.18, a);
                toneAt(cb, j, 0.22 + 0.45 * along + 0.25 * L + lay, a);
                toneAt(cc, j, 0.10 + 0.40 * along + 0.25 * L + lay - 0.06, a);
            }
            strip(SOLID, pa, ca, pb, cb, n + 1);
            strip(SOLID, pb, cb, pc, cc, n + 1);
        }

        /**
         * The clean band of a wing's leading edge, and the long glowing feather that carries it past the wing's tip, in
         * its soft halo (redesign.cover_band, look B).
         */
        void cover(WingRig.Wing w, float a, float ga) {
            double[] c = w.cover;
            int n = WingRig.COVER_POINTS, st = WingRig.COVER_STRIDE;
            need(Math.max(n, 19));
            for (int i = 0; i < n; ++i) {
                int o = i * st;
                set(pa, i, c[o], c[o + 1], c[o + 2]);
                set(pb, i, c[o + 3], c[o + 4], c[o + 5]);
                toneAt(ca, i, 0.80 + 0.2 * c[o + 6], a);
                toneAt(cb, i, 0.55 + 0.3 * c[o + 6], a);
            }
            if (a > 0.004f) {
                strip(SOLID, pa, ca, pb, cb, n);
            }
            int last = (n - 1) * st;
            double sx = c[last] - c[last + 3], sy = c[last + 1] - c[last + 4], sz = c[last + 2] - c[last + 5];
            double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (sl > 1e-12) {
                sx /= sl;
                sy /= sl;
                sz /= sl;
            }
            double[] J = w.joints, f = w.f;
            int tip = WingRig.TIP_FEATHER * WingRig.STRIDE + 6;
            double size = w.size;
            double bx = J[6] + sx * 0.03 * size, by = J[7] + sy * 0.03 * size, bz = J[8] + sz * 0.03 * size;
            double tx = J[6] + (f[tip] - J[6]) * 1.10 + sx * 0.10 * size, ty = J[7] + (f[tip + 1] - J[7]) * 1.10 + sy * 0.10 * size,
                    tz = J[8] + (f[tip + 2] - J[8]) * 1.10 + sz * 0.10 * size;
            double mx = J[9] + sx * 0.06 * size, my = J[10] + sy * 0.06 * size, mz = J[11] + sz * 0.06 * size;
            double kx = 2 * mx - (bx + tx) / 2, ky = 2 * my - (by + ty) / 2, kz = 2 * mz - (bz + tz) / 2;
            int m = 18, h0 = n / 2, hn = n - h0 + m + 1;
            double[] hl = line(hn);
            for (int i = h0; i < n; ++i) {
                int o = i * st;
                set(hl, i - h0, (c[o] + c[o + 3]) / 2, (c[o + 1] + c[o + 4]) / 2, (c[o + 2] + c[o + 5]) / 2);
            }
            tone(0.9, rgb);
            float mr = rgb[0], mg = rgb[1], mb = rgb[2];
            tone(0.62, rgb);
            for (int j = 0; j <= m; ++j) {
                double t = j / (double) m, it = 1 - t;
                double x = it * it * bx + 2 * t * it * kx + t * t * tx, y = it * it * by + 2 * t * it * ky + t * t * ty,
                        z = it * it * bz + 2 * t * it * kz + t * t * tz;
                double hw = 0.075 * size * (0.55 + 0.45 * smooth(t / 0.12)) * Math.pow(1 - smooth((t - 0.5) / 0.5), 0.75);
                set(pa, j, x + sx * hw, y + sy * hw, z + sz * hw);
                set(pb, j, x, y, z);
                set(pc, j, x - sx * hw * 0.8, y - sy * hw * 0.8, z - sz * hw * 0.8);
                col(ca, j, 1, 1, 1, a);
                col(cb, j, mr, mg, mb, a);
                col(cc, j, rgb[0], rgb[1], rgb[2], a);
                set(hl, n - h0 + j, x, y, z);
            }
            if (a > 0.004f) {
                strip(SOLID, pa, ca, pb, cb, m + 1);
                strip(SOLID, pb, cb, pc, cc, m + 1);
            }
            halo(hl, hn, 0.11 * size, 0.55f * ga, true);
        }

        /**
         * One wing in line B (animatic.py draw_wing_b): its feathers (the layers in order, the coverts over the flight
         * feathers), its cover and long feather, and the flakes its edges break into, most toward the trailing edges,
         * some drifting off it. Their places come from fixed (the same every image: they move with the wing), their
         * facets and sparkles from glitter (drawn anew 24 times a second: they glitter). a: the matter's opacity, ga:
         * the light's.
         */
        void wing(WingRig.Wing w, Rand fixed, Rand glitter, double flakes, float a, float ga) {
            double[] f = w.f;
            for (int i = 0; i < WingRig.N; ++i) {
                feather(f, i * WingRig.STRIDE, WingRig.F_LAYER[i], fixed.uniform(0, 6.28), a, 12);
            }
            cover(w, a, ga);
            double nx = w.n[0], ny = w.n[1], nz = w.n[2], size = w.size;
            double wux = w.u[0], wuy = w.u[1], wuz = w.u[2];
            for (int i = 0; i < WingRig.N; ++i) {
                int layer = WingRig.F_LAYER[i];
                if (layer > 3) {
                    continue;
                }
                int cnt = (int) ((layer == 0 ? 26 : 12) * flakes);
                for (int q = 0; q < cnt; ++q) {
                    double t = Math.pow(fixed.uniform(0.25, 1.0), 0.7);
                    double x = fixed.next() < 0.55 ? fixed.uniform(-0.6, 0.4) : fixed.uniform(-1.4, -0.5);
                    double drift = Math.max(0, -x - 0.6), dk = Math.min(1, drift);
                    edgePoint(w.f, i, t, x, tmp, 0);
                    double off = fixed.uniform(-0.015, 0.03) * size, back = drift * 0.15 * size;
                    double px = tmp[0] + nx * off - wux * back, py = tmp[1] + ny * off - wuy * back, pz = tmp[2] + nz * off - wuz * back;
                    double r = fixed.uniform(0.012, 0.03) * size * (1 - 0.45 * dk);
                    tilted(nx, ny, nz, fixed, 0.9, tmp2);
                    flake(px, py, pz, tmp2[0], tmp2[1], tmp2[2], r, glitter, 0.07, a * (float) (1 - 0.5 * dk),
                            ga * (float) (1 - 0.5 * dk));
                }
            }
        }

        /** n turned off by a random amount (redesign.tilted), unit, into out. */
        static void tilted(double nx, double ny, double nz, Rand rnd, double k, double[] out) {
            double vx = rnd.gauss(), vy = rnd.gauss(), vz = rnd.gauss();
            double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (vl < 1e-12) {
                vl = 1;
            }
            double x = nx + vx / vl * k, y = ny + vy / vl * k, z = nz + vz / vl * k;
            double l = Math.sqrt(x * x + y * y + z * z);
            if (l < 1e-12) {
                out[0] = nx;
                out[1] = ny;
                out[2] = nz;
                return;
            }
            out[0] = x / l;
            out[1] = y / l;
            out[2] = z / l;
        }

        /**
         * A small white shard (redesign.flake): an irregular polygon round p across n (unit), its tone its own tilt to
         * the light; a four-point sparkle over it now and then. a: its opacity, ga: its sparkle's.
         */
        void flake(double px, double py, double pz, double nx, double ny, double nz, double r, Rand rnd, double sparkle,
                   float a, float ga) {
            double tx, ty, tz;
            if (Math.abs(nx) < 0.6) {   // n x X
                tx = 0;
                ty = nz;
                tz = -ny;
            } else {                    // n x Y
                tx = -nz;
                ty = 0;
                tz = nx;
            }
            double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
            tx /= tl;
            ty /= tl;
            tz /= tl;
            double sx = ny * tz - nz * ty, sy = nz * tx - nx * tz, sz = nx * ty - ny * tx;
            int m = rnd.next() < 2 / 3.0 ? 4 : 5;
            double a0 = rnd.uniform(0, 6.28);
            double[] q = poly;
            for (int j = 0; j < m; ++j) {
                double ang = a0 + 2 * Math.PI * j / m + rnd.uniform(-0.4, 0.4);
                double rr = r * rnd.uniform(0.55, 1.15) * (j == 0 ? 1.6 : 1);
                double c = Math.cos(ang) * rr, s = Math.sin(ang) * rr;
                q[3 * j] = px + tx * c + sx * s;
                q[3 * j + 1] = py + ty * c + sy * s;
                q[3 * j + 2] = pz + tz * c + sz * s;
            }
            tone(0.45 + 0.6 * Math.abs(nx * lx + ny * ly + nz * lz) + rnd.uniform(-0.15, 0.15), rgb);
            if (a > 0.004f) {
                for (int j = 0; j < 4; ++j) {
                    put(SOLID, q[3 * j], q[3 * j + 1], q[3 * j + 2], rgb[0], rgb[1], rgb[2], a);
                }
                if (m == 5) {
                    put(SOLID, q[0], q[1], q[2], rgb[0], rgb[1], rgb[2], a);
                    put(SOLID, q[9], q[10], q[11], rgb[0], rgb[1], rgb[2], a);
                    put(SOLID, q[12], q[13], q[14], rgb[0], rgb[1], rgb[2], a);
                    put(SOLID, q[12], q[13], q[14], rgb[0], rgb[1], rgb[2], a);
                }
            }
            if (sparkle > 0 && rnd.next() < sparkle) {
                star(px - cx * 0.01, py - cy * 0.01, pz - cz * 0.01, r * rnd.uniform(2.2, 3.6), 0.95f * ga, rnd);
            }
        }

        private final double[] poly = new double[15];

        /** A four-point sparkle facing the camera (redesign.star). */
        void star(double px, double py, double pz, double size, float a, Rand rnd) {
            if (a <= 0.004f || size <= 0) {
                return;
            }
            double ang = rnd != null ? rnd.uniform(0, 0.8) : 0.3, c = Math.cos(ang), s = Math.sin(ang);
            double r1x = rx * c + ux * s, r1y = ry * c + uy * s, r1z = rz * c + uz * s;
            double r2x = -rx * s + ux * c, r2y = -ry * s + uy * c, r2z = -rz * s + uz * c;
            double[] p = star;
            for (int j = 0; j <= 8; ++j) {
                double t = Math.PI * j / 4, L = j % 2 == 0 ? size : size * 0.18;
                double k1 = Math.cos(t) * L, k2 = Math.sin(t) * L;
                p[3 * j] = px + r1x * k1 + r2x * k2;
                p[3 * j + 1] = py + r1y * k1 + r2y * k2;
                p[3 * j + 2] = pz + r1z * k1 + r2z * k2;
            }
            float side = a * 0.55f;
            for (int q = 0; q < 4; ++q) {
                int j = 2 * q;
                put(GLOW, px, py, pz, 1, 1, 1, a);
                put(GLOW, p[3 * j], p[3 * j + 1], p[3 * j + 2], 1, 1, 1, 0);
                put(GLOW, p[3 * j + 3], p[3 * j + 4], p[3 * j + 5], 1, 1, 1, side);
                put(GLOW, p[3 * j + 6], p[3 * j + 7], p[3 * j + 8], 1, 1, 1, 0);
            }
        }

        private final double[] star = new double[27];

        /**
         * A soft white band along a line (n points xyz), always facing the camera: opaque in its middle, clear at its
         * edges (redesign.halo).
         */
        void halo(double[] l, int n, double width, float a, boolean taper) {
            if (n < 2 || a <= 0.002f) {
                return;
            }
            need(n);
            for (int j = 0; j < n; ++j) {
                int i1 = Math.min(n - 1, j + 1), i0 = Math.max(0, j - 1);
                double dx = l[3 * i1] - l[3 * i0], dy = l[3 * i1 + 1] - l[3 * i0 + 1], dz = l[3 * i1 + 2] - l[3 * i0 + 2];
                if (dx * dx + dy * dy + dz * dz < 1e-18) {
                    dx = 1;
                    dy = dz = 0;
                }
                side(dx, dy, dz, tmp);
                double t = j / (double) (n - 1), k = taper ? Math.pow(Math.max(0, Math.sin(Math.PI * t)), 0.6) : 1;
                double w = width * (0.35 + 0.65 * k);
                double x = l[3 * j], y = l[3 * j + 1], z = l[3 * j + 2];
                set(pa, j, x + tmp[0] * w, y + tmp[1] * w, z + tmp[2] * w);
                set(pb, j, x, y, z);
                set(pc, j, x - tmp[0] * w, y - tmp[1] * w, z - tmp[2] * w);
                col(ca, j, GR, GG, GB, 0);
                col(cb, j, GR, GG, GB, (float) (a * (0.4 + 0.6 * k)));
            }
            strip(GLOW, pa, ca, pb, cb, n);
            strip(GLOW, pb, cb, pc, ca, n);
        }

        /** A thin crisp line facing the camera, fading in and out along its length (redesign.streak). */
        void streak(int layer, double[] l, int n, double width, float a, float r, float g, float b, double taper) {
            if (n < 2 || a <= 0.002f) {
                return;
            }
            need(n);
            for (int j = 0; j < n; ++j) {
                int i1 = Math.min(n - 1, j + 1), i0 = Math.max(0, j - 1);
                double dx = l[3 * i1] - l[3 * i0], dy = l[3 * i1 + 1] - l[3 * i0 + 1], dz = l[3 * i1 + 2] - l[3 * i0 + 2];
                if (dx * dx + dy * dy + dz * dz > 1e-18) {
                    side(dx, dy, dz, tmp);
                } else {
                    tmp[0] = tmp[2] = 0;
                    tmp[1] = 1;
                }
                double t = j / (double) (n - 1), k = Math.pow(Math.max(0, Math.sin(Math.PI * t)), taper);
                double w = width * (0.3 + 0.7 * k);
                double x = l[3 * j], y = l[3 * j + 1], z = l[3 * j + 2];
                set(pa, j, x + tmp[0] * w, y + tmp[1] * w, z + tmp[2] * w);
                set(pb, j, x - tmp[0] * w, y - tmp[1] * w, z - tmp[2] * w);
                col(ca, j, r, g, b, (float) (a * k));
            }
            strip(layer, pa, ca, pb, ca, n);
        }

        /** A thin line that fades in along its length: clear behind, bright ahead (redesign2.ramp_streak). */
        void rampStreak(double[] l, int n, double width, float a) {
            if (n < 2 || a <= 0.002f) {
                return;
            }
            need(n);
            for (int j = 0; j < n; ++j) {
                int i1 = Math.min(n - 1, j + 1), i0 = Math.max(0, j - 1);
                double dx = l[3 * i1] - l[3 * i0], dy = l[3 * i1 + 1] - l[3 * i0 + 1], dz = l[3 * i1 + 2] - l[3 * i0 + 2];
                if (dx * dx + dy * dy + dz * dz > 1e-18) {
                    side(dx, dy, dz, tmp);
                } else {
                    tmp[0] = tmp[2] = 0;
                    tmp[1] = 1;
                }
                double t = j / (double) (n - 1), w = width * (0.2 + 0.8 * t);
                double x = l[3 * j], y = l[3 * j + 1], z = l[3 * j + 2];
                set(pa, j, x + tmp[0] * w, y + tmp[1] * w, z + tmp[2] * w);
                set(pb, j, x - tmp[0] * w, y - tmp[1] * w, z - tmp[2] * w);
                col(ca, j, 1, 1, 1, (float) (a * Math.pow(t, 1.5)));
            }
            strip(SOLID, pa, ca, pb, ca, n);
        }

        /** A soft round glow facing the camera: a at its centre, 0.45 a at 35 % of its radius, clear at its edge. */
        void glowDisc(double x, double y, double z, double radius, float a) {
            if (a <= 0.002f || radius <= 0) {
                return;
            }
            int n = 28;
            need(n + 1);
            for (int j = 0; j <= n; ++j) {
                double t = 2 * Math.PI * j / n, c = Math.cos(t) * radius, s = Math.sin(t) * radius;
                double dx = rx * c + ux * s, dy = ry * c + uy * s, dz = rz * c + uz * s;
                set(pa, j, x, y, z);
                set(pb, j, x + dx * 0.35, y + dy * 0.35, z + dz * 0.35);
                set(pc, j, x + dx, y + dy, z + dz);
                col(ca, j, GR, GG, GB, a);
                col(cb, j, GR, GG, GB, a * 0.45f);
                col(cc, j, GR, GG, GB, 0);
            }
            strip(GLOW, pa, ca, pb, cb, n + 1);
            strip(GLOW, pb, cb, pc, cc, n + 1);
        }

        /** The tone of a closed white surface of normal n: lit from one side, lighter at its rim (redesign2.solid_tone). */
        private void solidTone(double nx, double ny, double nz, float[] c, int j, float a) {
            double lit = Math.max(0, nx * lx + ny * ly + nz * lz);
            double edge = Math.pow(1 - Math.abs(nx * cx + ny * cy + nz * cz), 3);
            toneAt(c, j, 0.30 + 0.70 * lit + 0.28 * edge, a);
        }

        /** A smooth white tube along a polyline (n points), its radius per point, shaded (redesign2.tube). */
        void tube(double[] l, int n, double[] radii, int sides, float a) {
            if (n < 2 || a <= 0.004f) {
                return;
            }
            need(sides + 1);
            double px = 0, py = 0, pz = 0;
            boolean prev = false;
            for (int i = 0; i < n; ++i) {
                int i1 = Math.min(n - 1, i + 1), i0 = Math.max(0, i - 1);
                double dx = l[3 * i1] - l[3 * i0], dy = l[3 * i1 + 1] - l[3 * i0 + 1], dz = l[3 * i1 + 2] - l[3 * i0 + 2];
                double dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dl < 1e-12) {
                    dx = 1;
                    dy = dz = 0;
                } else {
                    dx /= dl;
                    dy /= dl;
                    dz /= dl;
                }
                double ax, ay, az;
                if (prev) {
                    double k = px * dx + py * dy + pz * dz;
                    ax = px - k * dx;
                    ay = py - k * dy;
                    az = pz - k * dz;
                } else if (Math.abs(dx) < 0.6) {
                    ax = 0;
                    ay = dz;
                    az = -dy;
                } else {
                    ax = -dz;
                    ay = 0;
                    az = dx;
                }
                double al = Math.sqrt(ax * ax + ay * ay + az * az);
                ax /= al;
                ay /= al;
                az /= al;
                px = ax;
                py = ay;
                pz = az;
                prev = true;
                double bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax;
                double[] ring = (i & 1) == 0 ? pa : pb;
                float[] rc = (i & 1) == 0 ? ca : cb;
                for (int j = 0; j <= sides; ++j) {
                    double t = 2 * Math.PI * j / sides, c = Math.cos(t), s = Math.sin(t);
                    double nx = ax * c + bx * s, ny = ay * c + by * s, nz = az * c + bz * s;
                    set(ring, j, l[3 * i] + nx * radii[i], l[3 * i + 1] + ny * radii[i], l[3 * i + 2] + nz * radii[i]);
                    solidTone(nx, ny, nz, rc, j, a);
                }
                if (i > 0) {
                    if ((i & 1) == 0) {
                        strip(SOLID, pb, cb, pa, ca, sides + 1);
                    } else {
                        strip(SOLID, pa, ca, pb, cb, sides + 1);
                    }
                }
            }
        }

        /**
         * A smooth cone of light from apex along axis (unit), half angle half (degrees), its radius r0 at the apex: seen
         * through, brighter where we look along its surface, fading in at its apex and out at its end
         * (redesign2.light_cone; the ground hides what is under it).
         */
        void lightCone(double apx, double apy, double apz, double axx, double axy, double axz, double length, double half,
                       double r0, float a) {
            if (a <= 0.002f || length <= 0) {
                return;
            }
            int rings = 14, segs = 40;
            double e1x, e1y, e1z;
            if (Math.abs(axx) < 0.6) {
                e1x = 0;
                e1y = axz;
                e1z = -axy;
            } else {
                e1x = -axz;
                e1y = 0;
                e1z = axx;
            }
            double el = Math.sqrt(e1x * e1x + e1y * e1y + e1z * e1z);
            e1x /= el;
            e1y /= el;
            e1z /= el;
            double e2x = axy * e1z - axz * e1y, e2y = axz * e1x - axx * e1z, e2z = axx * e1y - axy * e1x;
            double tn = Math.tan(Math.toRadians(half));
            need(segs + 1);
            for (int i = 0; i <= rings; ++i) {
                double u = i / (double) rings;
                double[] row = (i & 1) == 0 ? pa : pb;
                float[] rc = (i & 1) == 0 ? ca : cb;
                double fade = smooth(u / 0.12) * Math.pow(1 - u, 1.3);
                for (int j = 0; j <= segs; ++j) {
                    double t = 2 * Math.PI * j / segs, c = Math.cos(t), s = Math.sin(t);
                    double qx = e1x * c + e2x * s, qy = e1y * c + e2y * s, qz = e1z * c + e2z * s;
                    double rad = r0 + length * u * tn;
                    set(row, j, apx + axx * length * u + qx * rad, apy + axy * length * u + qy * rad, apz + axz * length * u + qz * rad);
                    double nx = qx - axx * tn, ny = qy - axy * tn, nz = qz - axz * tn, nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
                    double k = Math.abs((nx * cx + ny * cy + nz * cz) / nl);
                    col(rc, j, 1, 1, 1, (float) (a * fade * (0.35 + 0.65 * k)));
                }
                if (i > 0) {
                    if ((i & 1) == 0) {
                        strip(GLOW, pb, cb, pa, ca, segs + 1);
                    } else {
                        strip(GLOW, pa, ca, pb, cb, segs + 1);
                    }
                }
            }
        }

        /**
         * Where a cone of light meets the ground: a soft white patch, brightest along its middle (redesign2.ground_light),
         * laid on the ground under each of its points.
         */
        void groundLight(double apx, double apy, double apz, double axx, double axy, double axz, double length, double half,
                         double r0, float a, Flakes.Ground g) {
            if (a <= 0.002f || length <= 0) {
                return;
            }
            int steps = 24;
            double tn = Math.tan(Math.toRadians(half));
            double sx = -axz, sz = axx, sl = Math.sqrt(sx * sx + sz * sz);   // axis x up
            if (sl < 1e-6) {
                return;
            }
            sx /= sl;
            sz /= sl;
            need(steps + 1);
            for (int q = 0; q <= steps; ++q) {
                double u = q / (double) steps, d = length * u, rad = r0 + d * tn;
                double x = apx + axx * d, y = apy + axy * d, z = apz + axz * d;
                double gy = g.below(x + ox, y + oy + 0.5, z + oz);
                double w = 0, top = y;
                if (!Double.isNaN(gy)) {
                    top = gy - oy;
                    double h = y - top;
                    w = Math.sqrt(Math.max(0, rad * rad - h * h));
                }
                set(pa, q, x + sx * w, top + 0.025, z + sz * w);
                set(pb, q, x, top + 0.025, z);
                set(pc, q, x - sx * w, top + 0.025, z - sz * w);
                col(ca, q, 1, 1, 1, 0);
                col(cb, q, 1, 1, 1, (float) (a * smooth(w / 0.8) * Math.pow(1 - u, 1.2)));
            }
            strip(GLOW, pa, ca, pb, cb, steps + 1);
            strip(GLOW, pb, cb, pc, ca, steps + 1);
        }

        /**
         * The free flakes (world positions): each its own shape, a sparkle on one in twenty, drawn anew 24 times a second
         * (animatic.py draw_flakes).
         */
        void flakes(Flakes fl) {
            for (int i = 0; i < fl.n; ++i) {
                double a = fl.alpha(i);
                if (a <= 0.01) {
                    continue;
                }
                fl.normal(i, tmp);
                double px = fl.x[i] - ox, py = fl.y[i] - oy, pz = fl.z[i] - oz;
                fr.seed(fl.seed[i], 1);
                flake(px, py, pz, tmp[0], tmp[1], tmp[2], fl.size[i], fr, 0, (float) a, 0);
                fr.seed(fl.seed[i], frame);
                if (fr.next() < 0.05) {
                    star(px - cx * 0.01, py - cy * 0.01, pz - cz * 0.01, fl.size[i] * fr.uniform(2.4, 3.6), (float) (0.95 * a), fr);
                }
            }
        }

        /**
         * The 6A ball at c (from the origin), radius r: its flakes turning in three arms; since (the client time it began
         * to form, NaN: formed) and the main wings (left, right; null if not drawn) for the flakes still on their way,
         * spiralling in from the wings' trailing edges; k: its light (animatic.py draw_ball).
         */
        void ball(double x, double y, double z, double r, double since, float k, WingRig.Wing left, WingRig.Wing right) {
            boolean forming = !Double.isNaN(since);
            double spin = BALL_SPIN * time;
            for (int i = 0; i < BALL_N; ++i) {
                int o = i * BALL_STRIDE;
                double arrive = forming ? since + BALL[o + 5] : Double.NEGATIVE_INFINITY;
                if (time < arrive - TRAVEL) {
                    continue;
                }
                double ph = BALL[o + 1] * 2.09 + 2.6 * BALL[o + 2] + BALL[o + 3] + spin;
                double zz = BALL[o + 2], q = Math.sqrt(Math.max(0, 1 - zz * zz));
                double nx = q * Math.cos(ph), ny = zz, nz = -q * Math.sin(ph);
                double u = r * BALL[o];
                double px = x + nx * u, py = y + ny * u, pz = z + nz * u;
                if (time < arrive) {
                    WingRig.Wing w = BALL[o + 6] > 0 ? left : right;
                    if (w == null) {
                        continue;
                    }
                    edgePoint(w.f, (int) BALL[o + 7], BALL[o + 8], -0.8, tmp, 0);
                    double e = smooth((time - arrive + TRAVEL) / TRAVEL), a = 1.2 * e, c = Math.cos(a), s = Math.sin(a);
                    double vx = tmp[0] - x, vy = tmp[1] - y, vz = tmp[2] - z;
                    // turned round the vertical (rot_z of the sheets' frame)
                    double wx = vx * c + vz * s, wz = -vx * s + vz * c;
                    px = x + wx * (1 - e) + (px - x) * e;
                    py = y + vy * (1 - e) + (py - y) * e;
                    pz = z + wz * (1 - e) + (pz - z) * e;
                }
                fr.seed(BALL[o + 9], frame);
                tilted(nx, ny, nz, fr, 1.2, tmp2);
                flake(px, py, pz, tmp2[0], tmp2[1], tmp2[2], BALL[o + 4], fr, 0.06, 1, 1);
            }
            if (k > 0.01f) {
                glowDisc(x + cx * 0.05, y + cy * 0.05, z + cz * 0.05, r * 0.75, 0.95f * k);
                glowDisc(x - cx * 0.3, y - cy * 0.3, z - cz * 0.3, r * 1.9, 0.5f * k);
                double[] l = line(49);
                for (int q = 0; q <= 48; ++q) {
                    double t = 2 * Math.PI * q / 48, c = Math.cos(t) * r * 1.02, s = Math.sin(t) * r * 1.02;
                    set(l, q, x + rx * c + ux * s, y + ry * c + uy * s, z + rz * c + uz * s);
                }
                halo(l, 49, 0.06, 0.4f * k, false);
            }
        }

        /** A scratch line of n points for the effects (valid until the next call). */
        double[] points(int n) {
            return line(n);
        }

    }

}
