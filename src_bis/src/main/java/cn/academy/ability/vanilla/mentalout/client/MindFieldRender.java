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
 * Renders the zone sphere of Mental Out (client only; Exterior, Common Enemy), additive and depth tested (it shows
 * where it crosses the terrain): a glowing shell, faint at its middle and bright on its silhouette (it reads as a
 * sphere from outside and as a passing wall from inside), white turning to the field's color at the rim, brighter
 * while it expands; a net of Misaki's stars on it (mo_field_stars, tiled about every 3.5 blocks), twinkling; two bands
 * of light sweeping it from the top down; a flash when the wave reaches its radius; then it breaks up in patches.
 * Previewed by tools/mentalout/field_preview.py (the same math).
 */
public class MindFieldRender extends LegacyEntityRender<EntityMindField> {

    static final Identifier STARS = Resources.getTexture("effects/mo_field_stars");
    static final int LAT = 24, LON = 48;

    public MindFieldRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    private static double hash(int n) {
        double s = Math.sin(n * 12.9898 + 4.1414) * 43758.5453;
        return s - Math.floor(s);
    }

    private static double smoothstep(double e0, double e1, double x) {
        double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    @Override
    public void doRender(EntityMindField e, double x, double y, double z, float yaw, float partialTicks) {
        float t = e.age + partialTicks;
        double grow = Math.min(1, t / e.growTicks);
        double radius = Math.max(0.5, e.radius * (1 - Math.pow(1 - grow, 3)));
        double fadeIn = Math.min(1, t / 3);
        double after = t - e.growTicks, rest = Math.max(1, e.life - e.growTicks);
        double dissolve = after <= 0 ? 0 : Math.min(1.15, Math.max(0, after / rest * 1.3 - 0.25));
        double flash = Math.exp(-(after / 3.0) * (after / 3.0));
        double surge = grow < 1 ? 1.4 : 1;
        double sweep = (t - e.growTicks * 0.5) / (e.life - e.growTicks * 0.5);
        double b1 = 1.08 - sweep * 1.3, b2 = b1 + 0.38;
        int tilesU = (int) Math.min(96, Math.max(8, Math.round(2 * Math.PI * e.radius / 3.5))), tilesV = tilesU / 2;
        double scroll = t * 0.0015;

        float r = ((e.color >> 16) & 255) / 255f, g = ((e.color >> 8) & 255) / 255f, b = (e.color & 255) / 255f;
        float a0 = ((e.color >>> 24) & 255) / 255f;
        float sr = Math.min(1, r + 0.15f), sg = Math.min(1, g * 0.95f + 0.1f), sb = Math.min(1, b * 0.9f + 0.25f);
        Vec3d center = e.getLerpedPos(partialTicks);
        Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();

        // the vertices: position, shell color and alpha, stars alpha
        int n = (LAT + 1) * (LON + 1);
        double[] px = new double[n], py = new double[n], pz = new double[n];
        float[] rim = new float[n], shell = new float[n], stars = new float[n];
        for (int i = 0; i <= LAT; ++i) {
            double lat = ((double) i / LAT - 0.5) * Math.PI, vl = (double) i / LAT;
            double band = Math.exp(-sq((vl - b1) / 0.035)) + Math.exp(-sq((vl - b2) / 0.035));
            for (int j = 0; j <= LON; ++j) {
                int k = i * (LON + 1) + j;
                double lon = (double) j / LON * Math.PI * 2;
                double nx = Math.cos(lat) * Math.cos(lon), ny = Math.sin(lat), nz = Math.cos(lat) * Math.sin(lon);
                px[k] = nx * radius;
                py[k] = ny * radius;
                pz[k] = nz * radius;
                double vx = center.x + px[k] - cam.x, vy = center.y + py[k] - cam.y, vz = center.z + pz[k] - cam.z;
                double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
                double facing = len < 1e-4 ? 1 : Math.abs((vx * nx + vy * ny + vz * nz) / len);
                double rm = 1 - facing;
                double noise = hash(i * 73 + j * 151);
                double keep = smoothstep(dissolve - 0.12, dissolve + 0.12, noise);
                double twinkle = 0.65 + 0.35 * Math.sin(t * 0.25 + noise * 20);
                rim[k] = (float) rm;
                shell[k] = (float) Math.min(1, a0 * fadeIn * keep * (0.015 + 0.5 * Math.pow(rm, 3) * surge + 0.3 * band + 0.4 * flash * rm));
                stars[k] = (float) Math.min(1, a0 * fadeIn * keep * twinkle * (0.1 + 0.4 * Math.pow(rm, 1.5) + 0.5 * band + 0.3 * flash));
            }
        }

        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0);
        GL11.glDepthMask(false);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);

        // the shell: white turning to the field's color at the rim
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < LAT; ++i) {
            for (int j = 0; j < LON; ++j) {
                int k00 = i * (LON + 1) + j, k01 = k00 + 1, k10 = k00 + LON + 1, k11 = k10 + 1;
                if (shell[k00] + shell[k01] + shell[k10] + shell[k11] <= 0.002f) {
                    continue;
                }
                for (int k : new int[] { k00, k01, k11, k10 }) {
                    float rm = rim[k];
                    GL11.glColor4f(1 + (r - 1) * rm, 1 + (g - 1) * rm, 1 + (b - 1) * rm, shell[k]);
                    GL11.glVertex3d(px[k], py[k], pz[k]);
                }
            }
        }
        GL11.glEnd();
        GL11.glEnable(GL11.GL_TEXTURE_2D);

        // the net of stars
        RenderUtils.loadTexture(STARS);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < LAT; ++i) {
            for (int j = 0; j < LON; ++j) {
                int k00 = i * (LON + 1) + j, k01 = k00 + 1, k10 = k00 + LON + 1, k11 = k10 + 1;
                if (stars[k00] + stars[k01] + stars[k10] + stars[k11] <= 0.002f) {
                    continue;
                }
                starVertex(px, py, pz, stars, sr, sg, sb, k00, (double) j / LON * tilesU + scroll, (double) i / LAT * tilesV);
                starVertex(px, py, pz, stars, sr, sg, sb, k01, (double) (j + 1) / LON * tilesU + scroll, (double) i / LAT * tilesV);
                starVertex(px, py, pz, stars, sr, sg, sb, k11, (double) (j + 1) / LON * tilesU + scroll, (double) (i + 1) / LAT * tilesV);
                starVertex(px, py, pz, stars, sr, sg, sb, k10, (double) j / LON * tilesU + scroll, (double) (i + 1) / LAT * tilesV);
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

    private static double sq(double v) {
        return v * v;
    }

    private static void starVertex(double[] px, double[] py, double[] pz, float[] alpha, float r, float g, float b,
                                   int k, double u, double v) {
        GL11.glColor4f(r, g, b, alpha[k]);
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(px[k], py[k], pz[k]);
    }

}
