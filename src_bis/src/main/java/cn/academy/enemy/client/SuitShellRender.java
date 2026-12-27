package cn.academy.enemy.client;

import cn.academy.enemy.EntitySuitShell;
import cn.academy.robot.client.RobotDraw;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;

/** Draws a shell of the anti-barrier shotgun (client only): a dark slug and its glowing trail. */
public class SuitShellRender extends LegacyEntityRender<EntitySuitShell> {

    private static final float[] SLUG = { 0.3f, 0.28f, 0.24f }, TRAIL = { 1.0f, 0.75f, 0.3f };

    public SuitShellRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntitySuitShell e, double x, double y, double z, float yaw, float partialTicks) {
        Vec3d v = e.getVelocity();
        Vec3d dir = v.lengthSquared() > 1e-6 ? v.normalize() : new Vec3d(0, 0, 1);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y + e.getHeight() / 2, z);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_LIGHTING);
        RobotDraw.latheAxis(dir.multiply(-0.08), dir.multiply(0.1),
                new double[][] { { 0, 0.05 }, { 0.6, 0.05 }, { 1, 0.02 } }, 10, SLUG);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);
        RobotDraw.latheAxis(dir.multiply(-0.9), dir.multiply(-0.08), new double[][] { { 0, 0.0 }, { 1, 0.025 } }, 6, TRAIL);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

}
