package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.entity.EntityTyphoon;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Draws the typhoon of Typhoon (client only): a funnel of water layers turning at different speeds, spiral bands of
 * water rising around it, and foam and spray at its base. It grows at the start and fades at the end.
 */
public class TyphoonRender extends LegacyEntityRender<EntityTyphoon> {

    public TyphoonRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    /** Radius of the funnel at height y (narrow at the bottom). */
    private static double funnel(double y, double h, double r) {
        return r * (0.28 + 0.72 * Math.pow(Math.max(0, y / h), 0.8));
    }

    @Override
    public void doRender(EntityTyphoon e, double x, double y, double z, float yaw, float partialTicks) {
        double ticks = e.age + partialTicks, time = ticks / 20.0;
        float scale = (float) Math.min(1, Math.min(ticks / 20.0, (EntityTyphoon.DURATION - ticks) / 20.0));
        if (scale <= 0) {
            return;
        }
        double r = e.radius() * scale, h = e.height() * scale;
        WaterDraw.begin();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vector3f cam = WaterDraw.camera();

        // Layers of the funnel, turning at different speeds
        RenderUtils.loadTexture(WaterDraw.WATER);
        for (int layer = 0; layer < 3; ++layer) {
            double grow = 0.82 + 0.12 * layer, spin = (2.2 - layer * 0.6) * time;
            funnelLayer(r * grow, h, spin, cam, 0.26f - 0.05f * layer);
        }
        // Rising spiral bands
        for (int i = 0; i < 5; ++i) {
            int k = 28;
            Vec3d[] pts = new Vec3d[k + 1];
            double[] radii = new double[k + 1];
            double phase = i * Math.PI * 2 / 5 + time * 3.2;
            for (int j = 0; j <= k; ++j) {
                double s = 1 - j / (double) k, yy = s * h;
                double a = phase + s * 7;
                double rr = funnel(yy, h, r) * 1.03;
                pts[j] = new Vec3d(Math.cos(a) * rr, yy, Math.sin(a) * rr);
                radii[j] = (0.07 + 0.12 * s) * (0.6 + 0.4 * scale);
            }
            WaterDraw.tube(pts, radii, cam, 0.55f, -time * 2);
        }
        // Foam and spray at the base
        WaterDraw.ring(new Vec3d(0, 0.08, 0), r * 0.9, 0.55f, time * 220);
        WaterDraw.ring(new Vec3d(0, 0.12, 0), r * 0.6, 0.45f, -time * 300);
        for (int i = 0; i < 16; ++i) {
            double f = (time * 0.9 + WaterDraw.hash(i)) % 1.0;
            double a = WaterDraw.hash(i + 30) * Math.PI * 2 + time * 3;
            double rr = r * (0.3 + 0.9 * f);
            Vec3d p = new Vec3d(Math.cos(a) * rr, 0.2 + 1.6 * f - 1.8 * f * f, Math.sin(a) * rr);
            WaterDraw.droplet(cam, p, 0.22, 0.7f * (float) (1 - f));
        }
        GL11.glPopMatrix();
        WaterDraw.end();
    }

    /** A surface of revolution following the funnel, its texture turning with spin. */
    private static void funnelLayer(double r, double h, double spin, Vector3f cam, float alpha) {
        int seg = 24, rows = 10;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < rows; ++i) {
            double y0 = h * i / rows, y1 = h * (i + 1) / rows;
            double r0 = funnel(y0, h, r), r1 = funnel(y1, h, r);
            for (int j = 0; j < seg; ++j) {
                double a0 = Math.PI * 2 * j / seg, a1 = Math.PI * 2 * (j + 1) / seg;
                layerVertex(cam, r0, y0, a0, spin, alpha, j / (double) seg, i / (double) rows);
                layerVertex(cam, r0, y0, a1, spin, alpha, (j + 1) / (double) seg, i / (double) rows);
                layerVertex(cam, r1, y1, a1, spin, alpha, (j + 1) / (double) seg, (i + 1) / (double) rows);
                layerVertex(cam, r1, y1, a0, spin, alpha, j / (double) seg, (i + 1) / (double) rows);
            }
        }
        GL11.glEnd();
    }

    private static void layerVertex(Vector3f cam, double r, double y, double a, double spin, float alpha, double u, double v) {
        double c = Math.cos(a), s = Math.sin(a);
        double px = c * r, pz = s * r;
        double vx = cam.x - px, vy = cam.y - y, vz = cam.z - pz;
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double rim = 1 - (len < 1e-6 ? 1 : Math.abs((vx * c + vz * s) / len));
        float light = (float) (0.6 + 0.6 * rim);
        GL11.glColor4f(Math.min(1, WaterDraw.R * light), Math.min(1, WaterDraw.G * light), Math.min(1, WaterDraw.B * light),
                alpha * (float) (0.4 + 0.6 * rim));
        GL11.glTexCoord2d(u * 3 + spin * 0.5, v * 2 - spin * 0.3);
        GL11.glVertex3d(px, y, pz);
    }

}
