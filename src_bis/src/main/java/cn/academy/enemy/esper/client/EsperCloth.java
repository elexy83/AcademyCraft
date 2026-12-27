package cn.academy.enemy.esper.client;

import cn.academy.client.render.util.ClothMesh;
import cn.academy.enemy.esper.EntityRogueEsper;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

import java.util.Map;

/**
 * What hangs from the waist of some rogue espers, computed every frame over the player model (client only): the gang
 * leaders' long coat, its tails down to the calves, open in front, its hem embroidered with their power, and the sukeban's
 * pleated skirt down to her ankles. The user's choice 1B and 2B of 2026-12-15 (tools/esper/previews/esper_cloth_options.png);
 * they were painted on the legs. It sways, streams back with their speed, the legs push it; nothing lifts the skirt. The
 * same functions (tails, skirt, hang, push, the colors) as tools/esper/esper_cloth.py, which previews it: change both. In
 * pixels: x to his left, y up from his feet (his waist at 12), z in front of him; drawn in the space of his torso.
 */
final class EsperCloth {

    /** A leader's coat: its colors (0xRRGGBB), its hem's embroidery. */
    record Coat(int color, int lining, int facing, Hem hem) {}

    /** The embroidery of column i of the tails, k rows up from the hem (front: how much the column faces forward); -1: none. */
    interface Hem {
        int at(int i, int k, float front);
    }

    /** Flames licking up from the hem (how high, every two columns): yellow, orange, red. */
    private static final int[] LICKS = { 1, 2, 3, 2, 1, 3, 2, 1, 2, 3, 1, 2 }, FLAME = { 0xFCBA40, 0xE8641E, 0xB02418 };
    /** Little blocks embroidered as if they rose from the hem, the biggest at its bottom: column, rows up. */
    private static final int[][] RISING = { { 6, 0 }, { 7, 0 }, { 6, 1 }, { 7, 1 }, { 20, 1 }, { 21, 1 }, { 20, 2 }, { 21, 2 },
            { 12, 2 }, { 13, 2 }, { 12, 3 }, { 13, 3 }, { 10, 4 }, { 17, 5 }, { 9, 6 }, { 15, 7 } };
    private static final int MIND = 0x4E3084;

    /** The leaders' coats, by power (the coats painted on their torsos and arms: tools/esper/esper_skins.py). */
    static final Map<String, Coat> COATS = Map.of(
            "pyrokinesis", new Coat(0x18181C, 0xA4181E, 0xA4181E,   // black, lined with red, flames
                    (i, k, front) -> front <= 0.35f && k < LICKS[(i / 2) % LICKS.length] ? FLAME[k] : -1),
            "telekinesis", new Coat(MIND, 0xD0C6F0, 0xD0C6F0,   // violet, lined with pale silk, white blocks
                    (i, k, front) -> front <= 0.35f && rising(i, k) ? mix(MIND, 0xF4F0FF, 0.35f + 0.5f * k / 8) : -1));

    /** The skin of the sukeban (rogue_esper_6: tools/esper/esper_girls.py#sukeban); her skirt's navy pleats. */
    static final int SUKEBAN = EntityRogueEsper.GIRLS;
    /** How much of their steps those who wear it take: a mob's legs swing up to 80 degrees, the cloth would follow. */
    static final float STEP = 0.5f;
    private static final int PLEAT = 0x2C3046, PLEAT_DARK = 0x1E2030, PLEAT_LIGHT = 0x484E6C, SKIRT_INSIDE = 0x202232;

    private static final int TAILS_NU = 30, TAILS_NV = 10, SKIRT_NU = 36, SKIRT_NV = 11;
    /** From a pixel over the waist (over the bottom of the coat painted on the torso, of the sailor top) down. */
    private static final float TAILS_TOP = 13, TAILS_HEM = 2.4f, SKIRT_TOP = 12.9f, SKIRT_HEM = 1.3f;
    /** Half a leg (its outer layer included), what the cloth keeps between itself and a leg. */
    private static final float LEG = 2.25f, MARGIN = 0.2f;
    private static final float PI = (float) Math.PI;

