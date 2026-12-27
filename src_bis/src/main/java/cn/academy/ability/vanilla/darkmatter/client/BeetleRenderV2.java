package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle;
import cn.academy.robot.client.RobotDraw;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Draws the white beetle (client only), after the white beetles of Toaru (Beetle 05): a white rhinoceros beetle with a
 * smooth luster. Its great horn (its cannon) rises forward from its head in blocky segments, then a flat blade
 * forking at its top, lying across, with a black hexagonal hole and a red three dot mark facing forward; a smaller
 * hooked horn on its pronotum, a big spike between pronotum and elytra; conical spikes: a line on each elytron along
 * the seam between them, one along their junction with the body; six long jagged legs with claws; round red eyes. Standing, its elytra are closed; flying, they open and its long thin wings beat. The first model is kept
 * aside in BeetleRenderV1. (The second model, drawn by code, 2026-11-21; kept aside since the model made with Blender
 * replaced it, 2026-12-16: BeetleRender.)
 */
public class BeetleRenderV2 extends LegacyEntityRender<EntityWhiteBeetle> {

    private static final float[] WHITE = { 0.95f, 0.95f, 0.99f }, SHADE = { 0.84f, 0.82f, 0.95f },
            LINE = { 0.45f, 0.42f, 0.58f }, BLACK = { 0.06f, 0.06f, 0.09f }, RED = { 0.88f, 0.12f, 0.1f },
            RING = { 1.0f, 0.82f, 0.25f }, EYE_RED = { 1.0f, 0.32f, 0.1f };

    private static final double SCALE = 0.8;
    private static final Vec3d X = new Vec3d(1, 0, 0), Y = new Vec3d(0, 1, 0), Z = new Vec3d(0, 0, 1);
    /** The elytra: center and radii. */
    private static final Vec3d EC = new Vec3d(0, 0.6, -0.22);
    private static final double ERX = 0.4, ERY = 0.26, ERZ = 0.56;
    /** Legs {coxa, knee, foot} of the right side (x mirrored for the left). */
    private static final double[][][] LEGS = {
            { { 0.16, 0.48, 0.32 }, { 0.52, 0.72, 0.55 }, { 0.85, 0.03, 1.0 } },
            { { 0.18, 0.46, 0.08 }, { 0.62, 0.72, 0.12 }, { 1.05, 0.03, 0.22 } },
            { { 0.17, 0.46, -0.18 }, { 0.55, 0.7, -0.5 }, { 0.9, 0.03, -1.0 } } };

    public BeetleRenderV2(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 0.6f;
    }

    private static Vec3d v(double x, double y, double z) {
        return new Vec3d(x, y, z);
    }

    private static Vec3d lerp(Vec3d a, Vec3d b, double t) {
        return a.add(b.subtract(a).multiply(t));
    }

    @Override
    public void doRender(EntityWhiteBeetle e, double x, double y, double z, float yaw, float partialTicks) {
        double time = (e.age + partialTicks) / 20.0;
        float bodyYaw = MathHelper.lerpAngleDegrees(partialTicks, e.prevBodyYaw, e.bodyYaw);
        double fly = MathHelper.clamp(MathHelper.lerp(partialTicks, e.prevFlyAnim, e.flyAnim), 0, 1);
        boolean hurt = e.hurtTime > 0 || e.deathTime > 0;
        double dx = e.getX() - e.prevX, dz = e.getZ() - e.prevZ;
        double moving = Math.min(1, Math.sqrt(dx * dx + dz * dz) * 12);

        GL11.glPushMatrix();
        GL11.glTranslated(x, y + 0.05 * Math.sin(time * 3) * fly, z);
        GL11.glRotated(-bodyYaw, 0, 1, 0); // +z: forward
        GL11.glScaled(SCALE, SCALE, SCALE);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_LIGHTING);
        RobotDraw.tint(1, hurt ? 0.55f : 1, hurt ? 0.55f : 1);

