package cn.academy.enemy.kuroyoru;

import net.minecraft.util.math.Vec3d;

/**
 * Where the sixteen arms of Kuroyoru Umidori are: the server fires her lances from their palms, the clients draw them there
 * (ArmState, KuroyoruRender). In her space: blocks from her feet, turned with her body (+x her left, +y up, +z in front of
 * her). The same as root, arm_pose and shell_height in tools/kuroyoru/kuroyoru_look.py, which previews them: change both.
 */
public final class ArmPoses {

    private ArmPoses() {}

    /** How many arms come out of each flank, in all. The arms 0 to 7 are on her right, 8 to 15 on her left, from the top. */
    public static final int SIDE = 8, COUNT = 16;

    /** Where the middle of her great lance is while her arms gather it. */
    public static final Vec3d GREAT = new Vec3d(0, 2.35, 0.1);

    public enum Kind {
        /** Raised around her like cobras, every palm on her target; the lowest two lean on the ground. */
        FAN,
        /** A crown of palms turned to the sky. */
        SKY,
        /** Above her, two rings of palms around the great lance in the making. */
        GATHER,
        /** Drawn back over her shoulders, ready to strike. */
        BACK,
        /** Stretched all around her: she spins. */
        SPREAD,
        /** Behind her, their palms pushing her through the air. */
        JET,
        /** Short-circuited, or worn out: fallen around her. */
        LIMP
    }

    /** Where the wrist of an arm is, where its palm faces, where its fingers point (unit vectors). */
    public record Pose(Vec3d wrist, Vec3d palm, Vec3d fingers) {}

    /** The side of an arm: -1 on her right, 1 on her left. */
    public static int side(int arm) {
        return arm < SIDE ? -1 : 1;
    }

    /** Where it is rooted in her flank. */
    public static Vec3d root(int arm) {
        int k = arm % SIDE;
        return new Vec3d(side(arm) * 0.212, 1.035 - 0.048 * k, -0.020 - 0.055 * (k % 2));
    }

    /** Where it leaves toward. */
    public static Vec3d rootDirection(int arm) {
        int k = arm % SIDE;
        return new Vec3d(side(arm), 0.10 - 0.07 * k, -0.35 - 0.45 * (k % 2)).normalize();
    }

    /** At which height it winds around her (her shell). */
    public static double shellHeight(int arm) {
        return 0.10 + 0.20 * (arm % SIDE) + (arm < SIDE ? 0 : 0.10);
    }

    /** The n-th arm to fire in a barrage: one on her right, one on her left, the twelve raised ones in turn. */
    public static int firing(int n) {
        return (n % 2) * SIDE + (n / 2 * 5 + 2) % 6;
    }

    /** In a leap half of her arms push her (the others aim at her target). */
    public static boolean pushes(int arm) {
        int k = arm % SIDE;
        return k % 2 == 1 || k >= 6;
    }

    /** The n-th arm to fire in a leap: one that doesn't push her. */
    public static int firingInLeap(int n) {
        return (n % 2) * SIDE + 2 * (n % 3);
    }

