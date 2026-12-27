package cn.academy.cyborg.client;

import cn.academy.Resources;
import cn.academy.enemy.client.BoneModel;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/**
 * Draws a cyborg arm (client only): a long supple tentacle of synthetic skin over a string of short bones, a child's hand at
 * its end. The sixteen arms of Kuroyoru Umidori (ordinary hands: the lances are her power), the extra arm of a player, a
 * modified one: anthracite artificial muscle like his other parts, thicker, four long muscles turning slowly along it and no bone
 * showing, a bigger hand, an ejection port in its palm (the user's choice, 2026-12-15: see CYBORG.md). The same functions (curve,
 * coil, the tube, the frames of the hand and of the socket) as tools/kuroyoru/cyborg_arm.py, which previews them; the hand, the
 * port and the socket are modelled by tools/kuroyoru/props.py (models/entity/cyborg_arm.bin, its baked texture
 * textures/entities/cyborg_arm.png). Space: blocks, +y up.
 */
public final class CyborgArmRender {

    private CyborgArmRender() {}

    /** How long an arm is when nothing pulls it; its radius at its root, at the wrist. */
    public static final float REST = 2.3f;
    private static final float THICK = 0.030f, THIN = 0.023f;
    /** The arm of a player: its radius at its root, at the wrist; its long muscles (how many, how deep, how many turns they make
     *  along it); how much bigger its hand is than hers. */
    private static final float MUSCLE_THICK = 0.056f, MUSCLE_THIN = 0.034f, LOBES = 4, LOBE = 0.085f, TURNS = 0.55f, HAND = 1.5f;
    private static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");