        // the elytra: two halves opening around the top of the body when it flies
        for (int s = -1; s <= 1; s += 2) {
            GL11.glPushMatrix();
            GL11.glTranslated(0, 0.8, 0.05);
            GL11.glRotated(12 * fly, 1, 0, 0);
            GL11.glRotated(48 * fly * s, 0, 0, 1);
            GL11.glTranslated(0, -0.8, -0.05);
            double ph0 = s > 0 ? -Math.PI / 2 : Math.PI / 2;
            RobotDraw.ellipsoidPart(EC, ERX, ERY, ERZ, ph0, ph0 + Math.PI, WHITE);
            elytraSpikes(s);
            GL11.glPopMatrix();
        }
        RobotDraw.ellipsoid(v(0, 0.5, -0.2), 0.3, 0.16, 0.48, SHADE); // the abdomen under them
        RobotDraw.plate(v(0, 0.82, 0.02), Z, Y, new double[][] { { 0.13, -0.02 }, { -0.13, 0 }, { -0.06, 0.26 } }, 0.05,
                WHITE);

        // pronotum and its hooked horn, head, mandibles
        RobotDraw.ellipsoid(v(0, 0.64, 0.34), 0.31, 0.21, 0.24, WHITE);
        RobotDraw.tube(new Vec3d[] { v(0, 0.8, 0.36), v(0, 0.98, 0.4), v(0, 1.11, 0.47), v(0, 1.15, 0.58), v(0, 1.08, 0.66) },
                new double[] { 0.06, 0.05, 0.04, 0.03, 0.01 }, WHITE);
        RobotDraw.plate(v(0, 0.56, 0.6), Z, Y, new double[][] { { -0.12, -0.1 }, { 0.13, -0.07 }, { 0.13, 0.08 }, { -0.12, 0.11 } },
                0.3, WHITE);
        for (int s = -1; s <= 1; s += 2) {
            RobotDraw.plate(v(0.08 * s, 0.48, 0.68), Z, Y, new double[][] { { 0, 0 }, { 0.17, -0.02 }, { 0.22, -0.1 },
                    { 0.14, -0.08 }, { 0.1, -0.13 }, { 0.03, -0.08 } }, 0.04, SHADE);
        }

        greatHorn();
        for (int i = 0; i < 3; ++i) {
            for (int s = -1; s <= 1; s += 2) {
                leg(i, s, fly, moving, time);
            }
        }

