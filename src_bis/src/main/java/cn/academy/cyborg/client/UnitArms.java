package cn.academy.cyborg.client;

import cn.academy.cyborg.CyborgSlot;
import cn.academy.cyborg.unit.TileTherapyUnit;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The four surgical arms of the Cyborg Therapy Unit (client only): what they do during an operation, and the inverse kinematics
 * that places them, the same as solve() in tools/cyborg/unit.py (with its default elbows). Space: blocks from the middle of the
 * bottom of the machine, +z its front, +y up, +x its left (the patient's too). Arms 0 and 1 are on the neck, 2 and 3 under the
 * ring; the even ones on the left.
 */
public final class UnitArms {

    private UnitArms() {}

    public static final int COUNT = 4;
    public static final int HAND = 0, SAW = 1, DRILL = 2, LASER = 3;
    private static final float L1 = 0.62f, L2 = 0.60f, TOOL = 0.34f, FLOOR = (float) TileTherapyUnit.FLOOR;
    private static final float[][] MOUNTS = { { 0.74f, 1.62f, -0.98f }, { -0.74f, 1.62f, -0.98f }, { 0.80f, 2.66f, -0.34f },
            { -0.80f, 2.66f, -0.34f } };
    private static final float[][] RESTS = { { 0.98f, 1.30f, -0.62f }, { -0.98f, 1.30f, -0.62f }, { 1.02f, 2.02f, -0.50f },
            { -1.02f, 2.02f, -0.50f } };

    /** Where the end of a tool is, where it points (a unit vector), how much it touches him (0 to 1). */
    public static final class Pose {
        public final Vector3f at = new Vector3f(), aim = new Vector3f();
        public float contact;
    }

    /** The slots on his right side: the hand and the drill are on the arms of that side. */
    public static boolean mirrored(CyborgSlot slot) {
        return slot == CyborgSlot.RIGHT_EYE || slot == CyborgSlot.RIGHT_ARM || slot == CyborgSlot.BACK;
    }

    /** The tool of an arm. */
    public static int tool(int arm, boolean mirrored) {
        return mirrored ? arm ^ 1 : arm;
    }

    static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float hash(int i) {
        double s = Math.sin(i * 12.9898 + 4.1) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    /** What an arm works on: where its tool touches him, from where it comes. */
    private static void work(int arm, CyborgSlot slot, Pose p) {
        float s = arm % 2 == 0 ? 1 : -1;
        boolean top = arm >= 2;
        switch (slot) {
            case BRAIN -> {
                if (top) {
                    set(p, s * 0.12f, 1.89f, -0.06f, -s * 0.30f, -1, 0.10f);
                } else {
                    set(p, s * 0.18f, 1.70f, -0.25f, -s * 0.50f, 0.05f, 0.85f);
                }
            }
            case RIGHT_EYE, LEFT_EYE -> {
                float x = slot == CyborgSlot.LEFT_EYE ? 0.12f : -0.12f;
                if (!top) {
                    set(p, s * 0.25f, 1.62f, -0.04f, -s, 0.05f, 0.35f);
                } else if (x * s > 0) {
                    set(p, x, 1.61f, 0.26f, -s * 0.35f, -0.45f, -0.82f);
                } else {
                    set(p, s * 0.14f, 1.88f, 0.10f, -s * 0.30f, -0.9f, -0.30f);
                }
            }
            case HEART, TORSO, SKIN -> {
                float y = slot == CyborgSlot.HEART ? 1.18f : slot == CyborgSlot.TORSO ? 1.08f : 0.98f;
                if (top) {
                    set(p, s * 0.12f, y, 0.16f, -s * 0.15f, -0.55f, -0.82f);
                } else {
                    set(p, s * 0.15f, y + 0.04f, -0.16f, -s * 0.15f, -0.05f, 1);
                }
            }
            case BACK -> {
                if (top) {
                    set(p, -0.13f + s * 0.07f, 1.38f, -0.16f, -s * 0.25f, -0.9f, 0.30f);
                } else {
                    set(p, -0.13f + s * 0.10f, 1.16f, -0.17f, -s * 0.15f, -0.1f, 1);
                }
            }
            case RIGHT_ARM, LEFT_ARM -> {
                float a = slot == CyborgSlot.LEFT_ARM ? 1 : -1;
                if (s == a) {
                    if (top) {
                        set(p, a * 0.37f, 1.16f, 0.15f, -a * 0.10f, -0.72f, -0.66f);
                    } else {
                        set(p, a * 0.50f, 1.02f, -0.05f, -a * 0.75f, -0.15f, 0.65f);
                    }
                } else if (top) {   // the arms of the other side don't cross his body
                    set(p, a * 0.14f, 1.26f, 0.16f, a * 0.45f, -0.5f, -0.75f);
                } else {
                    set(p, a * 0.12f, 1.24f, -0.16f, a * 0.45f, 0, 0.9f);
                }
            }
            case LEGS -> {
                if (top) {
                    set(p, s * 0.13f, 0.66f, 0.15f, -s * 0.08f, -0.85f, -0.50f);
                } else {
                    set(p, s * 0.24f, 0.46f, -0.08f, -s * 0.60f, -0.35f, 0.75f);
                }
            }
        }
        p.at.y += FLOOR;
    }

    private static void set(Pose p, float x, float y, float z, float ax, float ay, float az) {
        p.at.set(x, y, z);
        p.aim.set(ax, ay, az).normalize();
    }

    /** What an arm does: progress in ticks since the operation began (below 0: nothing, it rests), time in ticks. */
    public static void pose(int arm, CyborgSlot slot, boolean mirrored, float progress, float time, Pose out) {
        float[] r = RESTS[arm];
        float s = arm % 2 == 0 ? 1 : -1, k = progress < 0 ? 0 :
                smooth((progress - TileTherapyUnit.WORK + 14 - arm * 2) / 16) * (1 - smooth((progress - TileTherapyUnit.BACK + 4 - arm * 2) / 17));
        Vector3f rest = new Vector3f(r[0], r[1] + 0.015f * MathHelper.sin(time * 0.05f + arm * 1.9f), r[2]), down = new Vector3f(0, -1, 0.12f).normalize();
        out.contact = 0;
        if (k <= 0) {
            out.at.set(rest);
            out.aim.set(down);
            return;
        }
        work(arm, slot, out);
        // it touches him, draws back, goes a little further
        int tool = tool(arm, mirrored), period = tool == HAND ? 30 : 17 + arm * 2;
        float c = Math.max(0, progress - TileTherapyUnit.WORK) / period;
        int n = (int) c;
        float u = c - n, move = smooth(u / 0.25f), touch = smooth((u - 0.15f) / 0.15f) * (1 - smooth((u - 0.80f) / 0.15f));
        boolean hand = tool == HAND;
        if (hand) {   // it holds the part until it is on him: it presses it then
            touch = smooth((progress - TileTherapyUnit.SWAP + 14) / 12) * (1 - smooth((progress - TileTherapyUnit.SWAP - 4) / 8));
            n = 0;
            move = 0;
        }
        Vector3f ex = new Vector3f(out.aim).cross(0, 1, 0);
        ex = ex.lengthSquared() < 1e-4f ? ex.set(1, 0, 0) : ex.normalize();
        Vector3f ey = new Vector3f(out.aim).cross(ex);
        float reach = hand ? 0 : 0.11f;
        float a = reach * (MathHelper.lerp(move, hash(n * 5 + arm), hash(n * 5 + 5 + arm)) - 0.5f);
        float b = reach * (MathHelper.lerp(move, hash(n * 7 + arm + 40), hash(n * 7 + 47 + arm)) - 0.5f);
        float shake = touch * 0.004f;
        float away = hand ? 0.16f * (1 - touch) : tool == LASER ? 0.07f : 0.10f * (1 - touch);
        out.at.fma(a + shake * MathHelper.sin(time * 5.1f + arm), ex).fma(b + shake * MathHelper.cos(time * 4.3f), ey).fma(-away, out.aim);
        // from its rest to him: around his shoulders
        float bulge = MathHelper.sin((float) Math.PI * k);
        out.at.lerp(rest, 1 - k).add(s * 0.16f * bulge, 0.18f * bulge, 0.12f * bulge);
        out.aim.lerp(down, 1 - k).normalize();
        out.contact = k > 0.98f ? touch : 0;
    }

    /** The height of the scanner: it goes down along him and up again before the arms work, then keeps away from them. */
    public static float scanner(CyborgSlot slot, float progress, float time) {
        float rest = 1.90f + 0.02f * MathHelper.sin(time * 0.06f);
        if (progress < 0) {
            return rest;
        }
        float work = slot == CyborgSlot.LEGS ? 1.55f : 0.95f;
        float y = progress < 12 ? MathHelper.lerp(smooth(progress / 12), 1.90f, 0.68f) : progress < 24 ?
                MathHelper.lerp(smooth((progress - 12) / 12), 0.68f, work) : work;
        return MathHelper.lerp(smooth((progress - TileTherapyUnit.BACK - 4) / 14), y, rest);
    }

    private static Matrix4f frame(Vector3f x, Vector3f y, Vector3f z, Vector3f o) {
        return new Matrix4f(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, o.x, o.y, o.z, 1);
    }

    /** Along the segment from a to b, its elbow's axis n. */
    private static Matrix4f segment(Vector3f a, Vector3f b, Vector3f n) {
        Vector3f y = new Vector3f(b).sub(a).normalize(), x = new Vector3f(n).fma(-n.dot(y), y).normalize();
        return frame(x, y, new Vector3f(x).cross(y), a);
    }

    /** The matrices of the turret, the upper segment, the forearm and the tool of an arm. */
    public static Matrix4f[] solve(int arm, Vector3f target, Vector3f aim) {
        float[] m = MOUNTS[arm];
        Vector3f s = new Vector3f(m[0], m[1], m[2]), axis = new Vector3f(0, arm < 2 ? 1 : -1, 0);
        Vector3f shoulder = new Vector3f(s).fma(0.12f, axis), d = new Vector3f(target).fma(-TOOL, aim).sub(shoulder);
        float l = MathHelper.clamp(d.length(), Math.abs(L1 - L2) + 0.05f, (L1 + L2) * 0.999f);
        Vector3f u = new Vector3f(d).normalize(), h = new Vector3f(s.x, 0.8f, -0.5f);   // the elbow goes outward, and up
        h.fma(-h.dot(u), u).normalize();
        float c = MathHelper.clamp((L1 * L1 + l * l - L2 * L2) / (2 * L1 * l), -1, 1);
        Vector3f elbow = new Vector3f(shoulder).fma(L1 * c, u).fma(L1 * MathHelper.sqrt(1 - c * c), h);
        Vector3f wrist = new Vector3f(shoulder).fma(l, u), side = new Vector3f(d).fma(-d.dot(axis), axis), n = new Vector3f(u).cross(h);
        if (side.length() > 1e-4f) {
            side.normalize();
        } else {
            side.set(0, 0, 1);
        }
        Vector3f x = new Vector3f(n).fma(-n.dot(aim), aim);
        if (Math.abs(n.dot(aim)) < 0.99f) {
            x.normalize();
        } else {
            x.set(aim).cross(0, 0, 1).normalize();
        }
        return new Matrix4f[] { frame(new Vector3f(axis).cross(side), axis, side, s), segment(shoulder, elbow, n), segment(elbow, wrist, n),
                frame(x, aim, new Vector3f(x).cross(aim), wrist) };
    }

}
