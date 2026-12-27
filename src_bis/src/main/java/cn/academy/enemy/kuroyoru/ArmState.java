package cn.academy.enemy.kuroyoru;

import cn.academy.enemy.kuroyoru.ArmPoses.Kind;
import cn.academy.enemy.kuroyoru.ArmPoses.Pose;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Her sixteen arms as the clients see them: each one goes smoothly from a pose to the next (ArmPoses), kicks back when its
 * palm fires, strikes, and drags a little behind her body. Drawn by KuroyoruRender. Its space: hers (blocks from her feet,
 * +x her left, +z in front of her).
 */
public final class ArmState {

    private static final int N = ArmPoses.COUNT;
    /** What is kept for each arm: its wrist, where its palm faces, where its fingers point, where the arm arrives from. */
    public static final int WRIST = 0, PALM = 3, FINGERS = 6, ARRIVAL = 9, SIZE = 12;

    private final float[][] cur = new float[N][SIZE], prev = new float[N][SIZE];
    /** How much of each arm is out of her flank (0: hidden; a little over 1 when it springs out). */
    private final float[] grow = new float[N], prevGrow = new float[N];
    /** How much they are wound around her. */
    private float shell, prevShell;
    private boolean started;
    private float lastYaw;

    /** Any of them is out. */
    public boolean visible() {
        for (int i = 0; i < N; ++i) {
            if (grow[i] > 0.01f || prevGrow[i] > 0.01f) {
                return true;
            }
        }
        return false;
    }

    public float grow(int arm, float delta) {
        return MathHelper.lerp(delta, prevGrow[arm], grow[arm]);
    }

    public float shell(float delta) {
        return MathHelper.lerp(delta, prevShell, shell);
    }

    /** The values of an arm between two ticks (its directions aren't unit vectors). */
    public void get(int arm, float delta, float[] out) {
        for (int i = 0; i < SIZE; ++i) {
            out[i] = MathHelper.lerp(delta, prev[arm][i], cur[arm][i]);
        }
    }

    public Vec3d wrist(int arm) {
        return new Vec3d(cur[arm][0], cur[arm][1], cur[arm][2]);
    }

