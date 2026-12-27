package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWings;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The first version of the wings (2026-11-21), replaced by WingsRender on 2026-11-22 and kept aside: re-enabled by
 * registering it instead of WingsRender in DMClient.
 * <p>
 * Draws the wings of a Dark Matter player (client only): angelic wings of white feathers on his back, one to three
 * pairs (2, 4 then 6 wings with Dark Wings' experience), following his body and glowing softly. Each wing has an
 * arched bone carrying primaries, secondaries, tertials and coverts.
 * <p>
 * They breathe at rest, beat in the air, beat forward (Glittering Gale), slash (Wing Strike: the main right wing cuts
 * like a blade), unfold when deployed, curl around the sphere being formed. For Wing Lance the main wings themselves
 * stretch into the line that strikes; for Sunlight Prism they spread like mirrors and the sunlight leaves from their
 * feathers, keeping their shape as it widens.
 */
public class WingsRenderV1 extends LegacyEntityRender<EntityWings> {

    private static final Vec3d UP = new Vec3d(0, 1, 0);

    /** A pair of wings: height of its root, size, elevation (degrees, raising), depth behind the back, beat phase. */
    private record Pair(double rootY, double size, double elevation, double back, double phase) {}

    /** The main pair, then the second (from 33 %) and the third (from 67 %), each lower, smaller and further back. */
    private static final Pair[] PAIRS = {
            new Pair(1.38, 1.0, 20, 0.18, 0),
            new Pair(1.2, 0.82, -10, 0.25, 0.7),
            new Pair(1.02, 0.66, -40, 0.32, 1.4)
    };

    /** The bone of a wing in its plane (x outward, y up), for a size of 1: shoulder, elbow, wrist, tip. */
    private static final double[][] BONE = { { 0, 0 }, { 0.36, 0.2 }, { 0.78, 0.36 }, { 1.3, 0.16 } };

    /** Length of the sunlight rays. */
    private static final double RAY_LENGTH = 14;

    /** Where the feathers turn when the wing becomes a blade (radians, in the wing plane), and the trail's alphas. */
    private static final double BLADE_ANGLE = Math.toRadians(-12);
    private static final float[] TRAIL = { 0.35f, 0.22f, 0.12f };

    public WingsRenderV1(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    private static double bump(double x) {
        return x <= 0 || x >= 1 ? 0 : Math.sin(Math.PI * x);
    }

    /** The opening of a wing being deployed, t seconds after the start of its unfolding. */
    private static double deploy(double t) {
        return t <= 0 ? 0.15 : t < 0.5 ? 0.15 + 0.85 * Math.sin(Math.PI / 2 * t / 0.5) : 1;
    }

    /**
     * The main right wing striking (Wing Strike), t seconds after the strike: {sweep, flap (degrees), blade (0 to 1)},
     * null at rest. A wind-up (raised and drawn back), a very fast cut down across the front with the feathers closing
     * into a blade, then back to rest.
     */
    private static double[] strikePose(double t) {
        double windup = 0.08, cut = 0.2, end = 0.45;
        if (t < 0 || t >= end) {
            return null;
        }
        if (t < windup) {
            double e = (t / windup) * (t / windup);
            return new double[] { -25 * e, 35 * e, 0.6 * e };
        }
        if (t < cut) {
            double e = 1 - Math.pow(1 - (t - windup) / (cut - windup), 3);
            return new double[] { -25 + 140 * e, 35 - 95 * e, 0.6 + 0.4 * e };
        }
        double u = (t - cut) / (end - cut), e = u * u * (3 - 2 * u);
        return new double[] { 115 * (1 - e), -60 * (1 - e), 1 - e };
    }

    /** The extension of the wings of Wing Lance (0 to 1), t seconds after the strike. */
    private static double lanceExtension(double t) {
        if (t < 0 || t > 0.6) {
            return 0;
        }
        return t < 0.12 ? t / 0.12 : t < 0.38 ? 1 : 1 - (t - 0.38) / 0.22;
    }

    private static double[] lerp(double[] a, double[] b, double u) {
        return new double[] { a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u };
    }

    /** The point at u (0 to 1) along the whole bone. */
    private static double[] alongBone(double u) {
        double v = u * 3;
        int seg = Math.min(2, (int) v);
        return lerp(BONE[seg], BONE[seg + 1], v - seg);
    }

    /** A wing being drawn: maps the points of its plane to the player's space. */
    private record Frame(Vec3d root, Vec3d side, Vec3d f, int s, double size, double open, double elev, double sweep) {

        Vec3d at(double x, double y) {
            Vec3d v = side.multiply(x * size * open).add(UP.multiply(y * size)).subtract(f.multiply(0.18 * x * size));
            v = MatterDraw.rotate(v, f, -s * elev); // raising
            v = MatterDraw.rotate(v, UP, s * sweep); // forward
            return root.add(v);
        }

    }

    @Override
    public void doRender(EntityWings e, double x, double y, double z, float yaw, float partialTicks) {
        PlayerEntity player = e.player;
        if (player == null) {
            return;
        }
        DarkMatterData data = DarkMatterData.get(player);
        if (!data.wings) {
            return;
        }
        double time = GameTimer.getTime();
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean firstPerson = player == mc.player && mc.options.getPerspective().isFirstPerson();

        MatterDraw.beginSoft();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d pos = e.getLerpedPos(partialTicks), pp = player.getLerpedPos(partialTicks);
        GL11.glTranslated(pp.x - pos.x, pp.y - pos.y, pp.z - pos.z);
        Vector3f cam = MatterDraw.camera();

        double bodyYaw = Math.toRadians(MathHelper.lerpAngleDegrees(partialTicks, player.prevBodyYaw, player.bodyYaw));
        Vec3d f = new Vec3d(-Math.sin(bodyYaw), 0, Math.cos(bodyYaw));
        Vec3d r = new Vec3d(-Math.cos(bodyYaw), 0, -Math.sin(bodyYaw));

        int pairs = Math.max(1, Math.min(3, data.pairs));
        boolean air = !player.isOnGround();
        double t = time - e.actionStart;
        double lance = e.action == DMEffects.ACTION_LANCE && e.lanceTo != null ? lanceExtension(t) : 0;
        double rootShift = player.isInSneakingPose() ? -0.28 : 0;
        float alpha = firstPerson ? 0.5f : 0.95f;
        List<Vec3d> rays = data.prism ? new ArrayList<>() : null;
        List<Vec3d> glows = new ArrayList<>();

        RenderUtils.loadTexture(MatterDraw.FEATHER_V1);
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < pairs; ++k) {
            Pair pair = PAIRS[k];
            double flap = air ? 22 * Math.sin(time * 8 + pair.phase) : 5 * Math.sin(time * 2 + pair.phase);
            double sweep = 0, open = 1;
            switch (e.action) {
                case DMEffects.ACTION_GALE -> {
                    sweep = 55 * bump(t / 0.5);
                    flap += 30 * bump(t / 0.5);
                }
                case DMEffects.ACTION_FLAP -> flap -= 40 * bump((t - 0.04 * k) / 0.3);
                case DMEffects.ACTION_DEPLOY -> open = deploy(t - 0.12 * k);
                default -> {}
            }
            if (data.sphere && k == 0) {
                sweep = Math.max(sweep, 55);
            }
            if (data.prism) {
                sweep = Math.max(sweep, 30);
                flap = 3 * Math.sin(time * 1.5 + pair.phase);
            }
            Vec3d base = UP.multiply(pair.rootY + rootShift).subtract(f.multiply(pair.back));
            for (int s = -1; s <= 1; s += 2) {
                Vec3d root = base.add(r.multiply(0.1 * s));
                if (k == 0 && lance > 0) {
                    lanceWing(s, root, e.lanceTo.subtract(pp), r, lance, cam, alpha, glows);
                    continue;
                }
                double[] pose = e.action == DMEffects.ACTION_STRIKE && k == 0 && s == 1 ? strikePose(t) : null;
                if (pose != null) {
                    // The main right wing cuts like a blade, leaving a trail while it slashes
                    for (int g = TRAIL.length; g >= 1; --g) {
                        double[] past = t >= 0.08 && t < 0.28 ? strikePose(t - 0.025 * g) : null;
                        if (past != null) {
                            wing(strikeFrame(root, r, f, s, pair, open, flap, sweep, past), alpha * TRAIL[g - 1],
                                    past[2], null, null);
                        }
                    }
                    wing(strikeFrame(root, r, f, s, pair, open, flap, sweep, pose), firstPerson ? 0.85f : alpha,
                            pose[2], rays, glows);
                    continue;
                }
                Frame w = new Frame(root, r.multiply(s), f, s, pair.size, open, Math.toRadians(pair.elevation + flap),
                        Math.toRadians(sweep));
                wing(w, alpha, 0, rays, glows);
            }
        }
        GL11.glEnd();

        MatterDraw.additive(true);
        // The soft light of the wings
        for (Vec3d g : glows) {
            MatterDraw.billboard(MatterDraw.GLOW, cam, g, 1.0, 0, 1, 1, 1, firstPerson ? 0.08f : 0.18f);
        }
        if (rays != null) {
            sunlight(rays, player.getRotationVec(partialTicks), time, cam);
        }
        if (data.sphere) {
            if (e.sphereSince == 0) {
                e.sphereSince = time;
            }
            double grow = Math.min(1, (time - e.sphereSince) / 0.8);
            Vec3d look = player.getRotationVec(partialTicks);
            Vec3d c = new Vec3d(0, player.getStandingEyeHeight(), 0).add(look.multiply(1.5))
                    .add(0, firstPerson ? -0.45 : -0.25, 0);
            sphere(c, 0.15 + 0.4 * grow, time, cam);
        } else {
            e.sphereSince = 0;
        }
        MatterDraw.additive(false);
        GL11.glPopMatrix();
        MatterDraw.end();
    }

    /** The frame of the main right wing in a pose of Wing Strike. */
    private static Frame strikeFrame(Vec3d root, Vec3d r, Vec3d f, int s, Pair pair, double open, double flap,
                                     double sweep, double[] pose) {
        return new Frame(root, r.multiply(s), f, s, pair.size, open * (1 + 0.15 * pose[2]),
                Math.toRadians(pair.elevation + flap + pose[1]), Math.toRadians(sweep + pose[0]));
    }

    /**
     * One wing: its feathers in four layers (inside the GL_QUADS block). blade (0 to 1) closes the feathers along the
     * wing into a blade. rays and glows may be null.
     */
    private static void wing(Frame w, float alpha, double blade, List<Vec3d> rays, List<Vec3d> glows) {
        // Primaries, from the wrist to the tip, fanning out
        for (int i = 0; i <= 8; ++i) {
            double u = i / 8.0;
            double len = 0.72 + 0.42 * Math.sin(Math.PI * Math.min(1, u * 1.1));
            feather(w, lerp(BONE[2], BONE[3], u), Math.toRadians(-95 + 65 * u), len, 0.19, 0.94f, alpha, blade, 0.35,
                    i % 2 == 0 ? rays : null);
        }
        // Secondaries, hanging from the forearm
        for (int i = 0; i <= 7; ++i) {
            double u = i / 7.0;
            feather(w, lerp(BONE[1], BONE[2], u), Math.toRadians(-100 + 5 * u), 0.66 + 0.08 * u, 0.2, 0.95f, alpha,
                    blade, -0.2, i % 2 == 0 ? rays : null);
        }
        // Tertials, near the body
        for (int i = 0; i <= 3; ++i) {
            double u = i / 3.0;
            feather(w, lerp(BONE[0], BONE[1], u), Math.toRadians(-112), 0.42 + 0.22 * u, 0.2, 0.95f, alpha, blade,
                    -0.3, null);
        }
        // Coverts on top, short, along the whole bone
        for (int i = 0; i <= 11; ++i) {
            double u = i / 11.0;
            feather(w, alongBone(u), Math.toRadians(-100 + 40 * Math.max(0, u - 0.6)), 0.3 + 0.14 * u, 0.24, 1.0f,
                    alpha, blade, -0.25, null);
        }
        if (glows != null) {
            glows.add(w.at(BONE[1][0], BONE[1][1] - 0.2));
            glows.add(w.at(BONE[2][0], BONE[2][1] - 0.3));
            glows.add(w.at(1.05, -0.3));
            if (blade > 0.5) { // the edge of the blade shines
                Vec3d edge = w.at(BONE[3][0] + 0.5, BONE[3][1] - 0.15);
                glows.add(edge);
                glows.add(edge);
            }
        }
    }

    /**
     * A feather at the point p of the wing plane, along the angle a (radians, from the outward axis toward up). With
     * blade, it turns along the wing and its length changes by boost (a fraction).
     */
    private static void feather(Frame w, double[] p, double a, double len, double width, float light, float alpha,
                                double blade, double boost, List<Vec3d> rays) {
        if (blade > 0) {
            a += (BLADE_ANGLE - a) * blade;
            len *= 1 + boost * blade;
        }
        double tx = p[0] + Math.cos(a) * len, ty = p[1] + Math.sin(a) * len;
        Vec3d base = w.at(p[0], p[1]), tip = w.at(tx, ty);
        Vec3d across = w.at(p[0] - Math.sin(a) * 0.1, p[1] + Math.cos(a) * 0.1).subtract(base);
        across = across.lengthSquared() < 1e-9 ? UP : across.normalize();
        MatterDraw.featherQuad(base, tip, across, width * w.size(), light, light, 1.0f, alpha);
        if (rays != null) {
            rays.add(base.lerp(tip, 0.6));
        }
    }

    /**
     * A main wing of Wing Lance: stretched from its root to the target (local), it becomes a long line of feathers
     * slightly bowed outward (inside the GL_QUADS block).
     */
    private static void lanceWing(int s, Vec3d root, Vec3d target, Vec3d r, double ext, Vector3f cam, float alpha,
                                  List<Vec3d> glows) {
        Vec3d end = root.add(target.add(r.multiply(0.12 * s)).subtract(root).multiply(ext));
        Vec3d dir = end.subtract(root);
        double len = dir.length();
        if (len < 0.3) {
            return;
        }
        dir = dir.multiply(1 / len);
        Vec3d out = dir.crossProduct(UP);
        out = out.lengthSquared() < 1e-6 ? r : out.normalize();
        if (out.dotProduct(r) * s < 0) {
            out = out.multiply(-1);
        }
        int n = Math.max(6, (int) (len * 1.6));
        for (int i = 0; i < n; ++i) {
            double u0 = i / (double) n, u1 = Math.min(1, (i + 1.8) / n);
            Vec3d a = root.add(dir.multiply(len * u0)).add(out.multiply(0.35 * Math.sin(Math.PI * u0)));
            Vec3d b = root.add(dir.multiply(len * u1)).add(out.multiply(0.35 * Math.sin(Math.PI * u1)));
            Vec3d mid = a.lerp(b, 0.5);
            Vec3d across = b.subtract(a).crossProduct(new Vec3d(cam.x - mid.x, cam.y - mid.y, cam.z - mid.z));
            across = across.lengthSquared() < 1e-12 ? UP : across.normalize();
            MatterDraw.featherQuad(a, b, across, 0.38 * (1 - u0) + 0.08, 1, 1, 1, alpha);
        }
        glows.add(end);
        glows.add(end);
    }

    /** The sunlight reflected by the wings: rays leaving from their feathers, spreading along the look. */
    private static void sunlight(List<Vec3d> rays, Vec3d look, double time, Vector3f cam) {
        Vec3d chest = new Vec3d(0, 1.3, 0);
        RenderUtils.loadTexture(MatterDraw.RAY);
        GL11.glBegin(GL11.GL_QUADS);
        List<Vec3d> dirs = new ArrayList<>(rays.size());
        for (Vec3d p : rays) {
            Vec3d off = p.subtract(chest);
            Vec3d perp = off.subtract(look.multiply(off.dotProduct(look)));
            Vec3d d = look.add(perp.multiply(0.22)).normalize();
            dirs.add(d);
            MatterDraw.bandQuad(cam, p, p.add(d.multiply(RAY_LENGTH)), 0.16, 1.3, 1, 0.96f, 0.82f, 0.22f);
        }
        GL11.glEnd();
        for (int i = 0; i < rays.size(); i += 2) {
            MatterDraw.billboard(MatterDraw.GLOW, cam, rays.get(i), 0.6, 0, 1, 0.97f, 0.85f, 0.4f);
        }
        for (int i = 0; i < rays.size(); i += 3) {
            double f = (time * 0.5 + MatterDraw.hash(i)) % 1.0;
            Vec3d p = rays.get(i).add(dirs.get(i).multiply(f * RAY_LENGTH));
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, p, 0.35, time + i, 1, 0.95f, 0.8f, 0.8f * (float) (1 - f));
        }
    }

    /** The white sphere of Matter Sphere being formed. */
    private static void sphere(Vec3d c, double radius, double time, Vector3f cam) {
        MatterDraw.billboard(MatterDraw.GLOW, cam, c, radius * 4.5, 0, 1, 1, 1, 0.75f);
        MatterDraw.billboard(MatterDraw.GLOW, cam, c, radius * 1.6, 0, 1, 1, 1, 1);
        for (int i = 0; i < 5; ++i) {
            double a = time * 3 + i * Math.PI * 2 / 5;
            Vec3d p = c.add(Math.cos(a) * radius * 1.8, Math.sin(a * 1.3) * radius * 0.8, Math.sin(a) * radius * 1.8);
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, p, 0.22, time * 2 + i, 1, 1, 1, 0.9f);
        }
    }

}
