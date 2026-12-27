package cn.academy.robot.client;

import cn.academy.ability.vanilla.darkmatter.client.MatterDraw;
import cn.academy.robot.EntityNetWrap;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Draws the net of a security robot wrapped around what it caught (client only): a cage of ropes around the target,
 * closing in when it lands, knotted at the top.
 */
public class NetWrapRender extends LegacyEntityRender<EntityNetWrap> {

    public NetWrapRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityNetWrap e, double x, double y, double z, float yaw, float partialTicks) {
        Entity target = e.target;
        if (target == null) {
            return;
        }
        Vec3d tp = target.getLerpedPos(partialTicks), wp = e.getLerpedPos(partialTicks);
        double close = 1 + 0.4 * Math.max(0, 1 - (e.age + partialTicks) / 4);
        double rx = (target.getWidth() * 0.62 + 0.08) * close, ry = target.getHeight() * 0.56 * close;
        Vec3d c = new Vec3d(0, target.getHeight() / 2, 0);

        GL11.glPushMatrix();
        GL11.glTranslated(x + tp.x - wp.x, y + tp.y - wp.y, z + tp.z - wp.z);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_LIGHTING);
        Vector3f cam = MatterDraw.camera();
        int sub = 10;
        for (int m = 0; m < 8; ++m) { // meridians
            double ph = Math.PI * 2 * m / 8;
            Vec3d[] pts = new Vec3d[sub + 1];
            for (int j = 0; j <= sub; ++j) {
                double th = Math.toRadians(-82 + 164.0 * j / sub);
                pts[j] = c.add(Math.cos(th) * Math.cos(ph) * rx, Math.sin(th) * ry, Math.cos(th) * Math.sin(ph) * rx);
            }
            RobotDraw.ribbon(pts, 0.024, cam, RobotNetRender.ROPE);
        }
        for (double lat : new double[] { -50, -15, 20, 55 }) { // parallels
            double th = Math.toRadians(lat);
            Vec3d[] pts = new Vec3d[17];
            for (int j = 0; j <= 16; ++j) {
                double ph = Math.PI * 2 * j / 16;
                pts[j] = c.add(Math.cos(th) * Math.cos(ph) * rx, Math.sin(th) * ry, Math.cos(th) * Math.sin(ph) * rx);
            }
            RobotDraw.ribbon(pts, 0.024, cam, RobotNetRender.ROPE);
        }
        RobotDraw.sphere(c.add(0, ry, 0), 0.05, RobotNetRender.WEIGHT);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

}
