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
import java.util.Random;

/**
 * The second version of the wings (kept for reference: WingsRender draws the third, line B of POWER_DESIGN.md
 * § 10). Draws the wings of a Dark Matter player (client only), after Kakine Teitoku's: one to three pairs (2, 4 then 6
 * wings with Dark Wings' experience) of long white feathered wings radiating from a core of light between the shoulder
 * blades, the main pair high, the second level, the third low, like a seraph's. Each wing is a rig of three bones and
 * 86 curved feathers in layers (WingRig), shaded from their base to their white tip, with a soft additive halo; they
 * shed feathers that drift down and twinkle, and their tips leave trails of light when they move fast.
 * <p>
 * Their animation (WingState) follows the player: spread and breathing at rest, swept back while walking, tucked when
 * sneaking or swimming, raised when falling, beating in flight, gliding when flying fast, banking in turns; and the
 * skills: they burst out of the core when deployed, beat down for the double jump, draw back then beat forward for
 * Glittering Gale, the main right wing closes into a blade that cuts for Wing Strike (with its ghosts), the main pair
 * stretches into two feathered lances for Wing Lance, cradles the sphere being formed, spreads like mirrors for Sunlight
 * Prism (the sunlight leaving from the feathers), and they close into a shower of feathers when folded away.
 * <p>
 * Everything is computed in a space translated to the player's feet with the world's axes (the body yaw and the
 * swimming / elytra pose are in WingRig.Space). Previewed by tools/darkmatter/wings_preview.py.
 */
public class WingsRenderV2 extends LegacyEntityRender<EntityWings> {

    private static final Vec3d UP = new Vec3d(0, 1, 0);

    /** Length of the sunlight rays. */
    private static final double RAY_LENGTH = 14;
    /** The ghosts of Wing Strike's blade: delay between them (seconds), and their alpha. */
    private static final double GHOST_DELAY = 0.025;
    private static final float[] GHOSTS = { 0.35f, 0.22f, 0.12f };
    /** A feather's base is shaded (under the feathers over it); its tip is white. */
    private static final float BASE_R = 0.78f, BASE_G = 0.82f, BASE_B = 0.92f;
    /** Where the light comes from: the wings are shaded by the side they show. */
    private static final double LX, LY, LZ;

    static {
        double l = Math.sqrt(0.3 * 0.3 + 1 + 0.4 * 0.4);
        LX = 0.3 / l;
        LY = 1 / l;
        LZ = 0.4 / l;
    }

    /** The feathers that shed (flight feathers), and those whose light the prism sends (every other one). */
    private static final int[] SHEDDING, MIRRORS;

    static {
        List<Integer> s = new ArrayList<>(), m = new ArrayList<>();
        for (int i = 0; i < WingRig.N; ++i) {
            if (WingRig.F_SHED[i]) {
                s.add(i);
                if (WingRig.F_LAYER[i] == 0 && i % 2 == 0) {
                    m.add(i);
                }
            }
        }
        SHEDDING = s.stream().mapToInt(Integer::intValue).toArray();
        MIRRORS = m.stream().mapToInt(Integer::intValue).toArray();
    }

    private final WingRig.Space space = new WingRig.Space();
    /** The 6 wings, then the 3 ghosts of the blade. */
    private final WingRig.Wing[] wings = new WingRig.Wing[9];
    private final WingState.Pose[] wingPose = new WingState.Pose[9];
    private final boolean[] drawn = new boolean[6];
    private final double[] dist = new double[6];
    private final int[] order = new int[6];
    /** How much each wing fades because it is near the camera (1: not at all). */
    private final float[] near = new float[9];
    private final WingState.Pose[] ghostPoses = { new WingState.Pose(), new WingState.Pose(), new WingState.Pose() };
    private final WingState.Inputs in = new WingState.Inputs();
    private final double[] tmp = new double[3];

    public WingsRenderV2(EntityRendererFactory.Context ctx) {
        super(ctx);
        for (int i = 0; i < wings.length; ++i) {
            wings[i] = new WingRig.Wing();
        }
    }