    /** A leader's coat (null if his power has none), null for the others. */
    static Coat coat(EntityRogueEsper e) {
        return e.isLeader() ? COATS.get(e.getPower().id) : null;
    }

    /** Whether something hangs from his waist: a leader's coat, the sukeban's skirt. */
    static boolean wears(EntityRogueEsper e) {
        return e.isLeader() ? COATS.containsKey(e.getPower().id) : e.getSkin() == SUKEBAN;
    }

    private final float t, speed;
    /** Per leg: x of its middle, its hip (y, z), its direction down along it (y, z). */
    private final float[][] legs = new float[2][];

    /** @param t ticks, speed: 0 to 1 */
    EsperCloth(PlayerEntityModel<?> m, float t, float speed) {
        this.t = t;
        this.speed = speed;
        legs[0] = leg(m, m.rightLeg);
        legs[1] = leg(m, m.leftLeg);
    }

    private static float[] leg(PlayerEntityModel<?> m, ModelPart part) {
        Vector3f hip = ClothMesh.onTorso(m.body, ClothMesh.onPart(part, 0, 0, 0));
        Vector3f foot = ClothMesh.onTorso(m.body, ClothMesh.onPart(part, 0, 12, 0));
        float dy = foot.y - hip.y, dz = foot.z - hip.z, n = Math.max(1e-4f, MathHelper.sqrt(dy * dy + dz * dz));
        dy /= n;
        dz /= n;
        if (dy > -0.05f) {   // nearly level (sitting): still a little down
            dy = -0.05f;
            dz = Math.copySign(MathHelper.sqrt(1 - dy * dy), dz);
        }
        return new float[] { hip.x, hip.y, hip.z, dy, dz };
    }

    /** z of the front (side 1) or the back (side -1) of leg k at the height y; under the foot, the foot's edge. */
    private float face(int k, int side, float y) {
        float[] l = legs[k];
        float ny = l[4], nz = -l[3];   // its front, turned with it
        float along = MathHelper.clamp((y - l[1] - side * ny * LEG) / l[3], 0, 12);
        return l[2] + l[4] * along + side * nz * LEG;
    }