        // glowing red eyes
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d eye = v(0.152 * s, 0.6, 0.63);
            RobotDraw.decal(eye, Z, Y, RobotDraw.circle(0, 0, 0.05, 14), 0, RING);
            RobotDraw.decal(eye.add(0.004 * s, 0, 0), Z, Y, RobotDraw.circle(0, 0, 0.034, 14), 0, EYE_RED);
            RobotDraw.decal(eye.add(0.008 * s, 0, 0), Z, Y, RobotDraw.circle(0, 0, 0.012, 10), 0, BLACK);
        }
        RobotDraw.tint(1, 1, 1);

        // long thin wings beating, out of the open elytra
        if (fly > 0.05) {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            double beat = Math.toRadians(25 + 30 * Math.sin(time * 45));
            for (int s = -1; s <= 1; s += 2) {
                wing(s, beat, (float) (0.42 * fly));
            }
            GL11.glDepthMask(true);
            GL11.glDisable(GL11.GL_BLEND);
        }
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

    /**
     * The great horn, a cannon: blocky segments rising forward from the head, a shaft, then a flat blade forking at its
     * top (a long front prong, a short back one), with a black hexagonal hole and a red three dot mark.
     */
    private static void greatHorn() {
        double th = Math.toRadians(28);
        Vec3d d = v(0, Math.cos(th), Math.sin(th)), e = v(0, -Math.sin(th), Math.cos(th));
        Vec3d s0 = v(0, 0.66, 0.66);
        double[][] segments = { { 0, 0.16, 0.22, 0.18, 0 }, { 0.16, 0.3, 0.18, 0.15, 0.02 }, { 0.3, 0.44, 0.15, 0.13, -0.02 },
                { 0.44, 0.62, 0.1, 0.09, 0 } };
        for (double[] g : segments) {
            double half = (g[1] - g[0]) / 2, dep = g[2] / 2;
            RobotDraw.plate(s0.add(d.multiply((g[0] + g[1]) / 2)).add(e.multiply(g[4])), d, e,
                    new double[][] { { -half, -dep }, { half, -dep }, { half, dep }, { -half, dep } }, g[3], WHITE);
        }
        // the tip lies across (its plane holds the horn and x): its marks are on its front face only (d x X points back)
        final int FRONT = -1;
        RobotDraw.plate(s0, d, X, new double[][] { { 0.6, -0.05 }, { 0.66, -0.1 }, { 0.96, -0.14 }, { 0.98, 0 }, { 1.0, 0.14 },
                { 0.66, 0.09 }, { 0.6, 0.05 } }, 0.06, WHITE);
        RobotDraw.plate(s0, d, X, new double[][] { { 0.93, -0.14 }, { 1.14, -0.27 }, { 1.0, -0.05 } }, 0.05, WHITE);
        RobotDraw.plate(s0, d, X, new double[][] { { 0.97, 0.05 }, { 1.38, 0.14 }, { 1.33, 0.2 }, { 0.99, 0.14 } }, 0.05, WHITE);
        RobotDraw.decal(s0, d, X, new double[][] { { 0.93, 0 }, { 0.885, 0.045 }, { 0.795, 0.045 }, { 0.75, 0 },
                { 0.795, -0.045 }, { 0.885, -0.045 } }, 0.032, BLACK, FRONT);
        RobotDraw.decal(s0, d, X, RobotDraw.circle(0.67, 0, 0.046, 16), 0.032, LINE, FRONT);
        RobotDraw.decal(s0, d, X, RobotDraw.circle(0.67, 0, 0.04, 16), 0.034, WHITE, FRONT);
        for (int k = 0; k < 3; ++k) {
            double a = Math.toRadians(90 + 120 * k);
            RobotDraw.decal(s0, d, X, RobotDraw.circle(0.67 + 0.018 * Math.sin(a), 0.018 * Math.cos(a), 0.012, 8), 0.036, RED, FRONT);
        }
    }

    /**
     * A leg (0: front, 1: middle, 2: hind; s: side): a thick femur up to the knee, a thinner tibia down to the ground,
     * thorns along them, three claws. Flying, the legs hang under the body; walking, the feet swing.
     */
    private static void leg(int i, int s, double fly, double moving, double time) {
        double[][] l = LEGS[i];
        Vec3d c = v(l[0][0] * s, l[0][1], l[0][2]), k = v(l[1][0] * s, l[1][1], l[1][2]), f = v(l[2][0] * s, l[2][1], l[2][2]);
        double swing = 0.07 * Math.sin(time * 9 + i * 2.1 + (s > 0 ? Math.PI : 0)) * moving * (1 - fly);
        f = f.add(0, 0, swing);
        if (fly > 0) {
            k = k.add(v(-0.1 * s, 0.04, 0).multiply(fly));
            f = lerp(f, v(k.x + 0.1 * s, k.y - 0.5, k.z + 0.08), fly);
        }
        RobotDraw.tube(new Vec3d[] { c, k }, new double[] { 0.052, 0.04 }, WHITE);
        RobotDraw.sphere(k, 0.04, WHITE);
        RobotDraw.tube(new Vec3d[] { k, f }, new double[] { 0.036, 0.022 }, WHITE);
        Vec3d out = v(s, 0.6, 0).normalize();
        Vec3d p = lerp(c, k, 0.55);
        RobotDraw.cone(p, p.add(out.multiply(0.07)), 0.018, SHADE);
        for (double t : new double[] { 0.25, 0.5, 0.75 }) {
            p = lerp(k, f, t);
            RobotDraw.cone(p, p.add(out.multiply(0.075)).add(f.subtract(k).multiply(0.04)), 0.016, SHADE);
        }
        Vec3d dir = v(f.x - k.x, 0, f.z - k.z);
        dir = dir.lengthSquared() < 1e-9 ? X.multiply(s) : dir.normalize();
        Vec3d side = Y.crossProduct(dir);
        for (int j = -1; j <= 1; ++j) {
            Vec3d tip = f.add(dir.multiply(0.1)).add(side.multiply(0.05 * j)).add(0, fly > 0.5 ? -0.06 : -0.03, 0);
            RobotDraw.tube(new Vec3d[] { f, tip }, new double[] { 0.016, 0.004 }, SHADE);
        }
    }

    /**
     * The point of an ellipsoid (center c, radii) at z, at an angle around its long axis from its top (side: on +x or
     * -x), and its normal there.
     */
    private static Vec3d[] onEllipsoid(Vec3d c, double rx, double ry, double rz, double z, double alpha, int side) {
        double k = Math.sqrt(Math.max(0, 1 - Math.pow((z - c.z) / rz, 2)));
        Vec3d p = v(c.x + side * rx * k * Math.sin(alpha), c.y + ry * k * Math.cos(alpha), z);
        Vec3d n = v((p.x - c.x) / (rx * rx), (p.y - c.y) / (ry * ry), (p.z - c.z) / (rz * rz)).normalize();
        return new Vec3d[] { p, n };
    }

    /**
     * The spikes of an elytron (side s), cones: one line along the seam between the elytra, one along its junction
     * with the body.
     */
    private static void elytraSpikes(int s) {
        for (int i = 0; i < 7; ++i) {
            Vec3d[] pn = onEllipsoid(EC, ERX, ERY, ERZ, -0.05 - i * 0.105, Math.toRadians(18), s);
            Vec3d dir = pn[1].add(0, 0.3, -0.25).normalize();
            RobotDraw.cone(pn[0].subtract(pn[1].multiply(0.015)), pn[0].add(dir.multiply(0.16 - 0.007 * i)), 0.042, WHITE);
        }
        for (int i = 0; i < 8; ++i) {
            Vec3d[] pn = onEllipsoid(EC, ERX, ERY, ERZ, 0.18 - i * 0.12, Math.toRadians(104), s);
            Vec3d dir = pn[1].add(0, -0.35, -0.25).normalize();
            RobotDraw.cone(pn[0].subtract(pn[1].multiply(0.015)), pn[0].add(dir.multiply(0.14)), 0.036, SHADE);
        }
    }

    /** A long thin membranous wing from under the elytra, raised by the beat. */
    private static void wing(int s, double beat, float alpha) {
        Vec3d root = v(0.12 * s, 0.74, 0.15);
        double c = Math.cos(beat), sn = Math.sin(beat);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glColor4f(0.92f, 0.9f, 1.0f, alpha);
        GL11.glVertex3d(root.x, root.y, root.z);
        int n = 16;
        for (int k = 0; k <= n; ++k) {
            double a = Math.PI * 2 * k / n;
            double along = 0.6 + 0.6 * Math.cos(a), across = 0.18 * Math.sin(a);
            double lx = along * 0.88 * s, lz = -along * 0.42 + across;
            Vec3d p = root.add(lx * c, Math.abs(lx) * sn, lz);
            GL11.glColor4f(0.92f, 0.9f, 1.0f, k % 2 == 0 ? alpha : alpha * 0.85f);
            GL11.glVertex3d(p.x, p.y, p.z);
        }
        GL11.glEnd();
    }

}