    @Override
    public void doRender(EntityWings e, double x, double y, double z, float yaw, float partialTicks) {
        PlayerEntity player = e.player;
        if (player == null) {
            return;
        }
        DarkMatterData data = DarkMatterData.get(player);
        boolean vanishing = e.vanishStart >= 0;
        if (!data.wings && !vanishing) {
            return;
        }
        double time = GameTimer.getTime();
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean firstPerson = player == mc.player && mc.options.getPerspective().isFirstPerson();
        WingState st = e.state;
        double dt = st.lastTime < 0 ? 0 : Math.min(0.1, Math.max(0, time - st.lastTime));

        // ---- what the wings see of their player
        double vx = player.getX() - player.prevX, vy = player.getY() - player.prevY, vz = player.getZ() - player.prevZ;
        in.time = time;
        in.onGround = player.isOnGround();
        // the abilities of the other players aren't synced: in the air without falling, with Skyward Wings
        in.flying = player == mc.player ? player.getAbilities().flying :
                data.canFly && !player.isOnGround() && vy > -0.3 && !player.isClimbing();
        in.hspeed = Math.sqrt(vx * vx + vz * vz);
        in.vy = vy;
        in.sneaking = player.isInSneakingPose();
        in.sprinting = player.isSprinting();
        in.swimming = player.isInSwimmingPose() || player.isFallFlying() || player.isSubmergedInWater();
        in.yawRate = MathHelper.wrapDegrees(player.bodyYaw - player.prevBodyYaw) * 20;
        in.limb = player.limbAnimator.getPos(partialTicks) * 0.6662;
        in.pairs = Math.max(1, Math.min(3, data.pairs));
        in.actionTime = time - e.actionStart;
        in.action = in.actionTime < 2 ? e.action : -1;
        in.sphere = data.sphere;
        in.prism = data.prism;
        in.vanishTime = vanishing ? time - e.vanishStart : -1;
        st.update(in);

        // ---- the space: body yaw, swimming and elytra poses (as PlayerEntityRenderer#setupTransforms)
        float bodyYaw = MathHelper.lerpAngleDegrees(partialTicks, player.prevBodyYaw, player.bodyYaw);
        float headPitch = player.getPitch(partialTicks), leaning = player.getLeaningPitch(partialTicks);
        double pitch = 0, dy = 0, dz = 0;
        if (player.isFallFlying()) {
            float ft = player.getFallFlyingTicks() + partialTicks;
            pitch = -MathHelper.clamp(ft * ft / 100, 0, 1) * (-90 - headPitch);
        } else if (leaning > 0) {
            pitch = -MathHelper.lerp(leaning, 0, player.isTouchingWater() ? -90 - headPitch : -90);
            if (player.isInSwimmingPose()) {
                dy = -1;
                dz = -0.3;
            }
        }
        space.set(bodyYaw, pitch, dy, dz);
        double lean = in.sneaking ? 0.5 : 0, drop = in.sneaking ? 0.2 : 0;

        MatterDraw.beginSoft();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d pos = e.getLerpedPos(partialTicks), pp = player.getLerpedPos(partialTicks);
        GL11.glTranslated(pp.x - pos.x, pp.y - pos.y, pp.z - pos.z);
        Vector3f cam = MatterDraw.camera();

        // ---- the wings
        int pairs = in.pairs;
        double lance = e.action == DMEffects.ACTION_LANCE && e.lanceTo != null ? WingState.lanceExtension(in.actionTime) : 0;
        int count = 0;
        double glowMax = 0;
        for (int k = 0; k < 3; ++k) {
            for (int si = 0; si < 2; ++si) {
                int i = 2 * k + si;
                WingState.Pose P = st.poses[k][si];
                drawn[i] = k < pairs && P.alpha > 0.01 && P.scale > 0.01;
                if (!drawn[i]) {
                    st.trails[k][si].clear();
                    continue;
                }
                WingRig.compute(k, si == 0 ? 1 : -1, P, lean, drop, space, time, wings[i]);
                wingPose[i] = P;
                glowMax = Math.max(glowMax, P.glow * P.alpha);
                if (k == 0 && lance > 0) {
                    drawn[i] = false; // it becomes a lance
                    st.trails[k][si].clear();
                    continue;
                }
                int tip = WingRig.TIP_FEATHER * WingRig.STRIDE + 6;
                double[] f = wings[i].f;
                st.trails[k][si].push(time, f[tip], f[tip + 1], f[tip + 2]);
                double[] c = wings[i].root, o = wings[i].o;
                double s = wings[i].size * 0.9;
                double cx = c[0] + o[0] * s - cam.x, cy = c[1] + o[1] * s - cam.y, cz = c[2] + o[2] * s - cam.z;
                dist[count] = cx * cx + cy * cy + cz * cz;
                order[count++] = i;
            }
        }
        // the farthest first
        for (int a = 1; a < count; ++a) {
            int oi = order[a];
            double d = dist[a];
            int b = a - 1;
            while (b >= 0 && dist[b] < d) {
                order[b + 1] = order[b];
                dist[b + 1] = dist[b];
                --b;
            }
            order[b + 1] = oi;
            dist[b + 1] = d;
        }
        // the ghosts of the blade, trailing it while it cuts
        int ghosts = 0;
        if (e.action == DMEffects.ACTION_STRIKE && drawn[1] && in.actionTime >= 0.08 && in.actionTime < 0.28) {
            for (int g = 0; g < GHOSTS.length; ++g) {
                double past = in.actionTime - GHOST_DELAY * (g + 1);
                if (WingState.strikePose(past) == null) {
                    continue;
                }
                WingState.Pose gp = ghostPoses[g];
                st.pose(in, 0, 1, past, gp);
                gp.alpha *= GHOSTS[g];
                WingRig.compute(0, -1, gp, lean, drop, space, time, wings[6 + ghosts]);
                wingPose[6 + ghosts] = gp;
                ++ghosts;
            }
        }

        st.stepSheds(dt);
        spawnSheds(e, st, pp, vx * 20, vy * 20, vz * 20, dt, vanishing);

        float alpha = firstPerson ? 0.55f : 0.95f;
        List<Vec3d> flashes = new ArrayList<>();
        // a wing near the camera fades (seen from behind in third person, a player passing by): it doesn't hide the view
        for (int q = 0; q < count; ++q) {
            near[order[q]] = (float) (0.35 + 0.65 * WingState.clamp01((Math.sqrt(dist[q]) - 0.8) / 1.7));
        }
        for (int g = ghosts - 1; g >= 0; --g) {
            drawWing(wings[6 + g], wingPose[6 + g], alpha * near[1], cam);
        }
        for (int q = 0; q < count; ++q) {
            drawWing(wings[order[q]], wingPose[order[q]], alpha * near[order[q]], cam);
        }
        RenderUtils.loadTexture(MatterDraw.FEATHER);
        GL11.glBegin(GL11.GL_QUADS);
        if (lance > 0) {
            Vec3d to = e.lanceTo.subtract(pp);
            Vec3d left = new Vec3d(space.m[0], space.m[3], space.m[6]);
            for (int si = 0; si < 2; ++si) {
                if (st.poses[0][si].alpha > 0.01) {
                    double[] r = wings[si].root;
                    lanceWing(si == 0 ? 1 : -1, new Vec3d(r[0], r[1], r[2]), to, left, lance, cam, alpha, flashes);
                }
            }
        }
        drawSheds(st, pp, cam, firstPerson ? 0.6f : 1);
        GL11.glEnd();

        // ---- light (additive)
        MatterDraw.additive(true);
        float glowMul = firstPerson ? 0.5f : 1;
        RenderUtils.loadTexture(MatterDraw.FEATHER_GLOW);
        GL11.glBegin(GL11.GL_QUADS);
        for (int q = 0; q < count; ++q) {
            glowWing(wings[order[q]], wingPose[order[q]], 0.08f * glowMul * near[order[q]]);
        }
        GL11.glEnd();

        RenderUtils.loadTexture(MatterDraw.GLOW);
        GL11.glBegin(GL11.GL_QUADS);
        if (!firstPerson) {
            for (int q = 0; q < count; ++q) {
                WingRig.Wing w = wings[order[q]];
                WingState.Pose P = wingPose[order[q]];
                float a = (float) (0.1 * P.glow * P.alpha);
                for (int j = 1; j <= 2; ++j) {
                    quadBillboard(cam, w.joints[3 * j], w.joints[3 * j + 1], w.joints[3 * j + 2], 0.9 * w.size, 0, a);
                }
            }
            // the core of light between the shoulder blades
            double[] core = core(lean, drop);
            if (glowMax > 0.01) {
                quadBillboard(cam, core[0], core[1], core[2], 0.7, 0, (float) (0.85 * Math.min(1, glowMax)));
                quadBillboard(cam, core[0], core[1], core[2], 2.0, 0, (float) (0.14 * glowMax));
            }
            // the burst of light of the deployment, the last flash of the folding away
            if (e.action == DMEffects.ACTION_DEPLOY && in.actionTime < 0.5) {
                double u = in.actionTime / 0.5;
                quadBillboard(cam, core[0], core[1], core[2], 0.6 + 3.4 * (1 - WingState.smooth(u)), 0, (float) (1 - u));
            }
            if (vanishing) {
                double u = in.vanishTime / WingState.VANISH_TIME;
                float a = (float) Math.max(0, 1 - Math.abs(u - 0.8) / 0.2) * 0.8f;
                quadBillboard(cam, core[0], core[1], core[2], 1.8, 0, a);
            }
        }
        for (Vec3d f : flashes) {
            quadBillboard(cam, f.x, f.y, f.z, 1.5, 0, 0.8f);
        }
        // the edge of the blade shines
        if (drawn[1] && wingPose[1].blade > 0.3) {
            WingRig.Wing w = wings[1];
            int tip = WingRig.TIP_FEATHER * WingRig.STRIDE + 6;
            Vec3d a = new Vec3d(w.joints[3], w.joints[4], w.joints[5]);
            Vec3d b = new Vec3d(w.f[tip], w.f[tip + 1], w.f[tip + 2]);
            MatterDraw.bandQuad(cam, a, b, 0.3, 0.08, 1, 1, 1, (float) (0.6 * wingPose[1].blade) * glowMul);
        }
        GL11.glEnd();

        rings(e, in, cam, firstPerson, vanishing, lean, drop);
        trails(st, cam, glowMul);
        glints(st, pp, cam, glowMul);

        if (data.prism) {
            List<Vec3d> rays = new ArrayList<>();
            for (int q = 0; q < count; ++q) {
                double[] f = wings[order[q]].f;
                for (int i : MIRRORS) {
                    int b = i * WingRig.STRIDE + 3;
                    rays.add(new Vec3d(f[b], f[b + 1], f[b + 2]));
                }
            }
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

    /** The core of light between the shoulder blades, in the drawing space. */
    private double[] core(double lean, double drop) {
        double c = Math.cos(lean), s = Math.sin(lean), ly = -0.22, lz = -0.2;
        space.point(0, WingRig.NECK_Y - drop + ly * c - lz * s, ly * s + lz * c, tmp, 0);
        return new double[] { tmp[0], tmp[1], tmp[2] };
    }

    // ---- feathers

    private static void color(float li, double along, float a) {
        float k = (float) along;
        GL11.glColor4f(li * (BASE_R + (1 - BASE_R) * k), li * (BASE_G + (1 - BASE_G) * k), li * (BASE_B + (1 - BASE_B) * k), a);
    }

    private static void vertex(double x, double y, double z, double u, double v) {
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(x, y, z);
    }

    /**
     * A wing: its feathers, the layers in the order seen from the camera (on the back side, the coverts over the flight
     * feathers), each feather a curved strip of two quads, shaded from its base to its tip, the wing a little darker on
     * the side turned away from the light; then the cover of its leading edge over them.
     */
    private static void drawWing(WingRig.Wing w, WingState.Pose P, float alpha, Vector3f cam) {
        double[] f = w.f, n = w.n, r = w.root;
        float a = (float) (alpha * P.alpha);
        if (a <= 0.004) {
            return;
        }
        double shade = 0.86 + 0.14 * Math.abs(n[0] * LX + n[1] * LY + n[2] * LZ);
        boolean backSeen = (cam.x - r[0]) * n[0] + (cam.y - r[1]) * n[1] + (cam.z - r[2]) * n[2] > 0;
        RenderUtils.loadTexture(MatterDraw.FEATHER);
        GL11.glBegin(GL11.GL_QUADS);
        int count = WingRig.N;
        for (int q = 0; q < count; ++q) {
            int i = backSeen ? q : count - 1 - q;
            float li = (float) (WingRig.LAYER_LIGHT[WingRig.F_LAYER[i]] * shade);
            int b = i * WingRig.STRIDE;
            double hw = f[b + 18] / 2;
            for (int j = 0; j < 2; ++j) {
                int p0 = b + 3 * j, p1 = p0 + 3, a0 = b + 9 + 3 * j, a1 = a0 + 3;
                double v0 = 0.5 * j, v1 = v0 + 0.5;
                color(li, v0, a);
                vertex(f[p0] - f[a0] * hw, f[p0 + 1] - f[a0 + 1] * hw, f[p0 + 2] - f[a0 + 2] * hw, 0, v0);
                vertex(f[p0] + f[a0] * hw, f[p0 + 1] + f[a0 + 1] * hw, f[p0 + 2] + f[a0 + 2] * hw, 1, v0);
                color(li, v1, a);
                vertex(f[p1] + f[a1] * hw, f[p1 + 1] + f[a1 + 1] * hw, f[p1 + 2] + f[a1 + 2] * hw, 1, v1);
                vertex(f[p1] - f[a1] * hw, f[p1 + 1] - f[a1 + 1] * hw, f[p1 + 2] - f[a1 + 2] * hw, 0, v1);
            }
        }
        GL11.glEnd();
        // the cover of the leading edge: a clean edge instead of the points of the feathers' bases
        RenderUtils.loadTexture(MatterDraw.WING_EDGE);
        GL11.glBegin(GL11.GL_QUADS);
        float li = (float) shade;
        GL11.glColor4f(li, li, li, a);
        double[] c = w.cover;
        for (int i = 0; i < WingRig.COVER_POINTS - 1; ++i) {
            int o0 = i * WingRig.COVER_STRIDE, o1 = o0 + WingRig.COVER_STRIDE;
            double s0 = c[o0 + 6], s1 = c[o1 + 6];
            vertex(c[o0], c[o0 + 1], c[o0 + 2], s0, 0);
            vertex(c[o1], c[o1 + 1], c[o1 + 2], s1, 0);
            vertex(c[o1 + 3], c[o1 + 4], c[o1 + 5], s1, 1);
            vertex(c[o0 + 3], c[o0 + 4], c[o0 + 5], s0, 1);
        }
        GL11.glEnd();
    }

    /** The halo of a wing's flight feathers and greater coverts (inside a GL_QUADS block of the halo texture). */
    private static void glowWing(WingRig.Wing w, WingState.Pose P, float alpha) {
        float a = (float) (alpha * P.alpha * P.glow);
        if (a <= 0.002) {
            return;
        }
        GL11.glColor4f(1, 1, 1, a);
        double[] f = w.f;
        for (int i = 0; i < WingRig.N; ++i) {
            if (!WingRig.F_GLOW[i]) {
                continue;
            }
            int b = i * WingRig.STRIDE;
            double hw = f[b + 18] * 0.85;
            // its spine, the tip pushed 8 % further
            double x0 = f[b], y0 = f[b + 1], z0 = f[b + 2];
            double x1 = f[b + 3], y1 = f[b + 4], z1 = f[b + 5];
            double x2 = x0 + (f[b + 6] - x0) * 1.08, y2 = y0 + (f[b + 7] - y0) * 1.08, z2 = z0 + (f[b + 8] - z0) * 1.08;
            int a0 = b + 9, a1 = b + 12, a2 = b + 15;
            vertex(x0 - f[a0] * hw, y0 - f[a0 + 1] * hw, z0 - f[a0 + 2] * hw, 0, 0);
            vertex(x0 + f[a0] * hw, y0 + f[a0 + 1] * hw, z0 + f[a0 + 2] * hw, 1, 0);
            vertex(x1 + f[a1] * hw, y1 + f[a1 + 1] * hw, z1 + f[a1 + 2] * hw, 1, 0.5);
            vertex(x1 - f[a1] * hw, y1 - f[a1 + 1] * hw, z1 - f[a1 + 2] * hw, 0, 0.5);
            vertex(x1 - f[a1] * hw, y1 - f[a1 + 1] * hw, z1 - f[a1 + 2] * hw, 0, 0.5);
            vertex(x1 + f[a1] * hw, y1 + f[a1 + 1] * hw, z1 + f[a1 + 2] * hw, 1, 0.5);
            vertex(x2 + f[a2] * hw, y2 + f[a2 + 1] * hw, z2 + f[a2 + 2] * hw, 1, 1);
            vertex(x2 - f[a2] * hw, y2 - f[a2 + 1] * hw, z2 - f[a2 + 2] * hw, 0, 1);
        }
    }

    /** A square facing the camera (inside a GL_QUADS block), turned by rot radians. */
    private static void quadBillboard(Vector3f cam, double px, double py, double pz, double size, double rot, float a) {
        if (a <= 0.002 || size <= 0) {
            return;
        }
        double vx = cam.x - px, vy = cam.y - py, vz = cam.z - pz;
        double l = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (l < 1e-6) {
            return;
        }
        vx /= l;
        vy /= l;
        vz /= l;
        // right = view x up (or x when looking straight down), up' = right x view
        double rx, ry, rz;
        if (Math.abs(vy) > 0.95) {
            rx = 0;
            ry = vz;
            rz = -vy;
        } else {
            rx = -vz;
            ry = 0;
            rz = vx;
        }
        double rl = Math.sqrt(rx * rx + ry * ry + rz * rz);
        rx /= rl;
        ry /= rl;
        rz /= rl;
        double ux = ry * vz - rz * vy, uy = rz * vx - rx * vz, uz = rx * vy - ry * vx;
        double c = Math.cos(rot), s = Math.sin(rot), h = size / 2;
        double ax = (rx * c + ux * s) * h, ay = (ry * c + uy * s) * h, az = (rz * c + uz * s) * h;
        double bx = (ux * c - rx * s) * h, by = (uy * c - ry * s) * h, bz = (uz * c - rz * s) * h;
        GL11.glColor4f(1, 1, 1, a);
        vertex(px - ax - bx, py - ay - by, pz - az - bz, 0, 0);
        vertex(px + ax - bx, py + ay - by, pz + az - bz, 1, 0);
        vertex(px + ax + bx, py + ay + by, pz + az + bz, 1, 1);
        vertex(px - ax + bx, py - ay + by, pz - az + bz, 0, 1);
    }

    // ---- shed feathers

    /**
     * Feathers leave the wings now and then (more in flight), and in bursts: when they appear, beat, strike, become
     * lances, or are folded away. Thrown from the flight feathers, they keep a little of the player's speed.
     */
    private void spawnSheds(EntityWings e, WingState st, Vec3d pp, double pvx, double pvy, double pvz, double dt,
                            boolean vanishing) {
        Random r = st.random;
        int n = 0;
        if (dt > 0) {
            double rate = (0.5 + 0.25 * in.pairs) * (1 + (in.flying ? 2.5 : 0) + (in.hspeed > 0.05 ? 0.4 : 0));
            n = r.nextDouble() < rate * dt ? 1 : 0;
        }
        double strength = 1;
        if (in.action >= 0 && e.actionStart != st.burstOf) {
            double t = in.actionTime;
            int burst = switch (in.action) {
                case DMEffects.ACTION_DEPLOY -> t >= 0.05 ? 28 : 0;
                case DMEffects.ACTION_FLAP -> t >= 0.18 ? 12 : 0;
                case DMEffects.ACTION_GALE -> t >= 0.2 ? 18 : 0;
                case DMEffects.ACTION_STRIKE -> t >= 0.12 ? 8 : 0;
                case DMEffects.ACTION_LANCE -> t >= 0.1 ? 10 : 0;
                default -> 0;
            };
            if (burst > 0) {
                st.burstOf = e.actionStart;
                n += burst;
                strength = 2.2;
            }
        }
        if (vanishing) {
            if (!st.vanishBurst) {
                st.vanishBurst = true;
                n += 40;
                strength = 2.2;
            }
        } else {
            st.vanishBurst = false;
        }
        if (n == 0) {
            return;
        }
        int[] live = new int[6];
        int c = 0;
        for (int i = 0; i < 6; ++i) {
            if (drawn[i] || i < 2 && e.action == DMEffects.ACTION_LANCE && wingPose[i] != null && wingPose[i].alpha > 0.01) {
                live[c++] = i;
            }
        }
        if (c == 0) {
            return;
        }
        for (int j = 0; j < n; ++j) {
            WingRig.Wing w = wings[live[r.nextInt(c)]];
            int b = SHEDDING[r.nextInt(SHEDDING.length)] * WingRig.STRIDE;
            double u = r.nextDouble();
            double[] f = w.f;
            double px = f[b + 3] + (f[b + 6] - f[b + 3]) * u;
            double py = f[b + 4] + (f[b + 7] - f[b + 4]) * u;
            double pz = f[b + 5] + (f[b + 8] - f[b + 5]) * u;
            double kn = -0.3 + r.nextDouble() * 0.8, ko = 0.1 + r.nextDouble() * 0.5, ky = -0.1 + r.nextDouble() * 0.5;
            double svx = (w.n[0] * kn + w.o[0] * ko) * strength + pvx * 0.3;
            double svy = (w.n[1] * kn + w.o[1] * ko + ky) * strength + pvy * 0.3;
            double svz = (w.n[2] * kn + w.o[2] * ko) * strength + pvz * 0.3;
            st.shed(pp.x + px, pp.y + py, pp.z + pz, svx, svy, svz);
        }
    }

    /** The shed feathers (inside a GL_QUADS block of the feather texture), turning as they drift. */
    private static void drawSheds(WingState st, Vec3d pp, Vector3f cam, float alphaMul) {
        for (WingState.Shed f : st.sheds) {
            float a = (float) (f.alpha() * 0.9 * alphaMul);
            if (a <= 0.01) {
                continue;
            }
            double px = f.x - pp.x, py = f.y - pp.y, pz = f.z - pp.z;
            double vx = cam.x - px, vy = cam.y - py, vz = cam.z - pz;
            double l = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (l < 1e-6) {
                continue;
            }
            vx /= l;
            vy /= l;
            vz /= l;
            double rx = -vz, rz = vx, rl = Math.sqrt(rx * rx + rz * rz);
            if (rl < 1e-6) {
                rx = 1;
                rz = 0;
                rl = 1;
            }
            rx /= rl;
            rz /= rl;
            // up' = right x view (right has no y)
            double ux = -rz * vy, uy = rz * vx - rx * vz, uz = rx * vy;
            double c = Math.cos(f.rot), s = Math.sin(f.rot);
            double ax = rx * c + ux * s, ay = uy * s, az = rz * c + uz * s;
            // across = axis x view
            double cx = ay * vz - az * vy, cy = az * vx - ax * vz, cz = ax * vy - ay * vx;
            double cl = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (cl < 1e-6) {
                continue;
            }
            double hl = f.size / 2, hw = f.size * 0.15 / cl;
            cx *= hw;
            cy *= hw;
            cz *= hw;
            double bx = px - ax * hl, by = py - ay * hl, bz = pz - az * hl;
            double tx = px + ax * hl, ty = py + ay * hl, tz = pz + az * hl;
            GL11.glColor4f(1, 1, 1, a);
            vertex(bx - cx, by - cy, bz - cz, 0, 0);
            vertex(bx + cx, by + cy, bz + cz, 1, 0);
            vertex(tx + cx, ty + cy, tz + cz, 1, 1);
            vertex(tx - cx, ty - cy, tz - cz, 0, 1);
        }
    }

    /** The twinkles of the shed feathers. */
    private static void glints(WingState st, Vec3d pp, Vector3f cam, float alphaMul) {
        if (st.sheds.isEmpty()) {
            return;
        }
        RenderUtils.loadTexture(MatterDraw.SPARKLE);
        GL11.glBegin(GL11.GL_QUADS);
        for (WingState.Shed f : st.sheds) {
            double tw = Math.sin(f.age * 9 + f.seed);
            if (tw > 0.6) {
                quadBillboard(cam, f.x - pp.x, f.y - pp.y, f.z - pp.z, 0.22, f.age * 3,
                        (float) ((tw - 0.6) / 0.4 * f.alpha()) * alphaMul);
            }
        }
        GL11.glEnd();
    }

    // ---- light effects

    /** The trails of light of the wing tips, when they move fast (a beat, a strike). */
    private void trails(WingState st, Vector3f cam, float alphaMul) {
        for (int k = 0; k < 3; ++k) {
            for (int si = 0; si < 2; ++si) {
                WingState.Trail tr = st.trails[k][si];
                int n = tr.size();
                if (n < 3) {
                    continue;
                }
                double len = 0;
                for (int i = 0; i < n - 1; ++i) {
                    double dx = tr.x(i) - tr.x(i + 1), dy = tr.y(i) - tr.y(i + 1), dz = tr.z(i) - tr.z(i + 1);
                    len += Math.sqrt(dx * dx + dy * dy + dz * dz);
                }
                double span = tr.time(0) - tr.time(n - 1);
                if (span <= 1e-4) {
                    continue;
                }
                float a = (float) (0.4 * WingState.clamp01((len / span - 3) / 6) * st.poses[k][si].alpha) * alphaMul;
                if (a <= 0.01) {
                    continue;
                }
                Vec3d[] pts = new Vec3d[n];
                double[] widths = new double[n];
                for (int i = 0; i < n; ++i) {
                    pts[i] = new Vec3d(tr.x(i), tr.y(i), tr.z(i));
                    widths[i] = 0.22 * (1 - i / (double) (n - 1)) + 0.02;
                }
                MatterDraw.ribbon(MatterDraw.RAY, cam, pts, widths, 1, 1, 1, a);
            }
        }
    }

    /**
     * The rings of light: behind the back when the wings burst out, under the feet for the beat of the double jump.
     */
    private void rings(EntityWings e, WingState.Inputs in, Vector3f cam, boolean firstPerson, boolean vanishing,
                       double lean, double drop) {
        if (e.action == DMEffects.ACTION_DEPLOY && in.actionTime < 0.55 && !firstPerson) {
            double u = in.actionTime / 0.55;
            double[] c = core(lean, drop);
            Vec3d left = new Vec3d(space.m[0], space.m[3], space.m[6]), up = new Vec3d(space.m[1], space.m[4], space.m[7]);
            MatterDraw.flat(MatterDraw.RING, new Vec3d(c[0], c[1], c[2]), left, up,
                    0.3 + 3.4 * WingState.easeOutCubic(u), 1, 1, 1, (float) (0.55 * (1 - u)));
        }
        if (e.action == DMEffects.ACTION_FLAP && in.actionTime >= 0.12 && in.actionTime < 0.52) {
            double u = (in.actionTime - 0.12) / 0.4;
            space.point(0, 0.15, -0.15, tmp, 0);
            MatterDraw.flat(MatterDraw.RING, new Vec3d(tmp[0], tmp[1], tmp[2]), new Vec3d(1, 0, 0), new Vec3d(0, 0, 1),
                    0.4 + 2.2 * WingState.easeOutCubic(u), 1, 1, 1, (float) (0.45 * (1 - u)) * (firstPerson ? 0.6f : 1));
        }
    }

    /**
     * A main wing of Wing Lance: stretched from its root to the target, it becomes a long feathered lance slightly bowed
     * outward, its feathers flowing toward the point (inside the GL_QUADS block of the feathers); the point shines.
     */
    private static void lanceWing(int s, Vec3d root, Vec3d target, Vec3d left, double ext, Vector3f cam, float alpha,
                                  List<Vec3d> flashes) {
        Vec3d end = root.add(target.add(left.multiply(0.12 * s)).subtract(root).multiply(ext));
        Vec3d dir = end.subtract(root);
        double len = dir.length();
        if (len < 0.3) {
            return;
        }
        dir = dir.multiply(1 / len);
        Vec3d out = dir.crossProduct(UP);
        out = out.lengthSquared() < 1e-6 ? left.multiply(s) : out.normalize();
        if (out.dotProduct(left) * s < 0) {
            out = out.multiply(-1);
        }
        int n = Math.max(8, (int) (len * 2.2));
        for (int i = 0; i < n; ++i) {
            double u0 = i / (double) n, u1 = Math.min(1, (i + 2.2) / n);
            Vec3d a = root.add(dir.multiply(len * u0)).add(out.multiply(0.35 * Math.sin(Math.PI * u0)));
            Vec3d b = root.add(dir.multiply(len * u1)).add(out.multiply(0.35 * Math.sin(Math.PI * u1)));
            Vec3d mid = a.lerp(b, 0.5);
            Vec3d view = new Vec3d(cam.x - mid.x, cam.y - mid.y, cam.z - mid.z);
            Vec3d across = b.subtract(a).crossProduct(view);
            across = across.lengthSquared() < 1e-12 ? UP : across.normalize();
            float li = (float) (0.9 + 0.1 * u0);
            // the shaft of feathers
            color(li, 1, alpha);
            double w0 = (0.42 * (1 - u0) + 0.08) / 2;
            vertex(a.x - across.x * w0, a.y - across.y * w0, a.z - across.z * w0, 0, 0);
            vertex(a.x + across.x * w0, a.y + across.y * w0, a.z + across.z * w0, 1, 0);
            vertex(b.x + across.x * w0 * 0.6, b.y + across.y * w0 * 0.6, b.z + across.z * w0 * 0.6, 1, 1);
            vertex(b.x - across.x * w0 * 0.6, b.y - across.y * w0 * 0.6, b.z - across.z * w0 * 0.6, 0, 1);
            // and the feathers on both sides, flowing toward the point
            if (i % 2 == 0) {
                double fl = 0.55 * (1 - u0) + 0.18, fw = 0.08;
                for (int side = -1; side <= 1; side += 2) {
                    Vec3d fd = dir.multiply(Math.cos(Math.toRadians(28))).add(across.multiply(side * Math.sin(Math.toRadians(28))));
                    Vec3d tip = a.add(fd.multiply(fl));
                    Vec3d fa = fd.crossProduct(view);
                    fa = fa.lengthSquared() < 1e-12 ? UP : fa.normalize();
                    color(li, 0.6, alpha);
                    vertex(a.x - fa.x * fw, a.y - fa.y * fw, a.z - fa.z * fw, 0, 0);
                    vertex(a.x + fa.x * fw, a.y + fa.y * fw, a.z + fa.z * fw, 1, 0);
                    color(li, 1, alpha);
                    vertex(tip.x + fa.x * fw * 0.6, tip.y + fa.y * fw * 0.6, tip.z + fa.z * fw * 0.6, 1, 1);
                    vertex(tip.x - fa.x * fw * 0.6, tip.y - fa.y * fw * 0.6, tip.z - fa.z * fw * 0.6, 0, 1);
                }
            }
        }
        flashes.add(end);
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
