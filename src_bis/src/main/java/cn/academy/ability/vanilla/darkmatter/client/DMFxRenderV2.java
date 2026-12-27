package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.entity.EntityDMFx;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The second version of Dark Matter's short effects (kept for reference, not registered: DMFxRender draws the third,
 * line B of POWER_DESIGN.md § 10). Draws the short effects of Dark Matter (client only), additive white light. Computed in world coordinates, drawn
 * relative to the effect entity.
 */
public class DMFxRenderV2 extends LegacyEntityRender<EntityDMFx> {

    /** The kinds of the second version that the third doesn't send any more. */
    private static final int SLASH = 0, LANCE = 2;

    private static final Vec3d UP = new Vec3d(0, 1, 0);

    public DMFxRenderV2(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityDMFx e, double x, double y, double z, float yaw, float partialTicks) {
        float p = e.progress(partialTicks);
        if (p < 0) {
            return;
        }
        MatterDraw.beginSoft();
        MatterDraw.additive(true);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d origin = e.getLerpedPos(partialTicks);
        GL11.glTranslated(-origin.x, -origin.y, -origin.z); // world coordinates from here
        Vector3f cam = MatterDraw.camera();
        double time = (e.age + partialTicks) / 20.0;
        switch (e.kind) {
            case SLASH -> slash(e, p);
            case EntityDMFx.GALE -> gale(e, p, cam, time);
            case LANCE -> lance(e, partialTicks, cam);
            case EntityDMFx.EXPLOSION -> explosion(e, p, cam, time);
            case EntityDMFx.SPARKLE -> sparkle(e, p, cam, time);
            case EntityDMFx.CONVERGE -> converge(e, p, cam, time);
            case EntityDMFx.CUT -> cut(e, p, cam);
            default -> {}
        }
        GL11.glPopMatrix();
        MatterDraw.end();
    }

    private static Vec3d horizontal(Vec3d v) {
        Vec3d h = new Vec3d(v.x, 0, v.z);
        return h.lengthSquared() < 1e-6 ? new Vec3d(0, 0, 1) : h.normalize();
    }

    /**
     * The cut of Wing Strike: a thin, sharp crescent drawn diagonally across the front (from high on one side to low
     * on the other) in two ticks, with a soft halo, then fading. Thickest in its middle, pointed at its ends.
     */
    private static void slash(EntityDMFx e, float p) {
        Vec3d fwd = horizontal(e.look), side = fwd.crossProduct(UP).normalize();
        Vec3d tilt = side.multiply(Math.cos(Math.toRadians(35))).add(UP.multiply(Math.sin(Math.toRadians(35))));
        double radius = e.size * 0.55;
        double reveal = Math.min(1, p * 3);
        float fade = (float) Math.pow(1 - p, 1.5);
        int k = 24;
        RenderUtils.loadTexture(MatterDraw.GLOW);
        GL11.glBegin(GL11.GL_QUADS);
        for (int layer = 0; layer < 2; ++layer) {
            double width = layer == 0 ? 0.75 : 0.12; // halo, then the bright edge
            float alpha = layer == 0 ? 0.45f * fade : fade;
            double uSpan = layer == 0 ? 0.9 : 0.25;
            for (int j = 0; j < k; ++j) {
                double u0 = j / (double) k * reveal, u1 = (j + 1) / (double) k * reveal;
                double w0 = width * Math.sin(Math.PI * u0) + 0.01, w1 = width * Math.sin(Math.PI * u1) + 0.01;
                cutVertex(e.at, fwd, tilt, radius - w0 / 2, u0, alpha, 0.5 - uSpan / 2);
                cutVertex(e.at, fwd, tilt, radius + w0 / 2, u0, alpha, 0.5 + uSpan / 2);
                cutVertex(e.at, fwd, tilt, radius + w1 / 2, u1, alpha, 0.5 + uSpan / 2);
                cutVertex(e.at, fwd, tilt, radius - w1 / 2, u1, alpha, 0.5 - uSpan / 2);
            }
        }
        GL11.glEnd();
    }

