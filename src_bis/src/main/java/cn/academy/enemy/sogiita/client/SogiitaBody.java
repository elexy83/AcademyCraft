package cn.academy.enemy.sogiita.client;

import cn.academy.enemy.client.PlayerAnimations;
import cn.academy.enemy.sogiita.EntitySogiita;
import cn.academy.enemy.sogiita.client.SogiitaCloth.Part;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.DoubleSupplier;

/**
 * What Sogiita Gunha keeps from one image to the next (client only): the pose he was in, from which his next action leaves; his
 * cloth (SogiitaCloth) and his hair, that his moves, the wind and his power push. As the class Him of the approved clips
 * (tools/sogiita/animatic.py).
 */
final class SogiitaBody {

    /** Seconds; it stops while the game is paused. */
    static DoubleSupplier clock = GameTimer::getTime;

    private static final Map<EntitySogiita, SogiitaBody> ALL = new WeakHashMap<>();
    /** Back to his base pose when an action is cut short. */
    private static final PlayerAnimations.Anim BACK = PlayerAnimations.back(5);
    /** Not seen for this long (seconds): his cloth hangs still again. */
    private static final double LOST = .4;
    private static final int MOST_STEPS = 12;

    static SogiitaBody of(EntitySogiita e) {
        return ALL.computeIfAbsent(e, k -> new SogiitaBody());
    }

    // ---------------------------------------------------------------- his poses

    private static final int N = PlayerAnimations.N;
    private final float[] shown = new float[N], start = new float[N];
    private boolean started;
    private int action = -1;
    private float[] kind;
    private float since, seen = Float.NaN;

    /**
     * His pose: the action anim, t ticks in, or his base pose (null). A new action (id), another base pose (kind) leave from the
     * pose he was in.
     */
    void pose(int id, PlayerAnimations.Anim anim, float t, float[] kind, float[] base, float age, float[] out) {
        if (id != action || anim == null && kind != this.kind) {
            started = age >= seen && age - seen < 5;
            System.arraycopy(shown, 0, start, 0, N);
            since = age;
            action = id;
        }
        this.kind = kind;
        seen = age;
        PlayerAnimations.eval(anim == null ? BACK : anim, anim == null ? age - since : t, base, started ? start : base, out);
        System.arraycopy(out, 0, shown, 0, N);
    }

    // ---------------------------------------------------------------- what hangs from him

    final SogiitaCloth cloth = new SogiitaCloth();
    /** What pushes his hair, as a spring gives it (SogiitaHair). */
    final double[] hair = new double[3];
    /** The parts of his body in this image (SogiitaCloth.read). */
    final float[] parts = new float[SogiitaCloth.POSE];
    private final float[] from = new float[SogiitaCloth.POSE], step = new float[SogiitaCloth.POSE];
    private final double[] hairSpeed = new double[3], v = new double[3];
    private double time = Double.NaN;
    /** Where he stands in this image, his body's yaw (degrees). */
    double x, y, z;
    float yaw;

    /** The image to come: the model in its pose, where he is. act: his action, t: seconds into it, as the clips count them. */
    void follow(PlayerEntityModel<?> m, double x, double y, double z, float yaw, byte act, double t) {
        double now = clock.getAsDouble(), gone = now - time;
        boolean lost = !(gone >= 0 && gone < LOST);
        if (gone == 0) {
            return;   // drawn twice in the same image
        }
        System.arraycopy(parts, 0, from, 0, parts.length);
        ModelPart[] p = { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg };
        for (int i = 0; i < p.length; ++i) {
            SogiitaCloth.read(p[i], parts, i);
        }
        if (lost) {
            cloth.lay(parts);
            java.util.Arrays.fill(v, 0);
            java.util.Arrays.fill(hair, 0);
            java.util.Arrays.fill(hairSpeed, 0);
            for (int i = 70; i > 0; --i) {
                step(parts, now - i / SogiitaCloth.RATE, 1 / SogiitaCloth.RATE, 0, 0, 0, 0, yaw, act, t);
            }
        } else {
            int n = MathHelper.clamp((int) Math.ceil(gone * SogiitaCloth.RATE - 1e-6), 1, MOST_STEPS);
            double dt = gone / n, dx = (x - this.x) / n, dy = (y - this.y) / n, dz = (z - this.z) / n;
            float turn = MathHelper.wrapDegrees(yaw - this.yaw);
            double fast = Math.sqrt(dx * dx + dy * dy + dz * dz) / dt;
            boolean elsewhere = fast > 54 || Math.abs(turn) / n / dt > 3600;   // suddenly elsewhere: nothing is dragged along
            if (elsewhere) {
                java.util.Arrays.fill(v, 0);
                dx = dy = dz = turn = 0;
            }
            for (int i = 1; i <= n; ++i) {
                float f = i / (float) n;
                for (int k = 0; k < parts.length; ++k) {
                    step[k] = from[k] + (parts[k] - from[k]) * f;
                }
                step(step, now - (n - i) * dt, dt, dx / dt, dy / dt, dz / dt, -Math.toRadians(turn / n) / dt, yaw - turn * (1 - f), act, t - (n - i) * dt);
            }
        }
        time = now;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
    }

