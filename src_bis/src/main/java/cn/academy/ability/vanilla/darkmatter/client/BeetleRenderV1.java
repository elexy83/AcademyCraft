package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * The first model of the white beetle, kept aside (not registered; the current one is BeetleRender, closer to the
 * design of Toaru). To use it again, register BeetleRenderV1 instead of BeetleRender in DMClient.
 * <p>
 * Draws the white beetle (client only), modelled in lit solids: a white armored shell, the pronotum with a small
 * horn, the head with the great forked horn and red eyes, six legs, and membranous wings beating behind the shell.
 */
public class BeetleRenderV1 extends LegacyEntityRender<EntityWhiteBeetle> {

    public BeetleRenderV1(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    private static Vec3d v(double x, double y, double z) {
        return new Vec3d(x, y, z);
    }

    @Override
    public void doRender(EntityWhiteBeetle e, double x, double y, double z, float yaw, float partialTicks) {
        double time = (e.age + partialTicks) / 20.0;
        float bodyYaw = MathHelper.lerpAngleDegrees(partialTicks, e.prevBodyYaw, e.bodyYaw);
        boolean hurt = e.hurtTime > 0 || e.deathTime > 0;
        float r = hurt ? 1.0f : 0.93f, g = hurt ? 0.55f : 0.94f, b = hurt ? 0.55f : 0.98f;

        GL11.glPushMatrix();
        GL11.glTranslated(x, y + 0.05 * Math.sin(time * 3), z);
        GL11.glRotated(-bodyYaw, 0, 1, 0); // +z: forward
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_LIGHTING);

        // Shell, pronotum, head
        MatterDraw.solidEllipsoid(v(0, 0.45, -0.15), 0.36, 0.26, 0.5, r, g, b);
        MatterDraw.solidTube(new Vec3d[] { v(0, 0.715, 0.28), v(0, 0.69, -0.3), v(0, 0.55, -0.62) },
                new double[] { 0.014, 0.014, 0.01 }, r * 0.55f, g * 0.55f, b * 0.6f);
        MatterDraw.solidEllipsoid(v(0, 0.5, 0.33), 0.3, 0.22, 0.22, r, g, b);
        MatterDraw.solidEllipsoid(v(0, 0.45, 0.56), 0.17, 0.13, 0.14, r * 0.96f, g * 0.96f, b);
        // The great horn, forked at its end, and the small horn of the pronotum
        MatterDraw.solidTube(new Vec3d[] { v(0, 0.52, 0.62), v(0, 0.68, 0.88), v(0, 0.95, 1.08), v(0, 1.2, 1.16) },
                new double[] { 0.075, 0.065, 0.05, 0.04 }, r, g, b);
        for (int s = -1; s <= 1; s += 2) {
            MatterDraw.solidTube(new Vec3d[] { v(0, 1.2, 1.16), v(0.07 * s, 1.31, 1.2), v(0.1 * s, 1.4, 1.2) },
                    new double[] { 0.035, 0.025, 0.01 }, r, g, b);
        }
        MatterDraw.solidTube(new Vec3d[] { v(0, 0.7, 0.38), v(0, 0.86, 0.5), v(0, 0.93, 0.62) },
                new double[] { 0.05, 0.035, 0.012 }, r, g, b);
        // Six legs, swinging
        double[] zs = { 0.28, 0.02, -0.24 };
        for (int i = 0; i < 3; ++i) {
            for (int s = -1; s <= 1; s += 2) {
                double swing = 0.06 * Math.sin(time * 6 + i * 2.1 + (s > 0 ? Math.PI : 0));
                Vec3d hip = v(0.22 * s, 0.34, zs[i]);
                Vec3d knee = v(0.48 * s, 0.42, zs[i] + 0.08 * (1 - i) + swing);
                Vec3d foot = v(0.6 * s, 0.1, zs[i] + 0.16 * (1 - i) + swing * 1.5);
                MatterDraw.solidTube(new Vec3d[] { hip, knee, foot }, new double[] { 0.035, 0.028, 0.012 },
                        r * 0.9f, g * 0.9f, b * 0.92f);
            }
        }
        // Red eyes, glowing
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);
        for (int s = -1; s <= 1; s += 2) {
            MatterDraw.solidEllipsoid(v(0.13 * s, 0.49, 0.62), 0.036, 0.036, 0.036, 1.0f, 0.32f, 0.08f);
        }
        // Membranous wings beating behind the shell
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_CULL_FACE);
        double beat = Math.toRadians(25 + 30 * Math.sin(time * 45));
        for (int s = -1; s <= 1; s += 2) {
            wing(s, beat);
        }
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

    /** A membranous wing: an ellipse from its root on the back, raised by the beat. */
    private static void wing(int s, double beat) {
        Vec3d root = v(0.12 * s, 0.68, 0.05);
        double c = Math.cos(beat), sn = Math.sin(beat);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glColor4f(0.95f, 0.97f, 1.0f, 0.45f);
        GL11.glVertex3d(root.x, root.y, root.z);
        int n = 16;
        for (int k = 0; k <= n; ++k) {
            double a = Math.PI * 2 * k / n;
            double along = 0.45 + 0.45 * Math.cos(a), across = 0.18 * Math.sin(a);
            // spread outward (x) and backward (-z), raised around the body axis
            double lx = along * 0.85 * s, lz = -along * 0.5 + across;
            Vec3d p = root.add(lx * c, Math.abs(lx) * sn, lz);
            GL11.glColor4f(0.95f, 0.97f, 1.0f, k % 2 == 0 ? 0.35f : 0.3f);
            GL11.glVertex3d(p.x, p.y, p.z);
        }
        GL11.glEnd();
    }

}