    private static float smoothstep(float a, float b, float x) {
        float k = MathHelper.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** The cloth kept out of the legs: pushed forward by a leg swung forward, back by a leg swung back (front: cos a). */
    private float push(float x, float y, float z, float front) {
        float forward = 0, back = 0;
        for (int k = 0; k < 2; ++k) {
            float w = 1 - smoothstep(LEG + 0.2f, LEG + 1.6f, Math.abs(x - legs[k][0]));
            if (w > 0) {
                forward = Math.max(forward, w * Math.max(0, face(k, 1, y) + MARGIN - z));
                back = Math.max(back, w * Math.max(0, z - face(k, -1, y) + MARGIN));
            }
        }
        return z + smoothstep(-0.2f, 0.5f, front) * forward - smoothstep(-0.2f, 0.5f, -front) * back;
    }

    /**
     * A point of what hangs from the waist, a around it (0 in front, toward his left), v down (0 to 1), at the height y: on
     * a rounded box (w, d its half width and depth), waving, streaming back with his speed (lifted by lift), out of his legs.
     */
    private void hang(float a, float v, float w, float d, float round, float sway, float stream, float lift, float y,
                      float[] o) {
        float s = MathHelper.sin(a), c = MathHelper.cos(a), low = v * v;
        float x = w * Math.copySign((float) Math.pow(Math.abs(s), round), s);
        float z = d * Math.copySign((float) Math.pow(Math.abs(c), round), c);
        float wave = sway * low * MathHelper.sin(t * 0.16f + a * 2.2f - v * 2.6f), r = Math.max(0.5f, MathHelper.sqrt(x * x + z * z));
        x += x / r * wave;
        z += z / r * wave - stream * speed * low * (0.35f + 0.65f * Math.max(0, -c));
        y += lift * speed * low;
        o[0] = x;
        o[1] = y;
        o[2] = push(x, y, z, c);
    }

    /** The coat's tails, from the left edge of its opening in front, around his back, to the right one. */
    private void tails(float u, float v, float[] o) {
        float k = (float) Math.pow(v, 1.2), w = 4.42f + 1.25f * k, edge = 2.0f + 0.9f * v;
        float a0 = (float) Math.asin(Math.min(1, Math.pow(edge / w, 1 / 0.55))), a = a0 + (2 * PI - 2 * a0) * u;
        float fold = 1 + 0.05f * v * MathHelper.sin(a * 7 + 0.5f);
        hang(a, v, w * fold, (2.45f + k) * fold, 0.55f, 0.35f, 4, 1.2f, TAILS_TOP - (TAILS_TOP - TAILS_HEM) * v, o);
    }

    /** The skirt, all around her, a pleat every other column. */
    private void skirt(float u, float v, float[] o) {
        float k = (float) Math.pow(v, 1.1), pleat = 1 + (0.045f * v + 0.01f) * (Math.round(u * SKIRT_NU) % 2 == 0 ? 1 : -1);
        hang(2 * PI * u, v, (4.36f + 0.9f * k) * pleat, (2.45f + 1.05f * k) * pleat, 0.6f, 0.25f, 1.5f, 0,
                SKIRT_TOP - (SKIRT_TOP - SKIRT_HEM) * v, o);
    }

    /** Draws the tails of a leader's coat (coat), or the skirt (null); the matrices: those of his torso. */
    void draw(MatrixStack.Entry en, VertexConsumer vc, int light, int overlay, Coat coat) {
        ClothMesh.Inside axis = (x, y, z, j, o) -> {   // around his middle
            o[0] = 0;
            o[1] = y;
            o[2] = 0;
        };
        if (coat != null) {
            ClothMesh.draw(en, vc, light, overlay, this::tails, TAILS_NU, TAILS_NV, axis, (i, j) -> tailsColor(coat, i, j),
                    (i, j) -> coat.lining(), 24, false);
        } else {
            ClothMesh.draw(en, vc, light, overlay, this::skirt, SKIRT_NU, SKIRT_NV, axis, EsperCloth::skirtColor,
                    (i, j) -> SKIRT_INSIDE, 24, true);
        }
    }

    // ---- The colors

    private static int tailsColor(Coat coat, int i, int j) {
        if (i == 0 || i == TAILS_NU - 1) {   // the facing along the opening
            return coat.facing();
        }
        int e = coat.hem().at(i, TAILS_NV - 1 - j, MathHelper.cos(2 * PI * (i + 0.5f) / TAILS_NU));
        if (e >= 0) {
            return e;
        }
        return scale(coat.color(), (0.96f - 0.08f * (j + 0.5f) / TAILS_NV) * (1 + 0.08f * jitter(i, j)));
    }

    private static int skirtColor(int i, int j) {
        if (j == SKIRT_NV - 1) {
            return mix(PLEAT_DARK, PLEAT, 0.3f);
        }
        return i % 4 == 0 && j > 0 ? PLEAT_LIGHT : (i % 2 == 0 ? PLEAT : PLEAT_DARK);
    }

    private static boolean rising(int i, int k) {
        for (int[] b : RISING) {
            if (b[0] == i && b[1] == k) {
                return true;
            }
        }
        return false;
    }

    /** -0.5 to 0.5, the same for a cell every frame (and in esper_cloth.py). */
    private static float jitter(int i, int j) {
        int h = i * 374761393 + j * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 255) / 255f - 0.5f;
    }

    private static int mix(int a, int b, float k) {
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) {
            int ca = (a >> s) & 255, cb = (b >> s) & 255;
            out |= (int) (ca + (cb - ca) * k + 0.5f) << s;
        }
        return out;
    }

    private static int scale(int c, float k) {
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) {
            out |= Math.min(255, (int) (((c >> s) & 255) * k + 0.5f)) << s;
        }
        return out;
    }

}
