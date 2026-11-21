package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.mentalout.entity.EntityMindField;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Renders the zone sphere of Mental Out (client only): a latitude/longitude grid that glows on its rim (fresnel) and
 * faintly everywhere else, so that it reads as a sphere from outside and as a passing wall from inside. Depth tested:
 * it shows where it crosses the terrain.
 */
public class MindFieldRender extends LegacyEntityRender<EntityMindField> {

    static final Identifier FIELD = Resources.getTexture("effects/mo_field");
    static final int LAT = 16, LON = 32;

    public MindFieldRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityMindField e, double x, double y, double z, float yaw, float partialTicks) {
        float t = e.age + partialTicks;
        double grow = Math.min(1, t / e.growTicks);
        double radius = Math.max(0.5, e.radius * (1 - Math.pow(1 - grow, 3)));
        double fade = t <= e.growTicks ? Math.min(1, t / 3) : Math.max(0, 1 - (t - e.growTicks) / (e.life - e.growTicks));
        if (fade <= 0) {
            return;
        }
        float r = ((e.color >> 16) & 255) / 255f, g = ((e.color >> 8) & 255) / 255f, b = (e.color & 255) / 255f;
        float a0 = ((e.color >>> 24) & 255) / 255f;
        Vec3d center = e.getLerpedPos(partialTicks);
        Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();

        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0);
        GL11.glDepthMask(false);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        RenderUtils.loadTexture(FIELD);

        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < LAT; ++i) {
            double v0 = (double) i / LAT, v1 = (double) (i + 1) / LAT;
            for (int j = 0; j < LON; ++j) {
                double u0 = (double) j / LON, u1 = (double) (j + 1) / LON;
                vertex(u0, v0, radius, center, cam, r, g, b, a0 * fade);
                vertex(u1, v0, radius, center, cam, r, g, b, a0 * fade);
                vertex(u1, v1, radius, center, cam, r, g, b, a0 * fade);
                vertex(u0, v1, radius, center, cam, r, g, b, a0 * fade);
            }
        }
        GL11.glEnd();

        GL11.glPopMatrix();
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(true);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
        GL11.glEnable(GL11.GL_CULL_FACE);
    }

    private static void vertex(double u, double v, double radius, Vec3d center, Vec3d cam,
                               float r, float g, float b, double alpha) {
        double lat = (v - 0.5) * Math.PI, lon = u * Math.PI * 2;
        double nx = Math.cos(lat) * Math.cos(lon), ny = Math.sin(lat), nz = Math.cos(lat) * Math.sin(lon);
        double px = nx * radius, py = ny * radius, pz = nz * radius;
        double vx = center.x + px - cam.x, vy = center.y + py - cam.y, vz = center.z + pz - cam.z;
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double facing = len < 1e-4 ? 1 : Math.abs((vx * nx + vy * ny + vz * nz) / len);
        double rim = 1 - facing;
        GL11.glColor4f(r, g, b, (float) (alpha * (0.28 + 0.72 * rim * rim)));
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(px, py, pz);
    }

}