    /** The bright line of a cut across an entity: drawn from one end to the other in a tick, then fading. */
    private static void cut(EntityDMFx e, float p, Vector3f cam) {
        Vec3d fwd = horizontal(e.look), side = fwd.crossProduct(UP).normalize();
        // from high on the right to low on the left, like the cut of the wing
        Vec3d dir = side.multiply(-Math.cos(Math.toRadians(40))).subtract(UP.multiply(Math.sin(Math.toRadians(40))));
        double half = e.size / 2, reveal = Math.min(1, p * 4);
        float fade = (float) Math.pow(1 - p, 1.2);
        Vec3d a = e.at.subtract(dir.multiply(half)), b = a.add(dir.multiply(2 * half * reveal));
        RenderUtils.loadTexture(MatterDraw.GLOW);
        GL11.glBegin(GL11.GL_QUADS);
        MatterDraw.bandQuad(cam, a, b, 0.4, 0.4, 1, 1, 1, 0.4f * fade);
        MatterDraw.bandQuad(cam, a, b, 0.07, 0.07, 1, 1, 1, fade);
        GL11.glEnd();
        MatterDraw.billboard(MatterDraw.GLOW, cam, e.at, 1.2 * (1 - p), 0, 1, 1, 1, 0.6f * fade);
    }

    /** A point of the cut: u from 0 (high, one side) to 1 (low, other side), on the tilted arc of radius r. */
    private static void cutVertex(Vec3d c, Vec3d fwd, Vec3d tilt, double r, double u, float alpha, double texU) {
        double a = Math.toRadians(85 - 170 * u);
        Vec3d p = c.add(fwd.multiply(Math.cos(a) * r * 0.8)).add(tilt.multiply(Math.sin(a) * r));
        GL11.glColor4f(1, 1, 1, alpha);
        GL11.glTexCoord2d(texU, 0.5);
        GL11.glVertex3d(p.x, p.y, p.z);
    }

    /** Glittering streaks of wind rushing forward in a cone. */
    private static void gale(EntityDMFx e, float p, Vector3f cam, double time) {
        Vec3d fwd = e.look.normalize(), side = horizontal(fwd).crossProduct(UP).normalize();
        Vec3d up = side.crossProduct(fwd);
        for (int i = 0; i < 40; ++i) {
            double h1 = MatterDraw.hash(e.seed + i), h2 = MatterDraw.hash(e.seed + i + 100), h3 = MatterDraw.hash(e.seed + i + 200);
            Vec3d dir = MatterDraw.rotate(MatterDraw.rotate(fwd, up, (h1 - 0.5) * Math.toRadians(70)), side,
                    (h2 - 0.5) * Math.toRadians(40));
            double dist = (p * 1.3 - h3 * 0.3) * e.size;
            if (dist < 0.5) {
                continue;
            }
            Vec3d head = e.at.add(dir.multiply(dist));
            MatterDraw.ribbon(MatterDraw.BEAM, cam, new Vec3d[] { head.subtract(dir.multiply(1.6)), head },
                    new double[] { 0.02, 0.12 }, 1, 1, 1, 0.6f * (1 - p));
            if (i % 2 == 0) {
                float twinkle = (float) Math.abs(Math.sin(time * 9 + i));
                MatterDraw.billboard(MatterDraw.SPARKLE, cam, head, 0.3, time * 3 + i, 1, 1, 1, twinkle * (1 - p));
            }
        }
        double r = 1 + p * e.size * 0.8;
        MatterDraw.flat(MatterDraw.RING, e.at.add(fwd.multiply(p * e.size * 0.9)), side, up, r, 1, 1, 1, 0.35f * (1 - p));
    }