    /** A tick of them (client). */
    public void tick(EntityKuroyoru e) {
        byte a = e.clientAction;
        int t = e.clientActionTicks;
        boolean out = e.isPhase2(), opening = a == EntityKuroyoru.ACT_PHASE;
        prevShell = shell;
        shell += ((a == EntityKuroyoru.ACT_SHELL && t < EntityKuroyoru.SHELL_OPEN ? 1 : 0) - shell) * (t < 12 ? 0.22f : 0.45f);
        if (shell < 0.004f) {
            shell = 0;
        }
        for (int i = 0; i < N; ++i) {
            prevGrow[i] = grow[i];
            if (!out) {
                grow[i] = Math.max(0, grow[i] - 0.2f);
            } else if (opening) {   // they spring out one after the other
                float u = (t - EntityKuroyoru.PHASE_OPEN - 2 - (i % 2) * 14 - (i / 2) * 1.7f) / 7f;
                grow[i] = u <= 0 ? 0 : u >= 1 ? 1 : (float) (1 - Math.pow(1 - u, 3) * Math.cos(u * 5));
            } else {
                grow[i] = started ? Math.min(1, grow[i] + 0.15f) : 1;
            }
        }
        float yaw = e.getBodyYaw(), turned = started ? MathHelper.wrapDegrees(yaw - lastYaw) : 0;
        lastYaw = yaw;
        // when she turns, when she moves, they follow with a delay
        double back = Math.toRadians(MathHelper.clamp(turned, -40, 40) * 0.6);
        float cb = (float) Math.cos(back), sb = (float) Math.sin(back);
        Vec3d drift = ArmPoses.toHer(new Vec3d(e.getX() - e.prevX, e.getY() - e.prevY, e.getZ() - e.prevZ), yaw).multiply(-0.55);
        if (drift.lengthSquared() > 0.6 * 0.6) {
            drift = drift.normalize().multiply(0.6);
        }
        Vec3d aimed = ArmPoses.toHer(e.getAim(), yaw);
        Vec3d over = aimed.subtract(0, 1.1, 0), aim = over.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 1) : over.normalize();
        float run = Math.min(1, e.limbAnimator.getSpeed() * 1.4f), phase = e.limbAnimator.getPos() * 0.6662f;
        float rate = switch (a) {
            case EntityKuroyoru.ACT_STUN, EntityKuroyoru.ACT_BEATEN -> 0.30f;
            case EntityKuroyoru.ACT_PHASE -> 0.35f;
            case EntityKuroyoru.ACT_GREAT, EntityKuroyoru.ACT_RAIN -> 0.20f;
            default -> 0.24f;
        };
        for (int i = 0; i < N; ++i) {
            float[] c = cur[i];
            System.arraycopy(c, 0, prev[i], 0, SIZE);
            Kind kind = kind(e, a, t, i);
            Vec3d aims = kind == Kind.GATHER ? aimed.subtract(ArmPoses.GREAT).normalize() : aim;
            Pose p = ArmPoses.pose(kind, i, e.age, aims, run, phase);
            Vec3d w = p.wrist(), palm = p.palm(), fingers = p.fingers(), arrival = p.fingers();
            float r = rate;
            boolean planted = kind == Kind.FAN && i % ArmPoses.SIDE >= 6 || kind == Kind.LIMP;
            if (strikes(a, t, i)) {   // a whip
                Vec3d from = new Vec3d(0, 0.9, 0), to = aimed.subtract(from);
                Vec3d dir = to.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 1) : to.normalize();
                Vec3d side = new Vec3d(dir.z, 0, -dir.x);
                int k = i % ArmPoses.SIDE;
                w = aimed.add(side.multiply(((k * 3) % 8 - 3.5) * 0.11 * (t > 20 ? 1.6 : 1))).add(0, (k - 3.5) * (t > 20 ? 0.02 : 0.10), 0);
                w = new Vec3d(w.x, Math.max(w.y, 0.06), w.z);
                palm = dir;
                fingers = new Vec3d(0, 1, 0);
                arrival = dir;
                r = 0.62f;
            } else if (!planted && kind != Kind.GATHER) {
                w = w.add(drift);
            }
            if (!started) {
                r = 1;
            } else if (turned != 0) {
                for (int j = 0; j < SIZE; j += 3) {
                    float x = c[j], z = c[j + 2];
                    c[j] = x * cb + z * sb;   // the world's direction, partly
                    c[j + 2] = z * cb - x * sb;
                }
            }
            toward(c, WRIST, w, r);
            toward(c, PALM, palm, Math.min(1, r * 1.5f));
            toward(c, FINGERS, fingers, Math.min(1, r * 1.5f));
            toward(c, ARRIVAL, arrival, Math.min(1, r * 1.5f));
            if (fires(e, a, t, i)) {   // it kicks back
                c[WRIST] -= (float) palm.x * 0.28f;
                c[WRIST + 1] -= (float) palm.y * 0.28f;
                c[WRIST + 2] -= (float) palm.z * 0.28f;
            }
        }
        started = true;
    }

    private static void toward(float[] c, int at, Vec3d v, float rate) {
        c[at] += ((float) v.x - c[at]) * rate;
        c[at + 1] += ((float) v.y - c[at + 1]) * rate;
        c[at + 2] += ((float) v.z - c[at + 2]) * rate;
    }

    /** The pose of an arm for what she does. */
    private static Kind kind(EntityKuroyoru e, byte a, int t, int arm) {
        return switch (a) {
            case EntityKuroyoru.ACT_RAIN -> arm % ArmPoses.SIDE < 6 && t < 30 ? Kind.SKY : Kind.FAN;
            case EntityKuroyoru.ACT_WHIP -> Kind.BACK;
            case EntityKuroyoru.ACT_SPIN -> t < EntityKuroyoru.SPIN_END + 4 ? Kind.SPREAD : Kind.FAN;
            case EntityKuroyoru.ACT_GREAT -> t < EntityKuroyoru.GREAT_GO + 4 ? Kind.GATHER
                    : t > EntityKuroyoru.GREAT_GO + 10 && t < 92 ? Kind.LIMP : Kind.FAN;
            case EntityKuroyoru.ACT_STUN -> t < e.getArg() - 8 ? Kind.LIMP : Kind.FAN;
            case EntityKuroyoru.ACT_BEATEN -> Kind.LIMP;
            case EntityKuroyoru.ACT_LEAP -> ArmPoses.pushes(arm) || !e.isLeapFiring() ? Kind.JET : Kind.FAN;
            default -> Kind.FAN;
        };
    }

    /** The arm strikes now: the right ones, the left ones, then all of them. */
    private static boolean strikes(byte a, int t, int arm) {
        if (a != EntityKuroyoru.ACT_WHIP) {
            return false;
        }
        int[] h = EntityKuroyoru.WHIP_HITS;
        for (int i = 0; i < h.length; ++i) {
            if (t >= h[i] - 2 && t <= h[i] + 2 && (i == 2 || i == 0 == ArmPoses.side(arm) < 0)) {
                return true;
            }
        }
        return false;
    }

    /** Its palm fires at this tick. */
    private static boolean fires(EntityKuroyoru e, byte a, int t, int arm) {
        return switch (a) {
            case EntityKuroyoru.ACT_SHOT -> {
                int i = t - EntityKuroyoru.SHOT_FIRST;
                yield i >= 0 && i % EntityKuroyoru.SHOT_EVERY == 0 && i / EntityKuroyoru.SHOT_EVERY < e.getArg() &&
                        arm == ArmPoses.firing(i / EntityKuroyoru.SHOT_EVERY);
            }
            case EntityKuroyoru.ACT_BARRAGE -> {
                int i = t - EntityKuroyoru.BARRAGE_FIRST;
                yield i >= 0 && i % EntityKuroyoru.BARRAGE_EVERY == 0 && i / EntityKuroyoru.BARRAGE_EVERY < e.getArg() &&
                        arm == ArmPoses.firing(i / EntityKuroyoru.BARRAGE_EVERY);
            }
            case EntityKuroyoru.ACT_RAIN -> t >= EntityKuroyoru.RAIN_FIRST && t <= EntityKuroyoru.RAIN_LAST && t % 2 == 0 &&
                    arm == ArmPoses.firing(t / 2);
            case EntityKuroyoru.ACT_GREAT -> t == EntityKuroyoru.GREAT_GO;
            default -> false;
        };
    }

}
