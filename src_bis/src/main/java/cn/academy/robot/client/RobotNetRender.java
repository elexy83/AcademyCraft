package cn.academy.robot.client;

import cn.academy.ability.vanilla.darkmatter.client.MatterDraw;
import cn.academy.robot.EntityRobotNet;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Draws the net fired by a security robot (client only): a square of ropes opening in flight, billowing behind,
 * turning, with weights at its corners.
 */
public class RobotNetRender extends LegacyEntityRender<EntityRobotNet> {

    static final float[] ROPE = { 0.84f, 0.81f, 0.7f }, WEIGHT = { 0.32f, 0.33f, 0.36f };

    public RobotNetRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityRobotNet e, double x, double y, double z, float yaw, float partialTicks) {
        Vec3d v = e.getVelocity();
        Vec3d dir = v.lengthSquared() > 1e-6 ? v.normalize() : new Vec3d(0, 0, 1);
        double t = e.age + partialTicks;
        double open = Math.min(1, t / 5), half = 0.2 + 0.55 * open, spin = t * 0.35;
        Vec3d a = dir.crossProduct(Math.abs(dir.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
        Vec3d b = dir.crossProduct(a);
        Vec3d sa = a.multiply(Math.cos(spin)).add(b.multiply(Math.sin(spin)));
        Vec3d sb = dir.crossProduct(sa);

        GL11.glPushMatrix();
        GL11.glTranslated(x, y + e.getHeight() / 2, z);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_LIGHTING);
        Vector3f cam = MatterDraw.camera();
        int n = 4, sub = 6;
        for (int line = 0; line <= n; ++line) {
            double s = -1 + 2.0 * line / n;
            Vec3d[] p1 = new Vec3d[sub + 1], p2 = new Vec3d[sub + 1];
            for (int j = 0; j <= sub; ++j) {
                double q = -1 + 2.0 * j / sub;
                p1[j] = point(sa, sb, dir, s, q, half, open);
                p2[j] = point(sa, sb, dir, q, s, half, open);
            }
            RobotDraw.ribbon(p1, 0.022, cam, ROPE);
            RobotDraw.ribbon(p2, 0.022, cam, ROPE);
        }
        for (int c = 0; c < 4; ++c) {
            RobotDraw.sphere(point(sa, sb, dir, c < 2 ? -1 : 1, c % 2 == 0 ? -1 : 1, half, open), 0.04, WEIGHT);
        }
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

    /** A point of the net at (u, v) in [-1, 1]: the middle billows behind the flight. */
    private static Vec3d point(Vec3d sa, Vec3d sb, Vec3d dir, double u, double v, double half, double open) {
        double billow = 0.22 * open * (1 - (u * u + v * v) / 2);
        return sa.multiply(u * half).add(sb.multiply(v * half)).subtract(dir.multiply(billow));
    }

}