    /**
     * An arm in a pose at a time (ticks), her palms turned to aim (a unit vector of her space). run, phase: how much she
     * walks (0 to 1), where in her steps.
     */
    public static Pose pose(Kind kind, int arm, float t, Vec3d aim, float run, float phase) {
        int side = side(arm), k = arm % SIDE;
        Vec3d sway = new Vec3d(0.07 * Math.sin(t * 0.07 + k * 1.3 + side), 0.08 * Math.sin(t * 0.09 + k * 0.9 + 2 * side),
                0.07 * Math.cos(t * 0.06 + k * 1.7));
        switch (kind) {
            case SKY -> {
                double a = Math.toRadians(16 + 21 * k), r = k % 2 == 1 ? 1.00 : 0.66;
                Vec3d w = new Vec3d(side * r * 1.15 * Math.sin(a), 2.28 - 0.075 * k, r * Math.cos(a)).add(sway);
                return new Pose(w, new Vec3d(0, 1, 0), new Vec3d(w.x, 0, w.z + 0.05).normalize());
            }
            case GATHER -> {
                Vec3d u = (Math.abs(aim.y) < 0.98 ? new Vec3d(0, 1, 0).crossProduct(aim) : new Vec3d(1, 0, 0)).normalize();
                Vec3d v = aim.crossProduct(u);
                double a = Math.toRadians(24 + 44 * (k / 2) + (k % 2 == 1 ? 0 : 11));
                Vec3d rad = u.multiply(side * Math.sin(a)).add(v.multiply(Math.cos(a)));
                Vec3d w = GREAT.add(aim.multiply(k % 2 == 1 ? 0.62 : -0.42)).add(rad.multiply(0.56)).add(sway.multiply(0.15));
                return new Pose(w, aim.multiply(0.12).subtract(rad).normalize(), aim.add(rad.multiply(0.15)).normalize());
            }
            case BACK -> {
                Vec3d w = new Vec3d(side * (0.40 + 0.17 * k), 1.95 - 0.15 * k, -0.85 - 0.10 * (k % 3)).add(sway);
                return new Pose(w, aim, new Vec3d(side * 0.35, 1, -0.2).normalize());
            }
            case SPREAD -> {
                double a = Math.toRadians(-64 + 128 * k / 7.0);
                Vec3d rad = new Vec3d(side * Math.cos(a), 0, Math.sin(a));
                return new Pose(rad.multiply(2.9).add(0, 0.42 + 0.15 * k, 0).add(sway.multiply(0.4)),
                        new Vec3d(-rad.z, 0, rad.x), rad);
            }
            case JET -> {
                double a = Math.toRadians(14 + 22 * k);
                Vec3d rad = new Vec3d(side * Math.sin(a), Math.cos(a) * 0.75, 0);
                return new Pose(new Vec3d(0, 0.95, -1.05 - 0.12 * (k % 3)).add(rad.multiply(0.85)).add(sway),
                        new Vec3d(0, -0.65, -1).normalize(), rad.add(0, 0, -0.25).normalize());
            }
            case LIMP -> {
                double a = Math.toRadians(30 + 19 * k), r = 1.05 + 0.5 * ((k * 3) % 4) / 3;
                Vec3d rad = new Vec3d(side * Math.sin(a), 0, Math.cos(a));
                return new Pose(rad.multiply(r).add(0, 0.03, 0), new Vec3d(0, k % 3 == 0 ? -1 : 1, 0.1).normalize(),
                        rad.add(0.3 * side * (k % 2), 0, 0).normalize());
            }
            default -> {
                if (k >= 6) {   // on the ground: they walk with her
                    double step = phase + Math.PI * ((k + (side > 0 ? 1 : 0)) % 2);
                    return new Pose(new Vec3d(side * (0.95 + 0.42 * (k - 6)), 0.03 + 0.26 * run * Math.max(0, Math.cos(step)),
                            0.42 - 0.95 * (k - 6) + 0.40 * run * Math.sin(step)), new Vec3d(0, -1, 0),
                            new Vec3d(side * 0.75, 0, 0.6 - 1.1 * (k - 6)).normalize());
                }
                double a = Math.toRadians(9 + 18.5 * k), far = k % 2 == 1 ? 1.75 : 1.30;
                Vec3d rad = new Vec3d(side * Math.sin(a), Math.cos(a), 0);
                return new Pose(new Vec3d(0, 1.0, k % 2 == 1 ? 0.12 : 0.42).add(rad.multiply(far)).add(sway), aim,
                        rad.add(0, 0.55, 0).add(aim.multiply(0.15)).normalize());
            }
        }
    }

    // ---- Her space and the world

    /** A vector of her space in the world, her body turned by a yaw (degrees). */
    public static Vec3d toWorld(Vec3d p, float bodyYaw) {
        double a = Math.toRadians(bodyYaw), c = Math.cos(a), s = Math.sin(a);
        return new Vec3d(p.x * c - p.z * s, p.y, p.x * s + p.z * c);
    }

    /** A vector of the world in her space. */
    public static Vec3d toHer(Vec3d p, float bodyYaw) {
        double a = Math.toRadians(bodyYaw), c = Math.cos(a), s = Math.sin(a);
        return new Vec3d(p.x * c + p.z * s, p.y, p.z * c - p.x * s);
    }

}
