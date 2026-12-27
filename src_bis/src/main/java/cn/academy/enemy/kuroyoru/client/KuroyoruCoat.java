package cn.academy.enemy.kuroyoru.client;

import cn.academy.client.render.util.ClothMesh;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/**
 * The white hooded coat of Kuroyoru Umidori, worn like a cape (the sleeves hang empty), drawn over the player model (client
 * only): the hood follows her head, the rest hangs from her torso, waves, streams back with her speed, rises when she falls,
 * stays behind her arms, her legs, the dolphin she holds; drawn by ClothMesh. The same functions (hood, rim, cape, sleeve,
 * cloth) as tools/kuroyoru/kuroyoru_look.py, which previews it: change both. Computed in pixels: x to her left, y up from her
 * feet (her neck at 24), z in front of her.
 */
final class KuroyoruCoat {

    /** White, like the official sketch 1.5 and the wiki (the user's choice, 2026-12-15; it was dark grey, like the sketch 1.0). */
    private static final int COAT = 0xE2E4E9, LINING = 0xB8BEC8, HEM = 0xC6CAD2;   // (226, 228, 233), (184, 190, 200)...

    /** The arch of the hood seen from the front (her left half, from the bottom to the top), from her neck. */
    private static final float[][] ARCH = { { 5.45f, -1.4f }, { 5.65f, 0.6f }, { 5.7f, 2.6f }, { 5.7f, 4.6f }, { 5.65f, 6.6f },
            { 5.35f, 8.4f }, { 4.3f, 9.8f }, { 2.2f, 10.5f }, { 0, 10.7f } };
    /** The hood from its rim to the back: z, how wide the arch still is. */
    private static final float[][] DEPTH = { { 4.1f, 1 }, { 2.2f, 1.02f }, { 0, 1.04f }, { -2.2f, 1.04f }, { -4.2f, 1 },
            { -5.5f, 0.88f }, { -6.6f, 0.56f }, { -7, 0 } };
    /** The cape from the neck to the hem: y, half its width, z of its back, z of its front edges. */
    private static final float[][] CAPE = { { 25.5f, 4.3f, -3.9f, 2.2f }, { 25, 6.7f, -3.7f, 2.8f }, { 24.4f, 8.3f, -3.6f, 2.7f },
            { 22, 8.9f, -3.5f, 2 }, { 18.4f, 9.1f, -3.7f, 1.3f }, { 15, 9.4f, -4, 0.9f }, { 11.4f, 9.8f, -4.4f, 0.6f },
            { 7.6f, 10.4f, -5, 0.2f }, { 4, 11.1f, -5.7f, -0.2f } };
    private static final float SLEEVE = 13.5f, SLEEVE_TOP = 24.4f - 0.8f;

    private final float t, speed, lift;
    /** What pushes the cloth: from, to, radius. */
    private final float[][] limbs = new float[5][];
    private final float[] row = new float[4];

    /** @param t ticks, speed: 0 to 1, lift: how fast she falls (-0.4 to 1) */
    KuroyoruCoat(PlayerEntityModel<?> m, float t, float speed, float lift) {
        this.t = t;
        this.speed = speed;
        this.lift = lift;
        limb(0, m, m.rightArm, -0.5f, 9.5f, 2.5f);
        limb(1, m, m.leftArm, 0.5f, 9.5f, 2.5f);
        limb(2, m, m.rightLeg, 0, 11, 2.7f);
        limb(3, m, m.leftLeg, 0, 11, 2.7f);
        Vector3f c = dolphin(m.leftArm), tail = new Vector3f(DOLPHIN).mul(-12.5f).add(c);
        set(4, ClothMesh.onTorso(m.body, new Vector3f(c.x, 24 - c.y, -c.z)),
                ClothMesh.onTorso(m.body, new Vector3f(tail.x, 24 - tail.y, -tail.z)), 2.6f);
    }

    /** Where the nose of the dolphin points (her space). */
    static final Vector3f DOLPHIN = new Vector3f(-0.40f, -0.12f, 0.90f).normalize();

    /** The middle of the dolphin under her left arm (her space, pixels). */
    static Vector3f dolphin(ModelPart arm) {
        Vector3f p = ClothMesh.onPart(arm, 0.5f, 7.2f, 0);
        return new Vector3f(p.x - 2.5f, 24 - p.y - 1.4f, -p.z + 1.8f);
    }

    private void limb(int i, PlayerEntityModel<?> m, ModelPart p, float x, float length, float r) {
        set(i, ClothMesh.onTorso(m.body, ClothMesh.onPart(p, x, 0, 0)), ClothMesh.onTorso(m.body, ClothMesh.onPart(p, x, length, 0)), r);
    }

    private void set(int i, Vector3f a, Vector3f b, float r) {
        limbs[i] = new float[] { a.x, a.y, a.z, b.x, b.y, b.z, r };
    }

