package cn.academy.enemy.sogiita.client;

import cn.academy.Resources;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;

/**
 * Draws what Sogiita Gunha's power makes (client only), as the approved clips draw it (tools/sogiita/fx.py): smoke in drawn
 * lobes (three tones: its creases, its flat tone, its light one), strokes of a dry brush, the dust and the stones of the ground,
 * and the light of his Super Sugoi Punch alone. The pictures come from tools/sogiita/export.py.
 * <p>
 * It gathers all that an image shows, then flush draws it: the stones, the smoke from the farthest to the nearest, the beam, the
 * brush, the light, the dust. The smoke, the brush, the dust and the stones have the light of the world, the beam has its own.
 */
final class SogiitaPaint {

    // ---------------------------------------------------------------- the layers

    private static final Identifier SMOKE = Resources.getTexture("effects/gunha_smoke"), BRUSH = Resources.getTexture("effects/gunha_brush"),
            DUST = Resources.getTexture("effects/gunha_dust"), BEAM = Resources.getTexture("effects/gunha_beam");

    /** The program of the text, but that keeps what is nearly transparent (shaders/core/gunha_dust.json; SogiitaFx.init). */
    static ShaderProgram dustProgram;

    private static RenderLayer layer(String name, Identifier tex, RenderPhase.ShaderProgram program, boolean depth) {
        return RenderLayer.of("academy_gunha_" + name, VertexFormats.POSITION_COLOR_TEXTURE_LIGHT, VertexFormat.DrawMode.QUADS, 262144, false, false,
                RenderLayer.MultiPhaseParameters.builder()
                        .program(program)
                        .texture(new RenderPhase.Texture(tex, true, false))
                        .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                        .writeMaskState(depth ? RenderPhase.ALL_MASK : RenderPhase.COLOR_MASK)
                        .cull(RenderPhase.DISABLE_CULLING)
                        .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                        .build(false));
    }

