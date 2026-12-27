package cn.academy.assembly.client;

import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The two arms, the hatch and the print head of the Precision Assembly Unit (client only): what they do while something is being
 * made, and the inverse kinematics that places the arms, the same as solve() in tools/assembly/assembly_unit.py. Space: blocks
 * from the middle of the bottom of the machine, +z its front, +y up, +x its left. The hatch behind opens its iris and its shelf
 * brings a component out; the arm on the +x side takes it there and lays it on what is being made (which faces the front:
 * AssemblyShape), the other one welds it.
 */
public final class AssemblyArms {

    private AssemblyArms() {}

    /** The arms: where they stand, their shoulder above it, their two segments; from the wrist to what a tool works on. */
    private static final float MOUNT_X = 1.03f, MOUNT_Y = 0.98f, MOUNT_Z = -0.30f, SHOULDER = 0.24f, L1 = 0.70f, L2 = 0.62f;
    public static final float GRIP = 0.235f, WELD = 0.265f;
    /** The top of the turntable, the height of the beam of the print head, its nozzle under it. */
    public static final float TABLE = 0.915f, BRIDGE = 2.455f, NOZZLE = 0.395f;
    /** The middle of the dome; how big an object is at most (it fits under the dome). */
    public static final float DOME = 0.905f, SIZE = 0.57f;

    /** Ticks at the beginning and at the end without anything being made: the arms come, go back. */
    public static final int START = 14, END = 14;
    private static final float CARRY = 46, SEAM = 26;

    /** The hatch: the height of its middle, where its wheel begins and how deep it is from there (z); the blades of its iris: how
     *  many, how far their axes are from its middle, how much they turn (degrees). */
    public static final float HATCH = 1.62f, FOOT = -1.265f, DEEP = -0.060f, PIVOT = 0.378f, CLOSED = 41;
    public static final int BLADES = 10;
    /** Its shelf: the height of its top, where it waits and how far it comes out (z), the length of its rods in the model. */
    public static final float SHELF = 1.487f, IN = -1.2825f, OUT = -0.985f, RAIL = 0.30f;
    /** How the arm takes a component: from above, from the front. When it has it, when it gives it (parts of CARRY). */
    private static final Vector3f PICK = new Vector3f(-0.35f, -0.80f, -0.50f).normalize();
    private static final float TAKEN = 0.31f, GIVEN = 0.76f;

    /** Where the end of a tool is, where it points (a unit vector). */
    public static final class Pose {
        public final Vector3f at = new Vector3f(), aim = new Vector3f();
        /** The welder: how much it burns (0 to 1). The gripper: how open its fingers are (blocks). */
        public float heat, open;
        /** The gripper: which component it holds (counted from the beginning), -1: none; how big it still is (0 to 1); ticks since it
         *  gave the last one (-1: not just now). */
        public int held = -1;
        public float left, given = -1;
    }

    /** What the hatch does. */
    public static final class Supply {
        /** How open its iris is, how far its shelf is out (0 to 1). */
        public float iris, out;
        /** Which component stands on it (counted from the beginning), -1: none. */
        public int shown = -1;
    }