    /** (sx, sy, sz): his speed in the world (blocks a second), spin: his turning (radians a second, to his left). */
    private void step(float[] pose, double at, double dt, double sx, double sy, double sz, double spin, float yaw, byte act, double t) {
        double soft = 1 - Math.pow(.5, dt * SogiitaCloth.RATE), k = 16 * .35 / dt;
        double ax = (sx - v[0]) * soft, ay = (sy - v[1]) * soft, az = (sz - v[2]) * soft;
        v[0] += ax;
        v[1] += ay;
        v[2] += az;
        double c = Math.cos(Math.toRadians(yaw)), s = Math.sin(Math.toRadians(yaw)), blow = blow(act, t), up = lift(act, t);
        // the wind of the place comes from in front of him; his own speed
        double fx = 3 - (v[0] * c + v[2] * s) * 16 * .65, fy = 14 * blow - v[1] * 16 * .65, fz = -7 - 75 * blow - (v[2] * c - v[0] * s) * 16 * .65;
        double l = Math.min(1, 125 / (Math.sqrt(fx * fx + fy * fy + fz * fz) + 1e-6));
        fx *= l;
        fy *= l;
        fz *= l;
        double px = -(ax * c + az * s) * k, py = -ay * k, pz = -(az * c - ax * s) * k;
        l = Math.min(1, 420 / (Math.sqrt(px * px + py * py + pz * pz) + 1e-6));
        cloth.windX = fx;
        cloth.windY = fy;
        cloth.windZ = fz;
        cloth.lift = up;
        cloth.gust = gust(act);
        cloth.spin = MathHelper.clamp(spin, -14, 14) * .8;
        cloth.pose(pose);
        cloth.step(at, dt, px * l, py * l, pz * l);
        spring(0, fx / 150, dt);
        spring(1, fy / 150 + up / 86 * .62, dt);
        spring(2, fz / 150 - up / 86 * .06, dt);
    }

    private void spring(int i, double want, double dt) {
        hairSpeed[i] += (130 * (want - hair[i]) - 13 * hairSpeed[i]) * dt;
        hair[i] += hairSpeed[i] * dt;
    }

    static double smooth(double x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** What his power lifts (pixels a second): when he charges, before he strikes the ground, before he leaves, all along his second breath. */
    static double lift(byte act, double t) {
        return switch (act) {
            case EntitySogiita.ACT_CHARGE -> 86 * smooth((t - .25) / .30);
            case EntitySogiita.ACT_SUPER -> 86 * (1 - smooth(t / .08));
            case EntitySogiita.ACT_PHASE -> 86 * smooth((t - .525) / .25) * (1 - smooth((t - 3) / .5));
            case EntitySogiita.ACT_RING -> 78 * smooth((t - .04) / .22) * (1 - smooth((t - .34) / .10));
            case EntitySogiita.ACT_DIVE -> 80 * smooth((t - .34) / .16) * (1 - smooth((t - .70) / .06));
            case EntitySogiita.ACT_LEAVE -> 70 * smooth((t - 1.10) / .16) * (1 - smooth((t - 1.30) / .05));
            default -> 0;
        };
    }

    /** What his Super Sugoi Punch blows towards his back (0 to 1). */
    private static double blow(byte act, double t) {
        return act == EntitySogiita.ACT_SUPER ? smooth(t / .08) * (1 - smooth((t - .75) / .5)) : 0;
    }

    private static double gust(byte act) {
        return switch (act) {
            case EntitySogiita.ACT_CHARGE, EntitySogiita.ACT_SUPER, EntitySogiita.ACT_UPPERCUT, EntitySogiita.ACT_AIR_COMBO, EntitySogiita.ACT_SLAM -> 9;
            case EntitySogiita.ACT_PHASE -> 10;
            default -> 7;
        };
    }

    // ---------------------------------------------------------------- where his parts are

    private final Part hand = new Part();

    /** A point of his space (pixels) in the world, in this image. */
    Vec3d world(double px, double py, double pz) {
        double c = Math.cos(Math.toRadians(yaw)), s = Math.sin(Math.toRadians(yaw));
        return new Vec3d(x + (px * c - pz * s) / 16, y + py / 16, z + (px * s + pz * c) / 16);
    }

    /** His fist (side: -1 the right one, 1 the left one) in the world, in this image. */
    Vec3d fist(int side) {
        hand.set(parts, side < 0 ? SogiitaCloth.RARM : SogiitaCloth.LARM);
        return world(hand.x(side, -10.5, 0), hand.y(side, -10.5, 0), hand.z(side, -10.5, 0));
    }

}