    private static final RenderLayer SMOKE_LAYER = layer("smoke", SMOKE, RenderPhase.TEXT_PROGRAM, true), BEAM_LAYER = layer("beam", BEAM, RenderPhase.TEXT_PROGRAM, true),
            BRUSH_LAYER = layer("brush", BRUSH, RenderPhase.TEXT_PROGRAM, true), DUST_LAYER = layer("dust", DUST, new RenderPhase.ShaderProgram(() -> dustProgram), false);
    /**
     * Light added to what is behind it: seen + light x (1 - seen). The game adds colours, not light: a plain sum turns the grass
     * lime green; this one gives nearly what real light does (the clips), on the grass, on the sky and at night.
     */
    private static final RenderLayer LIGHT_LAYER = RenderLayer.of("academy_gunha_light", VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS, 65536,
            false, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.LIGHTNING_PROGRAM)
                    .transparency(new RenderPhase.Transparency("academy_gunha_light", () -> {
                        RenderSystem.enableBlend();
                        RenderSystem.blendFuncSeparate(GlStateManager.SrcFactor.ONE_MINUS_DST_COLOR, GlStateManager.DstFactor.ONE, GlStateManager.SrcFactor.ZERO, GlStateManager.DstFactor.ONE);
                    }, () -> {
                        RenderSystem.disableBlend();
                        RenderSystem.defaultBlendFunc();
                    }))
                    .writeMaskState(RenderPhase.COLOR_MASK)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .build(false));

    // ---------------------------------------------------------------- the place

    interface Ground {
        /** The top of what one stands on (or swims in) under a point, a step above it at most, a few below, or NaN. */
        double at(double x, double y, double z);
    }

    interface Light {
        int at(double x, double y, double z);
    }

    /** Changed outside the game (tools/offline). */
    static Ground ground = (x, y, z) -> {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) {
            return Double.NaN;
        }
        BlockPos.Mutable p = new BlockPos.Mutable(MathHelper.floor(x), MathHelper.floor(y + .5), MathHelper.floor(z));
        for (int i = 0; i < 5; ++i) {
            BlockState s = w.getBlockState(p);
            VoxelShape shape = s.getCollisionShape(w, p);
            double top = Math.max(shape.isEmpty() ? 0 : shape.getMax(Direction.Axis.Y), s.getFluidState().getHeight(w, p));
            if (top > 0) {
                return p.getY() + top;
            }
            p.move(Direction.DOWN);
        }
        return Double.NaN;
    };
    static Light light = (x, y, z) -> {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) {
            return LightmapTextureManager.MAX_LIGHT_COORDINATE;
        }
        BlockPos p = BlockPos.ofFloored(x, y, z);
        return WorldRenderer.getLightmapCoordinates(w, w.getBlockState(p).isOpaqueFullCube(w, p) ? p.up() : p);   // (a lobe half in the ground)
    };

    private final Long2IntOpenHashMap lights = new Long2IntOpenHashMap();

    private int light(double x, double y, double z) {
        long k = BlockPos.asLong(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
        int l = lights.getOrDefault(k, -1);
        if (l < 0) {
            lights.put(k, l = light.at(x, y, z));
        }
        return l;
    }

    // ---------------------------------------------------------------- the eye

    /** Where the eye is, which way it looks; what the vertices are counted from. */
    Vec3d eye = Vec3d.ZERO, right = new Vec3d(1, 0, 0), up = new Vec3d(0, 1, 0), fwd = new Vec3d(0, 0, -1), origin = Vec3d.ZERO;
    /** The pixels a block takes on the screen, one block away from the eye. */
    private double pixels = 800;

    void look(Vec3d eye, Vec3d right, Vec3d up, Vec3d fwd, Vec3d origin, double pixels) {
        this.eye = eye;
        this.right = right;
        this.up = up;
        this.fwd = fwd;
        this.origin = origin;
        this.pixels = pixels;
        lights.clear();
        for (Quads q : ALL) {
            q.n = 0;
        }
    }

    private double depth(double x, double y, double z) {
        return (x - eye.x) * fwd.x + (y - eye.y) * fwd.y + (z - eye.z) * fwd.z;
    }

    // ---------------------------------------------------------------- what is gathered

    private static final class Quads {
        private float[] p = new float[20 * 512];
        private int[] c = new int[4 * 512], l = new int[512];
        private float[] d = new float[512];
        private int n;

        int add(double depth, int light) {
            if (n == l.length) {
                p = Arrays.copyOf(p, p.length * 2);
                c = Arrays.copyOf(c, c.length * 2);
                l = Arrays.copyOf(l, l.length * 2);
                d = Arrays.copyOf(d, d.length * 2);
            }
            d[n] = (float) Math.max(0, depth);
            l[n] = light;
            return n++;
        }

        void draw(VertexConsumer vc, boolean sorted, boolean picture) {
            long[] order = null;
            if (sorted) {   // from the farthest to the nearest; as they were given when as far
                order = new long[n];
                for (int i = 0; i < n; ++i) {
                    order[i] = (long) (Integer.MAX_VALUE - Float.floatToIntBits(d[i])) << 32 | i;
                }
                Arrays.sort(order);
            }
            for (int k = 0; k < n; ++k) {
                int q = sorted ? (int) order[k] : k;
                for (int i = 0; i < 4; ++i) {
                    int o = 20 * q + 5 * i;
                    VertexConsumer v = vc.vertex(p[o], p[o + 1], p[o + 2]).color(c[4 * q + i]);
                    if (picture) {
                        v.texture(p[o + 3], p[o + 4]).light(l[q]);
                    }
                }
            }
        }
    }

    private final Quads stones = new Quads(), smoke = new Quads(), beam = new Quads(), brush = new Quads(), dust = new Quads(), glow = new Quads();
    private final Quads[] ALL = { stones, smoke, beam, brush, dust, glow };

    private void corner(Quads q, int quad, int i, double x, double y, double z, double u, double v, int color) {
        int o = 20 * quad + 5 * i;
        q.p[o] = (float) (x - origin.x);
        q.p[o + 1] = (float) (y - origin.y);
        q.p[o + 2] = (float) (z - origin.z);
        q.p[o + 3] = (float) u;
        q.p[o + 4] = (float) v;
        q.c[4 * quad + i] = color;
    }

    static int color(double r, double g, double b, double a) {
        return byte_(a * 255) << 24 | byte_(r) << 16 | byte_(g) << 8 | byte_(b);
    }

    private static int byte_(double x) {
        return x <= 0 ? 0 : x >= 255 ? 255 : (int) (x + .5);
    }

    int quads() {
        int n = 0;
        for (Quads q : ALL) {
            n += q.n;
        }
        return n;
    }

    void flush(VertexConsumerProvider vcp) {
        if (stones.n + smoke.n > 0) {
            VertexConsumer vc = vcp.getBuffer(SMOKE_LAYER);
            stones.draw(vc, false, true);
            smoke.draw(vc, true, true);
        }
        if (beam.n > 0) {
            beam.draw(vcp.getBuffer(BEAM_LAYER), false, true);
        }
        if (brush.n > 0) {
            brush.draw(vcp.getBuffer(BRUSH_LAYER), true, true);
        }
        if (glow.n > 0) {   // (the dust hides the light on the ground)
            glow.draw(vcp.getBuffer(LIGHT_LAYER), false, false);
        }
        if (dust.n > 0) {
            dust.draw(vcp.getBuffer(DUST_LAYER), true, true);
        }
        if (vcp instanceof VertexConsumerProvider.Immediate im) {
            im.draw();
        }
    }

    // ---------------------------------------------------------------- the smoke

    /** How far the eye has to be for the drawn lobes to be whole: right before it they fade, so that one still sees out of a cloud. */
    private static final double FADE_FROM = .4, FADE_TO = 1.8;
    private static final double FLAT = .16;

    /** A lobe facing the eye: its half width, its light tone then the tone of its creases (0 to 255), its turn (degrees), its picture (0 to 3). */
    void lobe(double x, double y, double z, double s, double[] tones, double turn, int look, boolean flip) {
        if (s <= .015) {
            return;
        }
        double far = depth(x, y, z), a = SogiitaBody.smooth((far - FADE_FROM) / (FADE_TO - FADE_FROM));
        if (a <= .1) {
            return;
        }
        int light = light(x, y, z);
        double q = -Math.toRadians(turn), c = Math.cos(q) * s, n = Math.sin(q) * s;
        double ax = right.x * c + up.x * n, ay = right.y * c + up.y * n, az = right.z * c + up.z * n;
        double bx = up.x * c - right.x * n, by = up.y * c - right.y * n, bz = up.z * c - right.z * n;
        boolean small = 2 * s * pixels / far < 56;
        double t = small ? 48 : 128, u0 = (look * t + .5) / 512, u1 = (look * t + t - .5) / 512;
        if (flip) {
            double w = u0;
            u0 = u1;
            u1 = w;
        }
        for (int tone = 0; tone < 3; ++tone) {
            double v0 = ((small ? 384 : 0) + tone * t + .5) / 528, v1 = v0 + (t - 1) / 528;
            int rgb = tone == 0 ? color(tones[3], tones[4], tones[5], a) : tone == 2 ? color(tones[0], tones[1], tones[2], a) :
                    color(tones[0] + (tones[3] - tones[0]) * FLAT, tones[1] + (tones[4] - tones[1]) * FLAT, tones[2] + (tones[5] - tones[2]) * FLAT, a);
            int i = smoke.add(far, light);
            corner(smoke, i, 0, x - ax - bx, y - ay - by, z - az - bz, u0, v1, rgb);
            corner(smoke, i, 1, x + ax - bx, y + ay - by, z + az - bz, u1, v1, rgb);
            corner(smoke, i, 2, x + ax + bx, y + ay + by, z + az + bz, u1, v0, rgb);
            corner(smoke, i, 3, x - ax + bx, y - ay + by, z - az + bz, u0, v0, rgb);
        }
    }

    // ---------------------------------------------------------------- the dust and the stones of the ground

    /** Their pictures are a little darker than what they stand for (export.py), to be lighter in places than their colour. */
    private static final double DUST_TONE = 1.2, BRUSH_TONE = 1.2;

    void puff(double x, double y, double z, double s, double[] rgb, double alpha, double turn, int look) {
        double far = depth(x, y, z), a = alpha * SogiitaBody.smooth((far - .3) / 1.2);
        if (a <= .01 || s <= .01) {
            return;
        }
        double q = Math.toRadians(turn), c = Math.cos(q) * s, n = Math.sin(q) * s;
        double ax = right.x * c + up.x * n, ay = right.y * c + up.y * n, az = right.z * c + up.z * n;
        double bx = up.x * c - right.x * n, by = up.y * c - right.y * n, bz = up.z * c - right.z * n;
        double u0 = ((look & 1) * 128 + .5) / 256, v0 = ((look >> 1) * 128 + .5) / 256, w = 127 / 256.0;
        int col = color(rgb[0] * DUST_TONE, rgb[1] * DUST_TONE, rgb[2] * DUST_TONE, a), i = dust.add(far, light(x, y, z));
        corner(dust, i, 0, x - ax - bx, y - ay - by, z - az - bz, u0, v0 + w, col);
        corner(dust, i, 1, x + ax - bx, y + ay - by, z + az - bz, u0 + w, v0 + w, col);
        corner(dust, i, 2, x + ax + bx, y + ay + by, z + az + bz, u0 + w, v0, col);
        corner(dust, i, 3, x - ax + bx, y - ay + by, z - az + bz, u0, v0, col);
    }

    private static final int[][] FACES = { { 0, 3, 2, 1 }, { 4, 5, 6, 7 }, { 0, 1, 5, 4 }, { 1, 2, 6, 5 }, { 2, 3, 7, 6 }, { 3, 0, 4, 7 } };
    /** Minecraft's two lamps. */
    private static final Vec3d L0 = new Vec3d(.2, 1, -.7).normalize(), L1 = new Vec3d(-.2, 1, .7).normalize();

    /** A stone: its eight corners around c (x, y, z each), the tone of each of its faces. */
    void stone(double x, double y, double z, double[] corners, double[] rgb, double[] tones) {
        double far = depth(x, y, z);
        if (far < .1) {
            return;
        }
        int light = light(x, y, z);
        for (int f = 0; f < 6; ++f) {
            int[] v = FACES[f];
            int a = 3 * v[0], b = 3 * v[1], c = 3 * v[2];
            double ux = corners[b] - corners[a], uy = corners[b + 1] - corners[a + 1], uz = corners[b + 2] - corners[a + 2];
            double wx = corners[c] - corners[a], wy = corners[c + 1] - corners[a + 1], wz = corners[c + 2] - corners[a + 2];
            Vec3d n = new Vec3d(uy * wz - uz * wy, uz * wx - ux * wz, ux * wy - uy * wx).normalize();
            double k = Math.min(1, .4 + .6 * (Math.max(0, n.dotProduct(L0)) + Math.max(0, n.dotProduct(L1)))) * tones[f];
            int col = color(rgb[0] * k, rgb[1] * k, rgb[2] * k, 1), i = stones.add(far, light);
            for (int e = 0; e < 4; ++e) {   // the middle of a lobe: its picture is plain there
                int o = 3 * v[e];
                corner(stones, i, e, x + corners[o], y + corners[o + 1], z + corners[o + 2], 64.0 / 512, 64.0 / 528, col);
            }
        }
    }

    // ---------------------------------------------------------------- the brush

    /** A path (its points, the way of its width at each: x, y, z), painted from tail to head (0 to 1). */
    record Way(double[] p, double[] across) {
        int size() {
            return p.length / 3;
        }
    }

    interface Path {
        Vec3d at(double t);
    }

    /** A path whose width faces the eye. */
    Way facing(Path path, int n) {
        double[] p = new double[3 * n], a = new double[3 * n];
        for (int i = 0; i < n; ++i) {
            Vec3d q = path.at(i / (n - 1.0));
            p[3 * i] = q.x;
            p[3 * i + 1] = q.y;
            p[3 * i + 2] = q.z;
        }
        for (int i = 0; i < n; ++i) {
            int b = 3 * Math.max(0, i - 1), c = 3 * Math.min(n - 1, i + 1), o = 3 * i;
            Vec3d t = new Vec3d(p[c] - p[b], p[c + 1] - p[b + 1], p[c + 2] - p[b + 2]);
            Vec3d w = t.crossProduct(new Vec3d(eye.x - p[o], eye.y - p[o + 1], eye.z - p[o + 2])).normalize();
            a[o] = w.x;
            a[o + 1] = w.y;
            a[o + 2] = w.z;
        }
        return new Way(p, a);
    }

    private static final int SEGMENTS = 56;

    /**
     * The part of a path the brush has painted, from tail to head: at, what its points are counted from; width (blocks) along the
     * whole path; ink: 0 to 255; look: its picture, 0 to 3; bright: it has its own light.
     */
    void stroke(Way w, Vec3d at, DoubleUnaryOperator width, double[] ink, int look, double head, double tail, double alpha, boolean bright) {
        head = MathHelper.clamp(head, 0, 1);
        tail = MathHelper.clamp(tail, 0, 1);
        if (head - tail < .015) {
            return;
        }
        boolean pale = Math.max(ink[0], Math.max(ink[1], ink[2])) * BRUSH_TONE > 260;   // the lightest inks have a picture of their own
        double k0 = pale ? 1 : BRUSH_TONE, v0 = (((look & 3) + (pale ? 4 : 0)) * 128 + .5) / 1024, v1 = v0 + 127 / 1024.0;
        int col = color(ink[0] * k0, ink[1] * k0, ink[2] * k0, alpha), n = SEGMENTS;
        double[] a = new double[6], b = new double[6];
        for (int i = 0; i <= n; ++i) {
            double t = i / (double) n, u = tail + (head - tail) * t, x = u * (w.size() - 1), hw = width.applyAsDouble(u) / 2;
            int k = Math.min((int) x, w.size() - 2);
            double f = x - k;
            for (int c = 0; c < 3; ++c) {
                double p = w.p[3 * k + c] + (w.p[3 * k + 3 + c] - w.p[3 * k + c]) * f, s = (w.across[3 * k + c] + (w.across[3 * k + 3 + c] - w.across[3 * k + c]) * f) * hw;
                double o = c == 0 ? at.x : c == 1 ? at.y : at.z;
                b[c] = o + p - s;
                b[3 + c] = o + p + s;
            }
            if (i > 0) {
                double mx = (a[0] + b[3]) / 2, my = (a[1] + b[4]) / 2, mz = (a[2] + b[5]) / 2, far = depth(mx, my, mz);
                if (far > .1) {
                    int q = brush.add(far, bright ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light(mx, my, mz));
                    double u0 = (.5 + (t - 1.0 / n) * 1023) / 1024, u1 = (.5 + t * 1023) / 1024;
                    corner(brush, q, 0, a[0], a[1], a[2], u0, v1, col);
                    corner(brush, q, 1, b[0], b[1], b[2], u1, v1, col);
                    corner(brush, q, 2, b[3], b[4], b[5], u1, v0, col);
                    corner(brush, q, 3, a[3], a[4], a[5], u0, v0, col);
                }
            }
            double[] c = a;
            a = b;
            b = c;
        }
    }

    // ---------------------------------------------------------------- the light

    /**
     * What his light throws around: its colour, by its strength (0 to 1, in 512 steps), for LIGHT_LAYER: 1 - (1 - light) ^ 2.2 gives
     * there what adding light gives, on anything that isn't black.
     */
    private static final double[] GLOW = { 233, 237, 158 };
    private static final int[] LIT = new int[513];

    static {
        for (int i = 0; i < LIT.length; ++i) {
            double[] c = new double[3];
            for (int k = 0; k < 3; ++k) {
                c[k] = 255 * (1 - Math.pow(1 - i / 512.0 * Math.pow((GLOW[k] / 255 + .055) / 1.055, 2.4), 2.2));
            }
            LIT[i] = color(c[0], c[1], c[2], 1);
        }
    }

    /** Where its edge, the yellow band inside it and its heart are in gunha_beam.png (how much the surface faces the eye). */
    static final double RIM = .04, INNER = .28, CORE = .95;

    /** A quad of his beam: face: how much the light's surface faces the eye at each corner; a: 1, less for an eye inside it. */
    void body(double[] p, double[] face, double a) {
        int i = beam.add(0, LightmapTextureManager.MAX_LIGHT_COORDINATE), rgb = color(255, 255, 255, a);
        for (int e = 0; e < 4; ++e) {
            corner(beam, i, e, p[3 * e], p[3 * e + 1], p[3 * e + 2], (.5 + face[e] * 255) / 256, .5, rgb);
        }
    }

    /** A plain disc of light facing the eye. */
    void disc(Vec3d c, double r, double tone) {
        double[] face = { tone, tone, tone, tone };
        for (int i = 0; i < 32; i += 2) {   // a quad is two of its slices
            double[] p = { c.x, c.y, c.z, 0, 0, 0, 0, 0, 0, 0, 0, 0 };
            for (int e = 0; e < 3; ++e) {
                double q = Math.PI * (i + e) / 16, x = Math.cos(q) * r, y = Math.sin(q) * r;
                p[3 + 3 * e] = c.x + right.x * x + up.x * y;
                p[4 + 3 * e] = c.y + right.y * x + up.y * y;
                p[5 + 3 * e] = c.z + right.z * x + up.z * y;
            }
            body(p, face, 1);
        }
    }

    /** A quad of added light: its corners (x, y, z, how strong). */
    void glow(double[] a, double[] b, double[] c, double[] d) {
        if (a[3] + b[3] + c[3] + d[3] < .004) {
            return;
        }
        int i = glow.add(0, 0), e = 0;
        for (double[] p : new double[][] { a, b, c, d }) {
            corner(glow, i, e++, p[0], p[1], p[2], 0, 0, LIT[(int) Math.round(512 * MathHelper.clamp(p[3], 0, 1))]);
        }
    }

    /** The light all around the eye. */
    void veil(double a) {
        if (a > .005) {
            Vec3d c = eye.add(fwd.multiply(.12)), x = right.multiply(1.5), y = up.multiply(1.5);
            Vec3d[] q = { c.subtract(x).subtract(y), c.add(x).subtract(y), c.add(x).add(y), c.subtract(x).add(y) };
            double[][] w = new double[4][];
            for (int i = 0; i < 4; ++i) {
                w[i] = new double[] { q[i].x, q[i].y, q[i].z, a };
            }
            glow(w[0], w[1], w[2], w[3]);
        }
    }

    private static final double[] RADII = { 0, .25, .5, .7, .86, 1 };

    /** A round light facing the eye that dies before it meets the ground; pool: the light it throws on it. */
    void flare(Vec3d c, double r, double a, boolean pool) {
        if (a <= .01 || r <= .01) {
            return;
        }
        double g = ground.at(c.x, c.y, c.z), h = Double.isNaN(g) ? 1e9 : Math.max(.01, c.y - g - .01);
        int n = 40;
        double[][] was = null;
        for (int i = 0; i <= n; ++i) {
            double q = 2 * Math.PI * i / n;
            Vec3d w = right.multiply(Math.cos(q)).add(up.multiply(Math.sin(q)));
            double l = w.y < 0 ? Math.min(r, h / Math.max(1e-6, -w.y)) : r;
            double[][] now = new double[RADII.length][];
            for (int k = 0; k < RADII.length; ++k) {
                now[k] = new double[] { c.x + w.x * l * RADII[k], c.y + w.y * l * RADII[k], c.z + w.z * l * RADII[k], a * Math.pow(1 - RADII[k], 1.6) };
            }
            fan(was, now);
            was = now;
        }
        if (pool && h < r) {
            double s = a * .8 * (1 - h / r);
            was = null;
            for (int i = 0; i <= n; ++i) {
                double q = 2 * Math.PI * i / n, x = Math.cos(q) * r * 1.15, z = Math.sin(q) * r * 1.15;
                double[][] now = new double[RADII.length][];
                for (int k = 0; k < RADII.length; ++k) {
                    now[k] = new double[] { c.x + x * RADII[k], g + .012, c.z + z * RADII[k], s * Math.pow(1 - RADII[k], 1.8) };
                }
                fan(was, now);
                was = now;
            }
        }
    }

    private void fan(double[][] was, double[][] now) {
        for (int k = 0; was != null && k + 1 < now.length; ++k) {
            glow(was[k], now[k], now[k + 1], was[k + 1]);
        }
    }

}
