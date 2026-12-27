package cn.academy.cyborg;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * The cut of the Nitrogen Cutter (not part of the original mod, see CYBORG.md): a blade of nitrogen turns in front of him, from his left
 * to his right. Its plane starts from his left shoulder and meets the middle of his screen at the end of the blade. The same for
 * the server, which finds who is cut, and for the clients, which draw it.
 *
 * @param from  where the blade turns around: his left shoulder
 * @param ahead the middle of the cut; with left and up (the normal of its plane), unit vectors
 */
public record WaterSlash(Vec3d from, Vec3d ahead, Vec3d left, Vec3d up) {

    /** How far it cuts (blocks), half of the angle it turns. */
    public static final double RANGE = 7, HALF = Math.toRadians(55);
    /** Where his shoulder is, under his eyes and on his left; how much its left side is raised; how far above and under its plane it cuts. */
    private static final double LOW = 0.29, SIDE = 0.26, LEAN = Math.toRadians(5), THICK = 0.45;

    public static WaterSlash of(Vec3d eye, float yaw, float pitch, double scale) {
        double a = Math.toRadians(yaw);
        Vec3d look = Vec3d.fromPolar(pitch, yaw), left = new Vec3d(Math.cos(a), 0, Math.sin(a)), up = look.crossProduct(left);
        Vec3d shoulder = left.multiply(SIDE * scale).subtract(up.multiply(LOW * scale)), ahead = look.multiply(RANGE).subtract(shoulder).normalize();
        left = left.subtract(ahead.multiply(left.dotProduct(ahead))).normalize();
        up = ahead.crossProduct(left);
        double c = Math.cos(LEAN), s = Math.sin(LEAN);
        return new WaterSlash(eye.add(shoulder), ahead, left.multiply(c).add(up.multiply(s)), up.multiply(c).subtract(left.multiply(s)));
    }

    // ---- Its turn. A part of the cut: 0 is its start (on his left), 1 its end (on his right)

    /** Where the blade is when a part of the time is over. */
    public static float ease(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** The contrary: when it is there. */
    public static float when(float part) {
        return (float) (0.5 - Math.sin(Math.asin(1 - 2 * MathHelper.clamp(part, 0f, 1f)) / 3));
    }

    /** The angle of a part of the cut (positive: on his left). */
    public static double angle(double part) {
        return HALF * (1 - 2 * part);
    }

    /** Toward an angle, along the plane (a unit vector). */
    public Vec3d toward(double angle) {
        return ahead.multiply(Math.cos(angle)).add(left.multiply(Math.sin(angle)));
    }

    // ---- What it cuts

    public double angleOf(Vec3d p) {
        Vec3d v = p.subtract(from);
        return Math.atan2(v.dotProduct(left), v.dotProduct(ahead));
    }

    /** How far above its plane. */
    public double above(Vec3d p) {
        return p.subtract(from).dotProduct(up);
    }

    /** Whether the blade goes through a box while it turns from an angle to a lower one. */
    public boolean cuts(Box b, double first, double last) {
        Vec3d c = b.getCenter(), v = c.subtract(from);
        double half = Math.abs(up.x) * b.getLengthX() / 2 + Math.abs(up.y) * b.getLengthY() / 2 + Math.abs(up.z) * b.getLengthZ() / 2;
        double wide = Math.max(b.getLengthX(), b.getLengthZ()) / 2, x = v.dotProduct(ahead), y = v.dotProduct(left), far = Math.hypot(x, y);
        if (Math.abs(v.dotProduct(up)) > half + THICK || far - wide > RANGE) {
            return false;
        }
        if (far < wide + 0.4) {   // against him
            return x > -0.2 && first > 0 && last <= 0;
        }
        double a = Math.atan2(y, x), w = Math.asin(Math.min(1, wide / far));
        return a + w >= last && a - w < first;
    }

    /** The angle where the blade first touches a box (it comes from his left). */
    public double edgeOf(Box b) {
        Vec3d v = b.getCenter().subtract(from);
        double wide = Math.max(b.getLengthX(), b.getLengthZ()) / 2, x = v.dotProduct(ahead), y = v.dotProduct(left), far = Math.hypot(x, y);
        return Math.atan2(y, x) + (far <= wide ? Math.PI / 2 : Math.asin(wide / far));
    }

    // ---- For the clients: how he looked, and where the blade stopped (a part of the cut), in an int

    public static int pack(float yaw, float pitch, float end) {
        return MathHelper.floor(yaw * 4096 / 360) & 4095 | (Math.round((pitch + 90) * 4095 / 180) & 4095) << 12 | Math.round(end * 255) << 24;
    }

    public static WaterSlash unpack(int bits, Vec3d eye, double scale) {
        return of(eye, (bits & 4095) * 360f / 4096, (bits >> 12 & 4095) * 180f / 4095 - 90, scale);
    }

    public static float end(int bits) {
        return (bits >>> 24) / 255f;
    }

}
