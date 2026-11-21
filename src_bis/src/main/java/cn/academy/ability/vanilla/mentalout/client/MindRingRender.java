package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.mentalout.entity.EntityMindRing;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Renders the rings of Mental Out (client only): AcademyCraft's ripple texture, tinted and glowing (additive).
 */
public class MindRingRender extends LegacyEntityRender<EntityMindRing> {

    static final Identifier RING = Resources.getTexture("effects/ripple");
    static final Identifier STAR = Resources.getTexture("effects/mo_star");

    public MindRingRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityMindRing e, double x, double y, double z, float yaw, float partialTicks) {
        float p = e.progress(partialTicks);
        if (p < 0) {
            return;
        }
        float time = e.age + partialTicks;
        float r = ((e.color >> 16) & 255) / 255f, g = ((e.color >> 8) & 255) / 255f, b = (e.color & 255) / 255f;
        float a0 = ((e.color >>> 24) & 255) / 255f;

        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0);
        GL11.glDepthMask(false);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);

        // Follow the entity exactly (the ring itself moves one tick late)
        Vec3d pos = e.getLerpedPos(partialTicks);
        if (e.follow != null) {
            Vec3d fp = e.follow.getLerpedPos(partialTicks);
            double fy = fp.y + e.followY(e.follow);
            GL11.glTranslated(fp.x - pos.x, fy - pos.y, fp.z - pos.z);
            pos = new Vec3d(fp.x, fy, fp.z);
        }

        if (e.style == EntityMindRing.STYLE_HALO) {
            // Constant size, gentle pulse; fades in and out over 10 ticks, so that the halos sent one after the other
            // during a long freeze cross-fade. The animation runs on the world clock: consecutive halos are in sync.
            float fade = Math.min(1, time / 10f) * Math.min(1, (e.delay + e.life - time) / 10f);
            float clock = (float) (e.getWorld().getTime() % 24000L) + partialTicks;
            float size = e.endSize * (1 + 0.06f * (float) Math.sin(clock * 0.25));
            GL11.glPushMatrix();
            GL11.glRotated(clock * 4, 0, 1, 0);
            GL11.glColor4f(r, g, b, a0 * 0.85f * fade);
            RenderUtils.loadTexture(RING);
            flatQuad(size);
            GL11.glPopMatrix();
            // Three stars orbiting above the head, like a stunned mind
            RenderUtils.loadTexture(STAR);
            for (int i = 0; i < 3; ++i) {
                double ang = clock * 0.12 + i * Math.PI * 2 / 3;
                double sx = Math.cos(ang) * size * 0.42, sz = Math.sin(ang) * size * 0.42;
                double sy = 0.06 * Math.sin(clock * 0.2 + i);
                GL11.glPushMatrix();
                GL11.glTranslated(sx, sy, sz);
                faceCamera(pos.add(sx, sy, sz));
                GL11.glColor4f(Math.min(1, r + 0.2f), Math.min(1, g + 0.2f), Math.min(1, b + 0.2f), fade);
                flatQuad(0.32f);
                GL11.glPopMatrix();
            }
        } else {
            // An expanding ring that fades out
            double eased = 1 - Math.pow(1 - p, 2.2);
            float size = (float) (e.startSize + (e.endSize - e.startSize) * eased);
            float alpha = a0 * (1 - p) * Math.min(1, (time - e.delay) / 2f);
            if (e.style == EntityMindRing.STYLE_CAMERA) {
                faceCamera(pos);
            }
            GL11.glColor4f(r, g, b, alpha);
            RenderUtils.loadTexture(RING);
            flatQuad(size);
        }

        GL11.glPopMatrix();
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(true);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
        GL11.glEnable(GL11.GL_CULL_FACE);
    }

    /** Rotates so that the local Y axis points to the camera (like RippleMarkRender's faceViewer). */
    static void faceCamera(Vec3d pos) {
        Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        double dx = cam.x - pos.x, dy = cam.y - pos.y, dz = cam.z - pos.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        GL11.glRotated(Math.toDegrees(Math.atan2(dx, dz)), 0, 1, 0);
        GL11.glRotated(Math.toDegrees(Math.atan2(h, dy)), 1, 0, 0);
    }

    /** A square of the given size in the XZ plane, centered. */
    static void flatQuad(float size) {
        double s = size / 2;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(-s, 0, -s);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(-s, 0, s);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(s, 0, s);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(s, 0, -s);
        GL11.glEnd();
    }

}