    static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float hash(int i) {
        double s = Math.sin(i * 12.9898 + 4.1) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    /** How much of it is made, from 0 to 1. t: ticks since the beginning (negative: nothing is being made), out of duration. */
    public static float made(float t, float duration) {
        return t < 0 ? 0 : MathHelper.clamp((t - START) / Math.max(1, duration - START - END), 0, 1);
    }

    /** How much the arms are at work. */
    private static float busy(float t, float duration) {
        return t < 0 ? 0 : smooth(t / 11) * (1 - smooth((t - duration + END) / (END - 2)));
    }

    /** The height of what is made on the table, in blocks. */
    static float top(@Nullable AssemblyShape s, float made) {
        return TABLE + (s == null ? 0.5f : s.height) * SIZE * made;
    }

    /** Where it is along x at the height where it is being made: 0 its side toward the welder, 1 the other one. */
    private static float across(@Nullable AssemblyShape s, float made, float k) {
        float part = Math.max(0.01f, made - 0.02f);
        return SIZE * (s == null ? MathHelper.lerp(k, -0.2f, 0.2f) : MathHelper.lerp(k, s.edge(part, -1), s.edge(part, 1)));
    }

    /** At rest: stretched forward, low over the front corners of the shell, out of the way of the screens. */
    private static void rest(int side, float time, Pose p) {
        p.at.set(side * 1.0f, 1.06f + 0.012f * MathHelper.sin(time * 0.05f + side), 0.92f);
        p.aim.set(side * 0.10f, -1, 0.12f).normalize();
        p.heat = 0;
        p.open = 0.012f;
        p.held = -1;
        p.given = -1;
    }

    private static void mix(Pose p, float k, float x, float y, float z, float ax, float ay, float az) {
        p.at.lerp(new Vector3f(x, y, z), k);
        p.aim.lerp(new Vector3f(ax, ay, az).normalize(), k).normalize();
    }

    /** Which component is brought at a moment (counted from the beginning). */
    private static int carried(float t) {
        return (int) (Math.max(0, t - 4) / CARRY);
    }

    /** Whether there is enough time left for it. */
    private static boolean brings(int n, float duration) {
        return 4 + (n + 0.80f) * CARRY <= duration - END + 2;
    }

    /** The shape of a component (null: it has none), how big it is drawn, how high it is then. */
    @Nullable
    static AssemblyShape shape(List<ItemStack> parts, int n) {
        return parts.isEmpty() ? null : AssemblyShape.of(parts.get(n % parts.size()));
    }

    static float size(@Nullable AssemblyShape part) {
        return part == null || part.depth > 0.5f ? 0.13f : 0.19f;
    }

    private static float high(@Nullable AssemblyShape part) {
        return size(part) * (part == null ? 1 : part.height);
    }

    /** Where the claws take it. */
    private static float taken(@Nullable AssemblyShape part) {
        return SHELF + 0.006f + hang(part);
    }

    /** How far under the claws its bottom is. */
    static float hang(@Nullable AssemblyShape part) {
        return Math.max(0.03f, high(part) - 0.035f);
    }

    /** The hatch: its iris opens, its shelf comes out with a component, goes back without it. */
    public static void supply(float t, float duration, Supply s) {
        s.iris = s.out = 0;
        s.shown = -1;
        int n = carried(t);
        if (t < 4 || !brings(n, duration)) {
            return;
        }
        float u = (t - 4) / CARRY - n;
        s.iris = smooth(u / 0.11f) * (1 - smooth((u - 0.50f) / 0.13f));
        s.out = smooth((u - 0.07f) / 0.15f) * (1 - smooth((u - 0.38f) / 0.13f));
        s.shown = u <= TAKEN ? n : -1;
    }

    /** The arm that brings the components: to the shelf of the hatch, back, down on what is being made. */
    public static void gripper(float t, float duration, float time, @Nullable AssemblyShape s, List<ItemStack> parts, Pose p) {
        rest(1, time, p);
        float k = busy(t, duration);
        if (k <= 0) {
            return;
        }
        int n = carried(t);
        boolean brings = brings(n, duration);
        float u = brings ? Math.max(0, t - 4) / CARRY - n : 0, from = taken(shape(parts, n));
        // in front of the shelf, on the component, over the table, on the object
        float go = smooth(u / 0.22f), in = smooth((u - 0.20f) / 0.08f) * (1 - smooth((u - 0.33f) / 0.08f));
        float back = smooth((u - 0.38f) / 0.24f), down = smooth((u - 0.62f) / 0.08f) * (1 - smooth((u - 0.80f) / 0.10f));
        float made = made(t, duration), y = top(s, made);
        Pose a = new Pose();
        a.at.set(0.20f, y + 0.24f, 0.06f);
        a.aim.set(-0.45f, -0.85f, -0.12f).normalize();
        mix(a, go * (1 - back), 0.10f * (1 - in), from + 0.13f * (1 - in), OUT + 0.16f * (1 - in), PICK.x, PICK.y, PICK.z);
        float swing = MathHelper.sin((float) Math.PI * (back > 0 && back < 1 ? back : go < 1 ? go : 0));
        a.at.add(0.20f * swing, 0.16f * swing, 0.16f * swing);
        mix(a, down, across(s, made, 0.45f + 0.4f * hash(n)), y + 0.03f, 0, -0.45f, -0.85f, -0.12f);
        p.at.lerp(a.at, k);
        p.aim.lerp(a.aim, k).normalize();
        boolean holds = u > TAKEN && u < GIVEN;
        p.held = holds ? n : -1;
        p.left = 1 - 0.8f * smooth((u - GIVEN + 0.07f) / 0.07f);   // (it melts into the object)
        p.given = brings && k > 0.95f && u >= GIVEN && u < GIVEN + 10 / CARRY ? (u - GIVEN) * CARRY : -1;
        p.open = k * (holds ? 0.016f : 0.034f);
    }

    /** How the welder comes: from the side, from the front, from behind. */
    private static final float[][] SEAMS = { { 0.80f, -0.60f, -0.10f }, { 0.52f, -0.62f, -0.60f }, { 0.55f, -0.62f, 0.56f } };

    /** The arm that welds. */
    public static void welder(float t, float duration, float time, @Nullable AssemblyShape s, Pose p) {
        rest(-1, time, p);
        float k = busy(t, duration);
        if (k <= 0) {
            return;
        }
        float c = Math.max(0, t - 8) / SEAM;
        int n = (int) c;
        float u = c - n, touch = smooth((u - 0.16f) / 0.10f) * (1 - smooth((u - 0.80f) / 0.12f)), go = smooth(u / 0.22f);
        float made = made(t, duration);
        // where the seam begins, how far along it is (each is followed from the side toward the middle)
        float[] from = SEAMS[Math.floorMod(n - 1, 3)], to = SEAMS[n % 3];
        float k0 = seam(n - 1, 1), k1 = seam(n, MathHelper.clamp((u - 0.22f) / 0.60f, 0, 1));
        Vector3f aim = new Vector3f(from[0], from[1], from[2]).lerp(new Vector3f(to[0], to[1], to[2]), go).normalize();
        float away = 0.004f + 0.13f * (1 - touch), z = -0.02f * MathHelper.lerp(go, side(n - 1), side(n));
        Vector3f at = new Vector3f(across(s, made, MathHelper.lerp(go, k0, k1)), Math.max(TABLE + 0.012f, top(s, made) - 0.012f), z).fma(-away, aim);
        p.at.lerp(at, k);
        p.aim.lerp(aim, k).normalize();
        p.heat = k > 0.95f && made > 0.03f && made < 1 ? touch : 0;
    }

    private static float seam(int n, float along) {
        return Math.floorMod(n, 3) == 0 ? 0 : 0.02f + 0.10f * hash(n * 3 + 1) + 0.06f * along;   // (near its edge: always on it)
    }

    /** On which of its faces the seam is. */
    private static float side(int n) {
        return Math.signum(Math.round(SEAMS[Math.floorMod(n, 3)][2] * 2));
    }

    /** Where the print head is (x, z), and how much it prints (the third number). */
    public static Vector3f head(float t, float duration, @Nullable AssemblyShape s) {
        float k = busy(t, duration), made = made(t, duration);
        if (k <= 0) {
            return new Vector3f(0, -0.05f, 0);
        }
        float x = across(s, made, 0.5f + 0.46f * MathHelper.sin(t * 0.21f)), z = 0.012f * MathHelper.sin(t * 0.117f + 1);
        return new Vector3f(x * k, MathHelper.lerp(k, -0.05f, z), made > 0 && made < 1 ? k : 0);
    }

    private static Matrix4f frame(Vector3f x, Vector3f y, Vector3f z, Vector3f o) {
        return new Matrix4f(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, o.x, o.y, o.z, 1);
    }

    /** Along the segment from a to b, its elbow's axis n. */
    private static Matrix4f segment(Vector3f a, Vector3f b, Vector3f n) {
        Vector3f y = new Vector3f(b).sub(a).normalize(), x = new Vector3f(n).fma(-n.dot(y), y).normalize();
        return frame(x, y, new Vector3f(x).cross(y), a);
    }

    /** The matrices of the turret, the upper segment, the forearm and the tool of an arm (side: 1 on the +x side, or -1). */
    public static Matrix4f[] solve(int side, Vector3f target, Vector3f aim, float tool) {
        Vector3f s = new Vector3f(side * MOUNT_X, MOUNT_Y, MOUNT_Z), up = new Vector3f(0, 1, 0);
        Vector3f shoulder = new Vector3f(s).fma(SHOULDER, up), d = new Vector3f(target).fma(-tool, aim).sub(shoulder);
        float l = MathHelper.clamp(d.length(), Math.abs(L1 - L2) + 0.05f, (L1 + L2) * 0.999f);
        Vector3f u = new Vector3f(d).normalize(), h = new Vector3f(side * 0.35f, 1, -0.45f);   // the elbow goes up, outward, back
        h.fma(-h.dot(u), u).normalize();
        float c = MathHelper.clamp((L1 * L1 + l * l - L2 * L2) / (2 * L1 * l), -1, 1);
        Vector3f elbow = new Vector3f(shoulder).fma(L1 * c, u).fma(L1 * MathHelper.sqrt(1 - c * c), h);
        Vector3f wrist = new Vector3f(shoulder).fma(l, u), n = new Vector3f(u).cross(h).normalize();
        Vector3f flat = new Vector3f(up).cross(n);   // the turret's front: across the axis of the elbow
        if (flat.lengthSquared() < 1e-4f) {
            flat.set(0, 0, 1);
        } else {
            flat.normalize();
        }
        Vector3f x = new Vector3f(n).fma(-n.dot(aim), aim);
        if (x.lengthSquared() > 0.01f) {
            x.normalize();
        } else {
            x.set(aim).cross(0, 0, 1).normalize();
        }
        return new Matrix4f[] { frame(new Vector3f(up).cross(flat), up, flat, s), segment(shoulder, elbow, n), segment(elbow, wrist, n),
                frame(x, aim, new Vector3f(x).cross(aim), wrist) };
    }

}