    private static float smoothstep(float a, float b, float x) {
        float k = MathHelper.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static void table(float[][] rows, float x, float[] out) {
        float f = MathHelper.clamp(x, 0, 1) * (rows.length - 1);
        int i = Math.min((int) f, rows.length - 2);
        f -= i;
        for (int k = 0; k < rows[0].length; ++k) {
            out[k] = rows[i][k] + (rows[i + 1][k] - rows[i][k]) * f;
        }
    }

    // ---- The hood, in the space of her head (from her neck)

    private void hood(float u, float v, float[] o) {
        table(ARCH, 1 - Math.abs(2 * u - 1), row);
        float x = row[0], y = row[1];
        table(DEPTH, v, row);
        float z = row[0], k = row[1];
        z -= 1.6f * (1 - v) * (1 - MathHelper.clamp(y, 0, 10.7f) / 10.7f);
        float s = MathHelper.sin((float) Math.PI * Math.min(1, v * 1.15f)), peak = s * s * Math.max(0, y - 7) / 3.7f;
        if (y > 3) {
            y = 3 + (y - 3) * (0.25f + 0.75f * k);
        }
        o[0] = (u <= 0.5f ? 1 : -1) * x * k;
        o[1] = y + 0.55f * peak;
        o[2] = z;
    }

    /** The thick hem around its opening. */
    private void rim(float u, float w, float[] o) {
        hood(u, 0, o);
        float ox = o[0], oy = Math.max(0, o[1] - 4), n = Math.max(1e-3f, MathHelper.sqrt(ox * ox + oy * oy));
        float a = (float) Math.PI * (1.5f * w - 0.5f), r = 0.42f * MathHelper.cos(a) - 0.04f;
        o[0] += ox / n * r;
        o[1] += oy / n * r;
        o[2] += 0.42f * MathHelper.sin(a) + 0.1f;
    }

    // ---- The cape and its sleeves, in the space of her torso

    private void push(float[] p) {
        for (float[] c : limbs) {
            float ax = c[3] - c[0], ay = c[4] - c[1], az = c[5] - c[2];
            float k = ((p[0] - c[0]) * ax + (p[1] - c[1]) * ay + (p[2] - c[2]) * az) / (ax * ax + ay * ay + az * az);
            k = MathHelper.clamp(k, 0, 1);
            float qx = c[0] + ax * k, qy = c[1] + ay * k, qz = c[2] + az * k;
            float dx = p[0] - qx, dy = p[1] - qy, dz = p[2] - qz, n = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
            if (n < c[6]) {   // out of the limb, rather behind it
                dz -= (c[6] - n) * 0.8f;
                n = Math.max(MathHelper.sqrt(dx * dx + dy * dy + dz * dz), 1e-3f);
                p[0] = qx + dx * c[6] / n;
                p[1] = qy + dy * c[6] / n;
                p[2] = qz + dz * c[6] / n;
            }
        }
    }

    private void cape(float u, float v, float[] o) {
        table(CAPE, v, row);
        float y = row[0], w = row[1], zb = row[2], zf = row[3];
        float a = (float) Math.PI * u, c = MathHelper.cos(a), s = Math.max(0, MathHelper.sin(a));
        float x = w * Math.copySign((float) Math.pow(Math.abs(c), 0.62), c), z = zf + (zb - zf) * (float) Math.pow(s, 0.62);
        float low = smoothstep(0.15f, 1, v);
        float fold = low * (0.42f * MathHelper.sin(a * 11 + 0.4f) + 0.75f * MathHelper.sin(t * 0.17f + a * 2.2f - v * 2.6f));
        o[0] = x + c * fold;
        o[1] = y + (3.2f * speed + 7 * lift) * low * low;
        o[2] = z - s * fold - (0.8f + 8.5f * speed + 3 * lift) * low * low * (0.35f + 0.65f * s);
        push(o);
    }

    private void sleeve(int side, float u, float v, float[] o) {
        cape(side > 0 ? 0.27f : 0.83f, 0.16f + 0.60f * v, o);
        float a = (float) (2 * Math.PI) * u, k = smoothstep(0, 0.18f, v), free = Math.max(0, v - 0.45f) / 0.55f;
        float r = 1.02f + 0.16f * v;
        o[0] += side * (1.05f * k + 0.25f * free * MathHelper.sin(t * 0.21f + side)) + r * k * MathHelper.cos(a);
        o[1] = SLEEVE_TOP - SLEEVE * v * (1 - 0.25f * lift - 0.12f * speed);
        o[2] += -0.45f * k - free * 0.5f * (1 + MathHelper.sin(t * 0.16f + side)) + r * 1.05f * k * MathHelper.sin(a);
    }

    // ---- Drawing

    /** Draws the hood; the matrices: those of her head. */
    void drawHood(MatrixStack.Entry en, VertexConsumer vc, int light, int overlay) {
        ClothMesh.Inside head = (x, y, z, j, o) -> {
            o[0] = 0;
            o[1] = 4;
            o[2] = -1;
        };
        ClothMesh.draw(en, vc, light, overlay, this::hood, 16, 9, head, (i, j) -> COAT, (i, j) -> LINING, 0, false);
        ClothMesh.draw(en, vc, light, overlay, this::rim, 24, 4, head, (i, j) -> HEM, (i, j) -> HEM, 0, false);
    }

    /** Draws the cape and its empty sleeves; the matrices: those of her torso. */
    void drawCape(MatrixStack.Entry en, VertexConsumer vc, int light, int overlay) {
        ClothMesh.draw(en, vc, light, overlay, this::cape, 22, 14, (x, y, z, j, o) -> {   // up over her shoulders, outward below
            o[0] = 0;
            o[1] = y - Math.max(0, y - 22) * 4;
            o[2] = 1;
        }, (i, j) -> COAT, (i, j) -> LINING, 24, false);
        float[] p = new float[3];
        for (int side = -1; side <= 1; side += 2) {
            int s = side;
            ClothMesh.draw(en, vc, light, overlay, (u, v, o) -> sleeve(s, u, v, o), 8, 9, (x, y, z, j, o) -> {
                float cx = 0, cz = 0;
                for (int i = 0; i < 4; ++i) {   // the axis of the sleeve there
                    sleeve(s, i / 4f, (j + 0.5f) / 9, p);
                    cx += p[0] / 4;
                    cz += p[2] / 4;
                }
                o[0] = cx;
                o[1] = y;
                o[2] = cz;
            }, (i, j) -> COAT, (i, j) -> LINING, 24, false);
        }
    }

}