    /** The hand, the port in the palm of a player's arm and the socket (tools/kuroyoru/props.py): their materials (skin, its pink,
     *  the nails, steel, dark, then the glow of the port), their baked texture. The hand is baked white: it takes the colors of its
     *  arm. */
    private static final int SKIN = 0, BAKED = 5, PORT = 5;
    public static final Identifier TEXTURE = Resources.getTexture("entities/cyborg_arm");
    private static final RenderLayer BODY = RenderLayer.of("academy_cyborg_arm", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 16, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    private static final float[] WHITE = { 1, 1, 1 }, CYAN = { 0.72f, 0.94f, 1.0f };
    /** Her arms, like the official sketch (the user's choice, 2026-12-15): pale glossy synthetic skin, pink where they are rooted
     *  and at the wrist; her hands the same, their nails paler. */
    private static final float[] SKIN_A = { 0.95f, 0.875f, 0.83f }, PINK_A = { 0.92f, 0.60f, 0.58f };
    private static final float[][] HER = { SKIN_A, PINK_A, { 0.98f, 0.90f, 0.88f }, WHITE, WHITE, CYAN };
    /** The arm of a player: anthracite, its hand too. */
    private static final float[][] HIS = { { 0.25f, 0.255f, 0.28f }, { 0.25f, 0.255f, 0.28f }, { 0.16f, 0.16f, 0.18f }, WHITE, WHITE,
            CYAN };

    /** Where an arm is. The directions don't have to be unit vectors. */
    public static final class Arm {
        /** Where it is rooted, where it leaves toward. */
        public final float[] root = new float[3], out = new float[3];
        /** Its wrist, where its palm faces, where its fingers point, the direction in which the arm gets there. */
        public final float[] wrist = new float[3], palm = new float[3], fingers = new float[3], arrival = new float[3];
        /** How long it is (REST, less when it comes out). */
        public float length = REST;
        /** How much it is wound around the vertical axis (0 to 1: her shell), on which side it starts, at which height. */
        public float shell;
        public int side = 1;
        public float shellHeight;
        /** The ground, which it doesn't go through. */
        public float floor = -1e6f;
        /** It undulates in its own way. */
        public float seed;
        /** The modified arm of a player: anthracite muscle, an ejection port in its palm; the collar of its mount is its socket. */
        public boolean nozzle;
    }

    private static final int MAX = 100, MAX_SIDES = 16, STRIDE = 10;
    // scratch (the render thread only): the line, and around it the corners of the tube (where, its normal, how light)
    private static final float[] LINE = new float[(MAX + 1) * 3], WOUND = new float[(MAX + 1) * 3],
            RING = new float[(MAX + 1) * MAX_SIDES * STRIDE];

    private static float length(float x, float y, float z) {
        return MathHelper.sqrt(x * x + y * y + z * z);
    }

    private static void unit(float[] v, float[] out) {
        float n = length(v[0], v[1], v[2]);
        float k = n < 1e-6f ? 0 : 1 / n;
        out[0] = v[0] * k;
        out[1] = v[1] * k;
        out[2] = n < 1e-6f ? 1 : v[2] * k;
    }

    private static void cross(float[] a, float[] b, float[] out) {
        float x = a[1] * b[2] - a[2] * b[1], y = a[2] * b[0] - a[0] * b[2], z = a[0] * b[1] - a[1] * b[0];
        out[0] = x;
        out[1] = y;
        out[2] = z;
    }

    private static final float[] UP = { 0, 1, 0 }, EAST = { 1, 0, 0 };

    /** A unit vector perpendicular to d (a unit vector). */
    private static void across(float[] d, float[] out) {
        cross(d, Math.abs(d[1]) < 0.9f ? UP : EAST, out);
        unit(out, out);
    }

    /** Its line from its root to the wrist: what it doesn't need of its length hangs in loose curves; it undulates. */
    private static void curve(Arm a, float t, int n) {
        float dx = a.wrist[0] - a.root[0], dy = a.wrist[1] - a.root[1], dz = a.wrist[2] - a.root[2];
        float d = length(dx, dy, dz), slack = MathHelper.sqrt(Math.max(0, a.length * a.length - d * d));
        float[] m0 = new float[3], m1 = new float[3], ax = new float[3], n1 = new float[3], n2 = new float[3];
        unit(a.out, m0);
        unit(a.arrival, m1);
        if (d > 1e-3f) {
            ax[0] = dx / d;
            ax[1] = dy / d;
            ax[2] = dz / d;
        } else {
            unit(a.out, ax);
        }
        across(ax, n1);
        cross(ax, n1, n2);
        float k0 = 1.05f * d + 0.55f * slack, k1 = 0.95f * d + 0.45f * slack, amp = (0.035f + 0.060f * slack) *
                Math.min(1, a.length / REST);
        for (int i = 0; i <= n; ++i) {
            float s = i / (float) n, s2 = s * s, s3 = s2 * s;
            float h0 = 2 * s3 - 3 * s2 + 1, h1 = s3 - 2 * s2 + s, h2 = 3 * s2 - 2 * s3, h3 = s3 - s2;
            float e = MathHelper.sin((float) Math.PI * s) * amp;
            float e1 = e * MathHelper.sin(7.2f * s - 0.15f * t + a.seed), e2 = e * MathHelper.cos(5.9f * s - 0.12f * t + a.seed * 1.7f);
            for (int k = 0; k < 3; ++k) {
                LINE[i * 3 + k] = a.root[k] * h0 + m0[k] * k0 * h1 + a.wrist[k] * h2 + m1[k] * k1 * h3 + n1[k] * e1 + n2[k] * e2;
            }
            LINE[i * 3 + 1] = Math.max(LINE[i * 3 + 1], a.floor + THICK);
        }
    }

    /** Its line wound around her (2.6 turns), a cocoon narrower at the top and at the bottom. */
    private static void coil(Arm a, float t, int n) {
        for (int i = 0; i <= n; ++i) {
            float s = i / (float) n, an = (float) (2 * Math.PI) * 2.6f * s;
            float y = a.shellHeight + 0.11f * (s - 0.5f) + 0.045f * MathHelper.sin(an * 0.9f + a.seed * 2.1f);
            float q = (y - 0.80f) / 1.10f;
            float r = 0.53f * MathHelper.sqrt(Math.max(0.12f, 1 - q * q)) + 0.018f * MathHelper.sin(0.2f * t + a.seed * 3 + 5 * s);
            float k = Math.min(1, s / 0.10f);
            k = k * k * (3 - 2 * k);
            WOUND[i * 3] = MathHelper.lerp(k, a.root[0], a.side * r * MathHelper.cos(an));
            WOUND[i * 3 + 1] = MathHelper.lerp(k, a.root[1], Math.max(THICK, y));
            WOUND[i * 3 + 2] = MathHelper.lerp(k, a.root[2], -r * MathHelper.sin(an));
        }
    }

    /**
     * Draws it in the current space (blocks, +y up). t: ticks; near: its details; light: the light on it.
     */
    public static void draw(MatrixStack ms, VertexConsumerProvider vcp, Arm a, float t, boolean near, int light, int overlay) {
        float g = Math.min(1, a.length / REST);
        int n = a.shell > 0.02f ? near ? 100 : 60 : near ? 44 : 22, sides = a.nozzle ? near ? 16 : 8 : near ? 10 : 6;
        curve(a, t, n);
        float[] wrist = a.wrist, palm = a.palm, fingers = a.fingers;
        if (a.shell > 0.02f) {
            coil(a, t, n);
            float k = a.shell;
            for (int i = 0; i < (n + 1) * 3; ++i) {
                LINE[i] = MathHelper.lerp(k, LINE[i], WOUND[i]);
            }
            int e = n * 3;
            wrist = new float[] { LINE[e], LINE[e + 1], LINE[e + 2] };
            palm = new float[] { MathHelper.lerp(k, palm[0], LINE[e]), palm[1] * (1 - k), MathHelper.lerp(k, palm[2], LINE[e + 2]) };
            fingers = new float[] { MathHelper.lerp(k, fingers[0], (LINE[e] - LINE[e - 6]) * 12),
                    MathHelper.lerp(k, fingers[1], (LINE[e + 1] - LINE[e - 5]) * 12),
                    MathHelper.lerp(k, fingers[2], (LINE[e + 2] - LINE[e - 4]) * 12) };
        }
        tube(ms.peek(), vcp.getBuffer(RenderLayer.getEntityCutout(SOLID)), n, sides, near, a.nozzle, light, overlay);
        BoneModel model = BoneModel.get("cyborg_arm");
        if (model == null) {
            return;
        }
        Matrix4f[] w = new Matrix4f[model.names.length];
        w[model.bone("hand")] = hand(wrist, palm, fingers).scale(a.nozzle ? HAND : Math.min(1, 0.25f + g * 0.75f));
        if (a.nozzle) {   // (its socket is the collar of the mount on his back: CyborgPartsRender)
            w[model.bone("nozzle")] = w[model.bone("hand")];
        } else {
            w[model.bone("socket")] = socket(a.root, a.out);
        }
        float[][] colors = a.nozzle ? HIS : HER;
        model.draw(ms, w, vcp.getBuffer(BODY), colors, m -> m < BAKED, true, near, light, overlay);
        if (a.nozzle) {   // its glow
            model.draw(ms, w, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID)), colors, m -> m == PORT, false, near,
                    LightmapTextureManager.MAX_LIGHT_COORDINATE, overlay);
        }
    }

    /** The tube along LINE: smooth, its short bones hardly swelling under a glossy skin (a light along its top). That of a player
     *  (muscle): its four long muscles turning slowly around it, darker between them. */
    private static void tube(MatrixStack.Entry en, VertexConsumer vc, int n, int sides, boolean near, boolean muscle, int light,
                             int overlay) {
        float[] d = new float[3], n1 = new float[3], n2 = new float[3];
        for (int i = 0; i <= n; ++i) {
            int a = Math.max(0, i - 1) * 3, b = Math.min(n, i + 1) * 3;
            d[0] = LINE[b] - LINE[a];
            d[1] = LINE[b + 1] - LINE[a + 1];
            d[2] = LINE[b + 2] - LINE[a + 2];
            unit(d, d);
            if (i == 0) {
                across(d, n1);
            } else {   // it doesn't twist
                float k = n1[0] * d[0] + n1[1] * d[1] + n1[2] * d[2];
                n1[0] -= d[0] * k;
                n1[1] -= d[1] * k;
                n1[2] -= d[2] * k;
                unit(n1, n1);
            }
            cross(d, n1, n2);
            float f = i / (float) n, r = muscle ? MathHelper.lerp(f, MUSCLE_THICK, MUSCLE_THIN) :
                    MathHelper.lerp(f, THICK, THIN) * (i % 2 == 1 || !near ? 1 : 0.95f);
            float turn = (float) (2 * Math.PI) * TURNS * f;
            for (int j = 0; j < sides; ++j) {
                float an = (float) (2 * Math.PI) * j / sides, c = MathHelper.cos(an), s = MathHelper.sin(an);
                float rr = r, dr = 0, shade = 1;
                if (muscle) {   // its radius around it: four lobes; its normal, that of the outline (r e - dr/da t)
                    float l = LOBES * (an - turn);
                    rr = r * (1 + LOBE * MathHelper.cos(l));
                    dr = -r * LOBE * LOBES * MathHelper.sin(l);
                    shade = 0.84f + 0.16f * MathHelper.cos(l);
                }
                int o = (i * MAX_SIDES + j) * STRIDE;
                for (int k = 0; k < 3; ++k) {
                    float e = n1[k] * c + n2[k] * s, t = n2[k] * c - n1[k] * s;
                    RING[o + k] = LINE[i * 3 + k] + e * rr;
                    RING[o + 3 + k] = e * rr - t * dr;
                }
                float nl = length(RING[o + 3], RING[o + 4], RING[o + 5]), q = nl < 1e-6f ? 0 : 1 / nl;
                RING[o + 3] *= q;
                RING[o + 4] *= q;
                RING[o + 5] *= q;
                skin(muscle, f, o + 6);
                float sheen = muscle ? 0 : 0.30f * (float) Math.pow(Math.max(0, 0.25f * RING[o + 3] + 0.92f * RING[o + 4] + 0.30f * RING[o + 5]), 6);
                for (int k = 0; k < 3; ++k) {   // glossy, like a made thing (the wiki)
                    RING[o + 6 + k] = MathHelper.lerp(sheen, RING[o + 6 + k] * shade, 1);
                }
            }
        }
        for (int i = 0; i < n; ++i) {
            for (int j = 0; j < sides; ++j) {
                int next = (j + 1) % sides;
                corner(en, vc, i, j, light, overlay);
                corner(en, vc, i, next, light, overlay);
                corner(en, vc, i + 1, next, light, overlay);
                corner(en, vc, i + 1, j, light, overlay);
            }
        }
    }

    /** The color of the skin (f: how far from the root) into RING at o: hers pink where it is rooted and at the wrist. */
    private static void skin(boolean muscle, float f, int o) {
        float[] c = muscle ? HIS[SKIN] : SKIN_A;
        float k = 0;
        if (!muscle) {
            float root = MathHelper.clamp(1 - f / 0.16f, 0, 1), wrist = MathHelper.clamp((f - 0.86f) / 0.14f, 0, 1);
            k = 0.85f * Math.max(root * root * (3 - 2 * root), wrist * wrist * (3 - 2 * wrist));
        }
        for (int m = 0; m < 3; ++m) {
            RING[o + m] = MathHelper.lerp(k, c[m], PINK_A[m]);
        }
    }

    private static void corner(MatrixStack.Entry en, VertexConsumer vc, int i, int j, int light, int overlay) {
        int o = (i * MAX_SIDES + j) * STRIDE;
        vc.vertex(en, RING[o], RING[o + 1], RING[o + 2]).color(RING[o + 6], RING[o + 7], RING[o + 8], 1f).texture(0.5f, 0.5f)
                .overlay(overlay).light(light).normal(en, RING[o + 3], RING[o + 4], RING[o + 5]);
    }

    /** The matrix of the hand: its palm turned to palm, its fingers toward fingers (as much as they can). */
    private static Matrix4f hand(float[] wrist, float[] palm, float[] fingers) {
        float[] y = new float[3], z = new float[3], x = new float[3];
        unit(palm, y);
        y[0] = -y[0];
        y[1] = -y[1];
        y[2] = -y[2];
        float k = fingers[0] * y[0] + fingers[1] * y[1] + fingers[2] * y[2];
        z[0] = fingers[0] - y[0] * k;
        z[1] = fingers[1] - y[1] * k;
        z[2] = fingers[2] - y[2] * k;
        if (length(z[0], z[1], z[2]) < 1e-3f) {
            across(y, z);
        }
        unit(z, z);
        cross(y, z, x);
        return frame(x, y, z, wrist);
    }

    /** The matrix of the steel collar it is rooted in. */
    private static Matrix4f socket(float[] at, float[] dir) {
        float[] x = new float[3], y = new float[3], z = new float[3];
        unit(dir, z);
        cross(Math.abs(z[1]) < 0.9f ? UP : EAST, z, x);
        unit(x, x);
        cross(z, x, y);
        return frame(x, y, z, at);
    }

    private static Matrix4f frame(float[] x, float[] y, float[] z, float[] o) {
        return new Matrix4f(x[0], x[1], x[2], 0, y[0], y[1], y[2], 0, z[0], z[1], z[2], 0, o[0], o[1], o[2], 1);
    }

}