    /** Both wings stretched forward to the point, like blades, then pulled back. */
    private static void lance(EntityDMFx e, float partialTicks, Vector3f cam) {
        double t = e.age + partialTicks;
        double ext = t < 3 ? t / 3 : t < 7 ? 1 : Math.max(0, 1 - (t - 7) / 3);
        if (ext <= 0) {
            return;
        }
        Vec3d base = e.player != null ? e.player.getLerpedPos(partialTicks).add(0, 1.4, 0) : e.at;
        Vec3d fwd = horizontal(e.look), side = fwd.crossProduct(UP).normalize();
        for (int s = -1; s <= 1; s += 2) {
            Vec3d root = base.add(side.multiply(0.45 * s)).subtract(fwd.multiply(0.15));
            Vec3d tip = root.add(e.to.subtract(root).multiply(ext));
            Vec3d mid = root.lerp(tip, 0.5).add(side.multiply(0.25 * s));
            Vec3d[] pts = { root, mid, tip };
            MatterDraw.ribbon(MatterDraw.FEATHER, cam, pts, new double[] { 0.5, 0.32, 0.08 }, 1, 1, 1, 0.9f);
            MatterDraw.billboard(MatterDraw.GLOW, cam, tip, 0.8, 0, 1, 1, 1, 0.7f);
        }
    }

    /** The white explosion: a flash, a shell growing, a ring and sparkles thrown out. */
    private static void explosion(EntityDMFx e, float p, Vector3f cam, double time) {
        double ease = 1 - Math.pow(1 - p, 3);
        MatterDraw.billboard(MatterDraw.GLOW, cam, e.at, e.size * 3.5 * Math.sqrt(1 - p), 0, 1, 1, 1, 1 - p);
        MatterDraw.shell(e.at, e.size * ease, cam, 1, 1, 1, 0.9f * (1 - p));
        MatterDraw.flat(MatterDraw.RING, e.at, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), e.size * 1.3 * ease, 1, 1, 1,
                0.7f * (1 - p));
        for (int i = 0; i < 30; ++i) {
            double th = MatterDraw.hash(e.seed + i) * Math.PI, ph = MatterDraw.hash(e.seed + i + 50) * Math.PI * 2;
            Vec3d dir = new Vec3d(Math.sin(th) * Math.cos(ph), Math.cos(th), Math.sin(th) * Math.sin(ph));
            Vec3d at = e.at.add(dir.multiply(e.size * 1.25 * ease));
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, at, 0.4, time * 4 + i, 1, 1, 1, 1 - p);
        }
    }

    /** A small burst of sparkles. */
    private static void sparkle(EntityDMFx e, float p, Vector3f cam, double time) {
        int n = 6 + (int) (e.size * 10);
        for (int i = 0; i < n; ++i) {
            double th = MatterDraw.hash(e.seed + i) * Math.PI, ph = MatterDraw.hash(e.seed + i + 50) * Math.PI * 2;
            Vec3d dir = new Vec3d(Math.sin(th) * Math.cos(ph), Math.cos(th) * 0.6 + 0.3, Math.sin(th) * Math.sin(ph));
            float twinkle = (float) (0.5 + 0.5 * Math.sin(time * 10 + i));
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, e.at.add(dir.multiply(e.size * 0.9 * p)), 0.18 * e.size + 0.08,
                    time * 3 + i, 1, 1, 1, twinkle * (1 - p));
        }
        MatterDraw.billboard(MatterDraw.GLOW, cam, e.at, e.size * 1.2 * (1 - p), 0, 1, 1, 1, 0.6f * (1 - p));
    }

    /** Matter gathering at a point (the creation of the beetle), then a flash. */
    private static void converge(EntityDMFx e, float p, Vector3f cam, double time) {
        for (int i = 0; i < 28; ++i) {
            double a = i * 2.399 + p * 7, r = 2.6 * (1 - p) * (0.6 + 0.4 * MatterDraw.hash(e.seed + i));
            double yy = (MatterDraw.hash(e.seed + i + 70) - 0.5) * 2.4 * (1 - p);
            Vec3d at = e.at.add(Math.cos(a) * r, yy, Math.sin(a) * r);
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, at, 0.3, time * 3 + i, 1, 1, 1, Math.min(1, p * 4));
        }
        if (p > 0.75) {
            float f = (p - 0.75f) / 0.25f;
            MatterDraw.billboard(MatterDraw.GLOW, cam, e.at, 4.5 * f, 0, 1, 1, 1, 1 - f);
        }
    }

}
