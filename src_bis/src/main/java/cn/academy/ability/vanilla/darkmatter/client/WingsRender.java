package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWings;
import cn.academy.ability.vanilla.darkmatter.skill.SunlightPrism;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the wings of a Dark Matter player (client only), third version: line B of POWER_DESIGN.md § 10 (« plumes et
 * éclats », Kakine Teitoku's in Index III E05-E06) as the approved sheets and clips draw it (tools/darkmatter/animatic.py,
 * build/dm_anim): one to three pairs of long white wings of torn feathers whose edges break into glittering flakes, in a
 * soft white light (Matter); the flakes they shed drift and fall (Flakes, in the world).
 * <p>
 * Their animation (WingState, the twin of tools/darkmatter/wings.py) follows the player and the skills; the clips'
 * effects that belong to the wings are drawn here as the clips draw them: the deployment (1B: a star of thin spikes and
 * a puff of flakes out of the back, speed lines while each pair bursts out, the same backwards when folded away), Wing
 * Strike's thread at the blade's tip and the flakes of the swept air (2B), Wing Lance (5A: the main pair drawn out into
 * two giant feathers), the sphere being formed (6A: its flakes spiral in from the main wings' trailing edges), Sunlight
 * Prism (8B: a halo round a sun behind the wings, then the cone of white light) and the wake of the flight (7A).
 * Glittering Gale's gust, the cuts, the lance's hits and the explosion are DMFxRender's, the thrown sphere is
 * MatterSphereRender's.
 * <p>
 * Everything is computed in a space translated to the player's feet with the world's axes (WingRig.Space).
 * WingsRenderV2 and WingsRenderV1 keep the earlier versions.
 */
public class WingsRender extends LegacyEntityRender<EntityWings> {

    /** Where the wings come out of the back (the player's space: x his left, y up, z his front; animatic.BACK). */
    private static final double BACK_Y = 1.38, BACK_Z = -0.32;
    /** Sunlight Prism: the halo's centre and radius, the chest, when the cone fires after the halo (s), its angle. */
    private static final double HALO_Y = 1.6, HALO_Z = -0.7, HALO_R = 2.7, CHEST_Y = 1.3, PRISM_FIRE = 0.38, PRISM_HALF = 22;
    /** Wing Lance: the lances leave the shoulders (0.45 to each side, 0.15 behind) at this height. */
    private static final double LANCE_Y = 1.4;
    /**
     * In first person, the matter nearer the eye than this fades (Sink.nearFade: gone at a third of it): only the
     * roots of the wings, behind the head, and what passes through the eye.
     */
    private static final double FIRST_PERSON_NEAR = 0.5;
    /** The lance's points along it. */
    private static final int LANCE_N = 60;

    private final WingRig.Space space = new WingRig.Space();
    private final WingState.Inputs in = new WingState.Inputs();
    private final WingRig.Wing[] wings = new WingRig.Wing[6];
    private final boolean[] drawn = new boolean[6];
    private final WingRig.Wing past = new WingRig.Wing();
    private final WingState.Pose pastPose = new WingState.Pose();
    private final Matter.Sink sink = new Matter.Sink();
    private final Rand fixed = new Rand(), spikes = new Rand();
    private final double[] tmp = new double[3], tmp2 = new double[3], back = new double[3];
    private final double[] path = new double[3 * (LANCE_N + 1)], radii = new double[LANCE_N + 1],
            inner = new double[3 * (LANCE_N + 1)], edge = new double[3 * (LANCE_N + 1)], line = new double[3 * 80];
    private final float[] cInner = new float[4 * (LANCE_N + 1)], cEdge = new float[4 * (LANCE_N + 1)];
    private final double[] tips = new double[3 * 25], mids = new double[3 * 25], thin = new double[3 * 25],
            fresh = new double[25];
    private final float[] cTip = new float[4 * 25], cThin = new float[4 * 25];
    private final float[] rgb = new float[3];
    private final Map<EntityWings, Memory> memory = new WeakHashMap<>();

    /** What the drawing keeps of a player's wings from one image to the next. */
    private static final class Memory {
        final Flakes flakes = new Flakes(5000);
        final Rand rnd;
        /** The feathers of each wing at the last image and where its player was then (the shed flakes' speed). */
        final double[][] prev = new double[6][];
        final boolean[] hasPrev = new boolean[6];
        double px, py, pz, lastStep = Double.NaN;
        /** Wing Lance's extension at the last image. */
        double lanceExt;
        /** Sunlight Prism: when it was seen on, then off (client time; NaN: not). */
        double prismSince = Double.NaN, prismOff = Double.NaN;

        Memory(long seed) {
            rnd = new Rand(seed);
        }
    }

    public WingsRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        for (int i = 0; i < wings.length; ++i) {
            wings[i] = new WingRig.Wing();
        }
    }

    private static double smooth(double x) {
        return Matter.smooth(x);
    }

    /** How long [t - dt, t] and [t0, t1] overlap: a burst that lasts from t0 to t1 spawns over it. */
    private static double window(double t, double dt, double t0, double t1) {
        return Math.max(0, Math.min(t, t1) - Math.max(t - dt, t0));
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
        double time = Matter.clock.getAsDouble();
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean firstPerson = player == mc.player && mc.options.getPerspective().isFirstPerson();
        Memory m = memory.computeIfAbsent(e, k -> new Memory(31L * k.getId() + 7));
        double dt = Double.isNaN(m.lastStep) ? 0 : time - m.lastStep;
        m.lastStep = time;
        if (dt > 2 || dt < 0) {          // not drawn for a while: the flakes have fallen
            m.flakes.clear();
            dt = 0;
        }
        m.flakes.step(dt);
        WingState st = e.state;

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
        if (DMClient.casting(player, e)) {
            // the body turns with the head a tick at a time (DMClient.turnBody): the wings go on to the look of this
            // frame, which the sphere and the cone follow
            bodyYaw += MathHelper.wrapDegrees(player.getYaw(partialTicks)
                    - MathHelper.lerpAngleDegrees(partialTicks, player.prevHeadYaw, player.headYaw));
        }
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

        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d pos = e.getLerpedPos(partialTicks), pp = player.getLerpedPos(partialTicks);
        GL11.glTranslated(pp.x - pos.x, pp.y - pos.y, pp.z - pos.z);
        Matter.Sink s = sink.begin(pp, time);
        s.light(space);
        // a wing near the camera fades, it doesn't hide the view; in first person only what touches the eye: the
        // wings are as opaque as the others see them
        double near = firstPerson ? FIRST_PERSON_NEAR : 1.6;
        s.nearFade = near;

        double at = in.actionTime;
        int action = in.action;
        double ext = action == DMEffects.ACTION_LANCE && e.lanceTo != null ? WingState.lanceExtension(at) : 0;

        // ---- the wings (animatic.draw_wings: matter at the wing's opacity, light a little brighter with its glow)
        double flakes = 0.8 - 0.2 * st.prismWeight();
        for (int k = 0; k < 3; ++k) {
            for (int si = 0; si < 2; ++si) {
                int i = 2 * k + si;
                WingState.Pose P = st.poses[k][si];
                drawn[i] = k < in.pairs && P.alpha >= 0.01 && P.scale >= 0.03;
                if (!drawn[i]) {
                    continue;
                }
                WingRig.compute(k, si == 0 ? 1 : -1, P, lean, drop, space, time, wings[i]);
                double a = P.alpha * (k == 0 ? 1 - smooth(ext / 0.3) : 1);   // the main pair becomes the lances
                if (a >= 0.01) {
                    fixed.seed(100 + 10 * k + (si == 0 ? 1 : 0));
                    s.wing(wings[i], fixed, s.tw, flakes, (float) a, (float) Math.min(1, a * (0.6 + 0.4 * P.glow)));
                }
            }
        }

        // ---- the deployment and the folding away (1B)
        double dep = action == DMEffects.ACTION_DEPLOY ? at : Double.NaN;
        double van = vanishing ? in.vanishTime : Double.NaN;
        backPoint(lean, drop, back);
        speedLines(s, st, dep, van);
        if (dep >= 0 && dep < 0.3) {
            spikes(s, 1.1 * smooth(dep / 0.05) * (1 + 0.5 * dep), 1 - smooth((dep - 0.05) / 0.2));
        }
        if (van > 0.3 && van < 0.56) {
            spikes(s, 1.1 * (1 - smooth((van - 0.42) / 0.12)), smooth((van - 0.3) / 0.08));
        }
        double flash = 0;
        if (dep >= 0) {
            flash = smooth(dep / 0.03) * (1 - smooth((dep - 0.04) / 0.32));
        }
        if (van >= 0) {
            flash = Math.max(flash, smooth((van - 0.42) / 0.06) * (1 - smooth((van - 0.52) / 0.25)));
        }
        if (flash > 0.01) {
            s.glowDisc(back[0] - s.cx * 0.3, back[1] - s.cy * 0.3, back[2] - s.cz * 0.3, 1 + 0.4 * flash, (float) (0.85 * flash));
        }
        if (dep >= 0) {
            puff(m, pp, m.rnd.count(1800, window(dep, dt, 0, 0.09)), 0.2, 0.9, 0.15, 0.1, 1.5, 4.2, 0.6, 1.4, 2.6);
        }
        if (van >= 0) {
            puff(m, pp, m.rnd.count(1300, window(van, dt, 0.45, 0.56)), 0, 0.6, 0, 0.15, 0.6, 2.0, 0.7, 1.5, 2.2);
        }

        // ---- Wing Strike (2B): the thread at the blade's tip, the swept air filling with flakes
        if (action == DMEffects.ACTION_STRIKE && drawn[1]) {
            strikeThread(s, st, at, lean, drop, time);
            int c = m.rnd.count(5200, window(at, dt, 0.08, 0.21));
            if (c > 0) {
                WingRig.Wing w = wings[1];
                int tip = WingRig.TIP_FEATHER * WingRig.STRIDE + 6;
                double tx = w.f[tip], ty = w.f[tip + 1], tz = w.f[tip + 2];
                double mx = w.joints[6] + (tx - w.joints[6]) * 0.45, my = w.joints[7] + (ty - w.joints[7]) * 0.45,
                        mz = w.joints[8] + (tz - w.joints[8]) * 0.45;
                for (int q = 0; q < c; ++q) {
                    double r = Math.pow(m.rnd.next(), 1.6);
                    m.flakes.add(pp.x + tx + (mx - tx) * r + m.rnd.gauss() * 0.05, pp.y + ty + (my - ty) * r + m.rnd.gauss() * 0.05,
                            pp.z + tz + (mz - tz) * r + m.rnd.gauss() * 0.05, m.rnd.gauss() * 0.3, m.rnd.gauss() * 0.3,
                            m.rnd.gauss() * 0.3, m.rnd, 0.45, 1.1, 0.012, 0.03, 3.0, Matter.ground);
                }
            }
        }

        // ---- Wing Lance (5A): the main pair drawn out into two giant feathers
        if (e.lanceTo != null && (ext > 0.002 || m.lanceExt > 0.002)) {
            double tx = e.lanceTo.x - pp.x, ty = e.lanceTo.y - pp.y, tz = e.lanceTo.z - pp.z;
            for (int side = 1; side >= -1; side -= 2) {
                if (ext > 0.002) {
                    lance(s, m, side, ext, tx, ty, tz, dt, pp);
                }
                if (ext < m.lanceExt - 1e-6) {   // pulled back: the matter of the part that withdraws stays in the air
                    space.point(0.45 * side, LANCE_Y, -0.15, tmp, 0);
                    double ax = tmp[0] + (tx - tmp[0]) * ext, ay = tmp[1] + (ty - tmp[1]) * ext, az = tmp[2] + (tz - tmp[2]) * ext;
                    double bx = tmp[0] + (tx - tmp[0]) * m.lanceExt, by = tmp[1] + (ty - tmp[1]) * m.lanceExt,
                            bz = tmp[2] + (tz - tmp[2]) * m.lanceExt;
                    double len = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
                    for (int q = 0, c = (int) (10 * len) + 1; q < c; ++q) {
                        double r = m.rnd.next();
                        m.flakes.add(pp.x + ax + (bx - ax) * r + m.rnd.gauss() * 0.06, pp.y + ay + (by - ay) * r + m.rnd.gauss() * 0.06,
                                pp.z + az + (bz - az) * r + m.rnd.gauss() * 0.06, m.rnd.gauss() * 0.2, m.rnd.gauss() * 0.2,
                                m.rnd.gauss() * 0.2, m.rnd, 0.5, 1.2, 0.012, 0.028, 1.8, Matter.ground);
                    }
                }
            }
        }
        m.lanceExt = ext;

        // ---- Matter Sphere being formed (6A): held in front, its flakes coming from the main wings
        if (data.sphere) {
            if (e.sphereSince == 0) {
                e.sphereSince = time;
            }
            double since = e.sphereSince, grow = Math.min(1, (time - since) / 0.8);
            Vec3d look = player.getRotationVec(partialTicks);
            s.nearFade = 0;
            s.ball(look.x * 1.5, player.getStandingEyeHeight() + look.y * 1.5 + (firstPerson ? -0.45 : -0.25), look.z * 1.5,
                    0.15 + 0.4 * grow, since, (float) smooth((time - since) / 0.8), drawn[0] ? wings[0] : null,
                    drawn[1] ? wings[1] : null);
            s.nearFade = near;
        } else {
            e.sphereSince = 0;
        }

        // ---- Sunlight Prism (8B)
        if (data.prism) {
            if (Double.isNaN(m.prismSince) || !Double.isNaN(m.prismOff)) {
                m.prismSince = time;
                m.prismOff = Double.NaN;
            }
        } else if (!Double.isNaN(m.prismSince) && Double.isNaN(m.prismOff)) {
            m.prismOff = time;
        }
        if (!Double.isNaN(m.prismSince)) {
            double off = Double.isNaN(m.prismOff) ? Double.POSITIVE_INFINITY : m.prismOff;
            if (time - off > 0.35) {
                m.prismSince = Double.NaN;
            } else {
                prism(s, player, partialTicks, time, m.prismSince, off);
            }
        }

        // ---- the flakes the wings shed
        double rate, keep = 0.35, size0 = 0.012, size1 = 0.028;
        if (van > 0) {                   // vanishing: the wings leave their flakes behind
            rate = 240 * (1 - smooth((van - 0.45) / 0.1));
            keep = 0.05;
        } else if (dep >= 0 && dep < 1) {    // bursting out
            rate = 12 + 150 * Matter.bump(dep, 0.08, 0.45, 0.08);
            keep = 0.3;
        } else if (action == DMEffects.ACTION_STRIKE) {
            rate = 10;
        } else if (action == DMEffects.ACTION_GALE) {
            rate = 10 + 110 * Matter.bump(at, 0.14, 0.32, 0.04);
            keep = 0.6;
            size0 = 0.018;
            size1 = 0.036;
        } else if (action == DMEffects.ACTION_LANCE) {
            rate = 10 + 60 * Matter.bump(at, 0.1, 0.16, 0.03);
            keep = 0.3;
        } else if (action == DMEffects.ACTION_FLAP) {   // the double jump's beat (not in the clips: as the gale's, less)
            rate = 12 + 60 * Matter.bump(at, 0.05, 0.3, 0.05);
            keep = 0.5;
        } else {
            rate = 12;
        }
        if (in.flying && !(van > 0)) {   // in flight: the wake instead (7A)
            double fx = vx * 20 * 0.12, fz = vz * 20 * 0.12;
            for (int i = 0; i < 6; ++i) {
                if (!drawn[i]) {
                    continue;
                }
                double[] f = wings[i].f;
                for (int q = 0, c = m.rnd.count(220, dt); q < c; ++q) {
                    int b = m.rnd.below(23) * WingRig.STRIDE + 6;
                    m.flakes.add(pp.x + f[b] + m.rnd.gauss() * 0.05, pp.y + f[b + 1] + m.rnd.gauss() * 0.05,
                            pp.z + f[b + 2] + m.rnd.gauss() * 0.05, fx + m.rnd.gauss() * 0.12, -0.25,
                            fz + m.rnd.gauss() * 0.12, m.rnd, 1.0, 1.8, 0.012, 0.028, 1.8, Matter.ground);
                }
            }
        } else {
            shed(m, rate, dt, keep, size0, size1, ext, pp);
        }
        for (int i = 0; i < 6; ++i) {    // the wings as they are now, for the next image's speeds
            if (drawn[i]) {
                if (m.prev[i] == null) {
                    m.prev[i] = new double[wings[i].f.length];
                }
                System.arraycopy(wings[i].f, 0, m.prev[i], 0, wings[i].f.length);
            }
            m.hasPrev[i] = drawn[i];
        }
        m.px = pp.x;
        m.py = pp.y;
        m.pz = pp.z;

        s.flakes(m.flakes);
        s.flush(currentVertexConsumers, GL11.getMatrices().peek().getPositionMatrix());
        GL11.glPopMatrix();
    }

    /** Where the wings come out of the back, in the drawing space (into out). */
    private void backPoint(double lean, double drop, double[] out) {
        double c = Math.cos(lean), sn = Math.sin(lean), ly = BACK_Y - WingRig.NECK_Y, lz = BACK_Z;
        space.point(0, WingRig.NECK_Y - drop + ly * c - lz * sn, ly * sn + lz * c, out, 0);
    }

    /**
     * Flakes out of the back (animatic.app_setup): count of them, toward the back between back0 and back1 (the
     * player's space), lifted by up, from radius r, at speed v0 to v1, living life0 to life1 s, with drag.
     */
    private void puff(Memory m, Vec3d pp, int count, double back0, double back1, double up, double r, double v0, double v1,
                      double life0, double life1, double drag) {
        for (int q = 0; q < count; ++q) {
            double a = m.rnd.uniform(0, 6.28);
            double lx = Math.cos(a), ly = Math.sin(a) * 0.8 + up, lz = -m.rnd.uniform(back0, back1);
            double l = Math.sqrt(lx * lx + ly * ly + lz * lz);
            space.dir(lx / l, ly / l, lz / l, tmp, 0);
            double sp = m.rnd.uniform(v0, v1);
            m.flakes.add(pp.x + back[0] + tmp[0] * r, pp.y + back[1] + tmp[1] * r, pp.z + back[2] + tmp[2] * r, tmp[0] * sp,
                    tmp[1] * sp, tmp[2] * sp, m.rnd, life0, life1, 0.012, 0.028, drag, Matter.ground);
        }
    }

    /** Speed lines along every other flight feather while a pair bursts out (bright ahead), or pulls back in. */
    private void speedLines(Matter.Sink s, WingState st, double dep, double van) {
        for (int i = 0; i < 6; ++i) {
            if (!drawn[i]) {
                continue;
            }
            int k = i / 2;
            double out = 0, in = 0;
            if (dep >= 0) {
                double tk = WingState.clamp01((dep - 0.07 * k) / 0.7);
                if (tk < 0.5) {
                    out = 0.8 * Math.sin(Math.PI * Math.min(1, tk / 0.5)) * st.poses[k][i % 2].alpha;
                }
            }
            if (van > 0) {
                in = 0.6 * Math.sin(Math.PI * Math.min(1, van / 0.5));
            }
            if (out <= 0.02 && in <= 0.02) {
                continue;
            }
            WingRig.Wing w = wings[i];
            for (int fi = 0; fi < 23; fi += 2) {
                int b = fi * WingRig.STRIDE + 6;
                double dx = w.f[b] - w.root[0], dy = w.f[b + 1] - w.root[1], dz = w.f[b + 2] - w.root[2];
                double ax = w.root[0] + dx * 0.08, ay = w.root[1] + dy * 0.08, az = w.root[2] + dz * 0.08;
                double ex = w.f[b] + dx * 0.06 - ax, ey = w.f[b + 1] + dy * 0.06 - ay, ez = w.f[b + 2] + dz * 0.06 - az;
                if (out > 0.02) {
                    for (int q = 0; q < 15; ++q) {
                        line[3 * q] = ax + ex * q / 14;
                        line[3 * q + 1] = ay + ey * q / 14;
                        line[3 * q + 2] = az + ez * q / 14;
                    }
                    s.rampStreak(line, 15, 0.012, (float) out);
                }
                if (in > 0.02) {
                    for (int q = 0; q < 15; ++q) {
                        line[3 * q] = ax + ex * (14 - q) / 14;
                        line[3 * q + 1] = ay + ey * (14 - q) / 14;
                        line[3 * q + 2] = az + ez * (14 - q) / 14;
                    }
                    s.rampStreak(line, 15, 0.012, (float) in);
                }
            }
        }
    }

    /** The star of thin sharp spikes out of the back (animatic.spikes, the same spikes every image). */
    private void spikes(Matter.Sink s, double length, double alpha) {
        if (length <= 0.01 || alpha <= 0.01) {
            return;
        }
        Rand r = spikes.seed(21);
        float a = (float) (0.95 * alpha);
        for (int q = 0; q < 44; ++q) {
            double ang = 2 * Math.PI * (q + r.uniform(-0.3, 0.3)) / 44;
            double lx = Math.cos(ang), ly = Math.sin(ang), lz = -r.uniform(0.1, 0.5);
            double l = Math.sqrt(lx * lx + ly * ly + lz * lz);
            space.dir(lx / l, ly / l, lz / l, tmp, 0);
            double L = length * r.uniform(0.5, 1.7) * (Math.abs(Math.sin(ang)) < 0.5 ? 1.3 : 0.8);
            double w = r.uniform(0.03, 0.06);
            double dx = tmp[0], dy = tmp[1], dz = tmp[2];
            double sx = dy * s.cz - dz * s.cy, sy = dz * s.cx - dx * s.cz, sz = dx * s.cy - dy * s.cx;
            double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (sl < 1e-9) {
                continue;
            }
            sx *= w / sl;
            sy *= w / sl;
            sz *= w / sl;
            s.tri(Matter.SOLID, back[0] + sx, back[1] + sy, back[2] + sz, back[0] - sx, back[1] - sy, back[2] - sz,
                    back[0] + dx * L, back[1] + dy * L, back[2] + dz * L, 1, 1, 1, a, a, 0);
        }
    }

    /**
     * The thread at the blade's tip (animatic.coup_frame): where the tip of the main right wing went in the last 0.06 s
     * of the cut, bright where it went fast; its light only on that recent, fast part.
     */
    private void strikeThread(Matter.Sink s, WingState st, double at, double lean, double drop, double time) {
        double t0 = Math.max(at - 0.06, 0.09);
        if (at - t0 <= 0.012 || at >= 0.45) {
            return;
        }
        int n = 24, tip = WingRig.TIP_FEATHER * WingRig.STRIDE + 6;
        double step = (at - t0) / n;
        for (int j = 0; j <= n; ++j) {
            double tj = t0 + step * j;
            st.pose(in, 0, 1, tj, pastPose);
            WingRig.compute(0, -1, pastPose, lean, drop, space, time - (at - tj), past);
            for (int c = 0; c < 3; ++c) {
                tips[3 * j + c] = past.f[tip + c];
                mids[3 * j + c] = past.joints[6 + c] + (past.f[tip + c] - past.joints[6 + c]) * 0.45;
            }
        }
        double most = 0;
        for (int j = 0; j <= n; ++j) {
            int i = j == 0 ? 1 : j - 1;
            double dx = tips[3 * j] - tips[3 * i], dy = tips[3 * j + 1] - tips[3 * i + 1], dz = tips[3 * j + 2] - tips[3 * i + 2];
            double v = Math.sqrt(dx * dx + dy * dy + dz * dz) / step;
            fresh[j] = Math.pow(j / (double) n, 1.4) * smooth((v - 6) / 10);
            most = Math.max(most, fresh[j]);
        }
        if (most <= 0.02) {
            return;
        }
        Matter.tone(0.85, rgb);
        for (int j = 0; j <= n; ++j) {
            for (int c = 0; c < 3; ++c) {
                thin[3 * j + c] = tips[3 * j + c] + (mids[3 * j + c] - tips[3 * j + c]) * 0.03;
            }
            float f = (float) fresh[j];
            cTip[4 * j] = cTip[4 * j + 1] = cTip[4 * j + 2] = 1;
            cTip[4 * j + 3] = f;
            cThin[4 * j] = rgb[0];
            cThin[4 * j + 1] = rgb[1];
            cThin[4 * j + 2] = rgb[2];
            cThin[4 * j + 3] = f;
        }
        s.strip(Matter.SOLID, tips, cTip, thin, cThin, n + 1);
        int j0 = n;
        for (int j = 0; j <= n; ++j) {
            if (fresh[j] > 0.3) {
                j0 = j;
                break;
            }
        }
        if (n - j0 >= 2) {
            System.arraycopy(tips, 3 * j0, line, 0, 3 * (n - j0 + 1));
            s.halo(line, n - j0 + 1, 0.07, (float) (0.5 * most), true);
        }
    }

    /**
     * One lance of Wing Lance at ext (0 to 1) toward t (from the drawing origin; animatic.lance_line, vane,
     * lance_frame): from the shoulder of its side, bowing out, to its point; a smooth white shaft, two vanes split into
     * barbs every 0.28 blocks that stay where they are while it grows, its light, a sparkle at its point. Its vanes'
     * edges break into flakes that drift back and fall.
     */
    private void lance(Matter.Sink s, Memory m, int side, double ext, double tx, double ty, double tz, double dt, Vec3d pp) {
        space.point(0.45 * side, LANCE_Y, -0.15, tmp, 0);
        double rx = tmp[0], ry = tmp[1], rz = tmp[2];
        double ex = rx + (tx - rx) * ext, ey = ry + (ty - ry) * ext, ez = rz + (tz - rz) * ext;
        double lx = space.m[0], ly = space.m[3], lz = space.m[6];      // the player's left
        double bow = 0.25 * side * Math.min(1, 3 * ext);
        double mx = (rx + ex) / 2 + lx * bow, my = (ry + ey) / 2 + ly * bow, mz = (rz + ez) / 2 + lz * bow;
        double qx = 2 * mx - (rx + ex) / 2, qy = 2 * my - (ry + ey) / 2, qz = 2 * mz - (rz + ez) / 2;
        int n = LANCE_N;
        for (int q = 0; q <= n; ++q) {
            double t = q / (double) n, it = 1 - t;
            path[3 * q] = it * it * rx + 2 * t * it * qx + t * t * ex;
            path[3 * q + 1] = it * it * ry + 2 * t * it * qy + t * t * ey;
            path[3 * q + 2] = it * it * rz + 2 * t * it * qz + t * t * ez;
            radii[q] = 0.055 * Math.pow(1 - t, 0.6) + 0.006;
        }
        s.tube(path, n + 1, radii, 10, 1);
        double fx = ex - rx, fy = ey - ry, fz = ez - rz, fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
        if (fl > 1e-9) {
            fx /= fl;
            fy /= fl;
            fz /= fl;
        }
        int c = ext > 0.3 ? m.rnd.count(320, dt) : 0;
        for (int sgn = 1; sgn >= -1; sgn -= 2) {
            double run = 0;
            for (int q = 0; q <= n; ++q) {
                if (q > 0) {
                    double ax = path[3 * q] - path[3 * q - 3], ay = path[3 * q + 1] - path[3 * q - 2], az = path[3 * q + 2] - path[3 * q - 1];
                    run += Math.sqrt(ax * ax + ay * ay + az * az);
                }
                int i1 = Math.min(n, q + 1), i0 = Math.max(0, q - 1);
                double dx = path[3 * i1] - path[3 * i0], dz = path[3 * i1 + 2] - path[3 * i0 + 2];
                // side = d x up (horizontal); the player's right if the lance goes straight up or down
                double sx = -dz, sz = dx, sl = Math.sqrt(sx * sx + sz * sz), sy = 0;
                if (sl < 1e-6) {
                    sx = -lx;
                    sy = -ly;
                    sz = -lz;
                    sl = 1;
                }
                sx *= sgn / sl;
                sy *= sgn / sl;
                sz *= sgn / sl;
                double u = q / (double) n;
                double saw = 1 - 0.3 * (((run / 0.283 + 0.5 * sgn) % 1.0 + 1.0) % 1.0);
                double wd = (0.30 * Math.pow(1 - u, 0.75) + 0.015) * saw;
                double px = path[3 * q], py = path[3 * q + 1], pz = path[3 * q + 2];
                edge[3 * q] = px + sx * wd;
                edge[3 * q + 1] = py + sy * wd - 0.02 * wd;
                edge[3 * q + 2] = pz + sz * wd;
                inner[3 * q] = px + sx * 0.02;
                inner[3 * q + 1] = py + sy * 0.02;
                inner[3 * q + 2] = pz + sz * 0.02;
                double v = 0.55 + 0.35 * (1 - u) + (sgn > 0 ? 0.1 : 0);
                Matter.tone(v, rgb);
                cInner[4 * q] = rgb[0];
                cInner[4 * q + 1] = rgb[1];
                cInner[4 * q + 2] = rgb[2];
                cInner[4 * q + 3] = 1;
                Matter.tone(v - 0.25, rgb);
                cEdge[4 * q] = rgb[0];
                cEdge[4 * q + 1] = rgb[1];
                cEdge[4 * q + 2] = rgb[2];
                cEdge[4 * q + 3] = 1;
            }
            s.strip(Matter.SOLID, inner, cInner, edge, cEdge, n + 1);
            for (int k = 0; k < c; ++k) {     // the flakes of this vane's edge, drifting back toward the player
                int q = 2 + m.rnd.below(n - 3);
                double r = m.rnd.uniform(0.7, 1.15);
                double px = inner[3 * q] + (edge[3 * q] - inner[3 * q]) * r, py = inner[3 * q + 1] + (edge[3 * q + 1] - inner[3 * q + 1]) * r,
                        pz = inner[3 * q + 2] + (edge[3 * q + 2] - inner[3 * q + 2]) * r;
                double g = m.rnd.gauss() * 0.15, bk = m.rnd.uniform(0.2, 1.0), up = m.rnd.gauss() * 0.1 - 0.1;
                m.flakes.add(pp.x + px, pp.y + py, pp.z + pz, lx * g - fx * bk, ly * g - fy * bk + up, lz * g - fz * bk, m.rnd,
                        0.5, 1.1, 0.012, 0.028, 1.8, Matter.ground);
            }
        }
        s.halo(path, n + 1, 0.3, 0.4f, true);
        s.star(ex - s.cx * 0.05, ey - s.cy * 0.05, ez - s.cz * 0.05, 0.35 * (0.6 + 0.4 * ext), 1, s.tw);
    }

    /** Sunlight Prism's length (SunlightPrism: lerp(10, 18) by its experience; 10 if the client doesn't know it). */
    private static double prismLength(PlayerEntity player) {
        float exp = 0;
        try {
            exp = AbilityData.get(player).getSkillExp(SunlightPrism.INSTANCE);
        } catch (RuntimeException ignored) {
        }
        return 10 + 8 * Math.max(0, Math.min(1, exp));
    }

    /**
     * Sunlight Prism (8B; animatic.prism_frame): first a halo round a sun behind the wings, glints running round it,
     * then the cone of white light along the look (two cones, a little flicker), its light on the ground, sparkles in
     * it. since: when it began, off: when it ended (infinite while it is on).
     */
    private void prism(Matter.Sink s, PlayerEntity player, float pt, double t, double since, double off) {
        double h = smooth((t - since) / 0.2) * (1 - smooth((t - off) / 0.3));
        double ux = space.m[1], uy = space.m[4], uz = space.m[7], lx = space.m[0], ly = space.m[3], lz = space.m[6];
        if (h > 0.01) {
            double rad = HALO_R * (0.25 + 0.75 * WingState.easeOutCubic(Math.min(1, (t - since) / 0.4)));
            space.point(0, HALO_Y, HALO_Z, tmp, 0);
            double hx = tmp[0], hy = tmp[1], hz = tmp[2];
            for (int q = 0; q <= 72; ++q) {
                double a = 2 * Math.PI * q / 72, c = Math.cos(a) * rad, sn = Math.sin(a) * rad;
                line[3 * q] = hx + lx * c + ux * sn;
                line[3 * q + 1] = hy + ly * c + uy * sn;
                line[3 * q + 2] = hz + lz * c + uz * sn;
            }
            s.streak(Matter.SOLID, line, 73, 0.012, (float) (0.7 * h), 1, 1, 1, 0);
            s.halo(line, 73, 0.5, (float) (0.32 * h), false);
            double sun = h * smooth((t - since - 0.1) / 0.3);
            s.glowDisc(hx + s.cx * 0.1, hy + s.cy * 0.1, hz + s.cz * 0.1, 0.9, (float) (0.95 * sun));
            s.glowDisc(hx - s.cx * 0.2, hy - s.cy * 0.2, hz - s.cz * 0.2, 2.6, (float) (0.25 * sun));
            s.star(hx + s.cx * 0.2, hy + s.cy * 0.2, hz + s.cz * 0.2, 0.7, (float) sun, s.tw);
            for (int j = 0; j < 5; ++j) {
                double a = 2 * Math.PI * j / 5 + 0.9 * t, c = Math.cos(a) * rad, sn = Math.sin(a) * rad;
                s.star(hx + lx * c + ux * sn - s.cx * 0.05, hy + ly * c + uy * sn - s.cy * 0.05, hz + lz * c + uz * sn - s.cz * 0.05,
                        0.22, (float) (0.9 * h), s.tw);
            }
        }
        double fire = since + PRISM_FIRE;
        double k = t >= fire ? smooth((t - fire) / 0.05) * (1 - smooth((t - off) / 0.15)) : 0;
        if (k <= 0.01) {
            return;
        }
        double len = prismLength(player), L = len * Math.min(1, (t - fire) / 0.12);
        double fl = 0.93 + 0.07 * Math.sin(23 * t) * Math.sin(7 * t);
        Vec3d look = player.getRotationVec(pt);
        space.point(0, CHEST_Y, 0, tmp, 0);
        double chx = tmp[0], chy = tmp[1], chz = tmp[2];
        double apx = chx + look.x * 0.4, apy = chy + look.y * 0.4, apz = chz + look.z * 0.4;
        s.lightCone(apx, apy, apz, look.x, look.y, look.z, L, PRISM_HALF, 0.5, (float) (0.55 * k * fl));
        s.lightCone(apx, apy, apz, look.x, look.y, look.z, L, PRISM_HALF / 2, 0.3, (float) (0.35 * k * fl));
        s.groundLight(apx, apy, apz, look.x, look.y, look.z, L, PRISM_HALF, 0.5, (float) (0.5 * k), Matter.ground);
        double tn = Math.tan(Math.toRadians(PRISM_HALF));
        if (L > 0.6 * len) {             // where the cone pools on the ground ahead
            pool(s, look, len, k * smooth((L - 0.6 * len) / (0.1 * len)), apx, apy, apz, tn);
        }
        // sparkles in the cone, drawn anew 24 times a second
        double e1x = -look.z, e1z = look.x, e1l = Math.sqrt(e1x * e1x + e1z * e1z), e1y = 0;
        if (e1l < 1e-3) {
            e1x = lx;
            e1y = ly;
            e1z = lz;
            e1l = 1;
        }
        e1x /= e1l;
        e1y /= e1l;
        e1z /= e1l;
        double e2x = e1y * look.z - e1z * look.y, e2y = e1z * look.x - e1x * look.z, e2z = e1x * look.y - e1y * look.x;
        Rand r = s.tw;
        for (int q = 0; q < 40; ++q) {
            double u = r.next();
            if (u * len > L) {
                continue;
            }
            double rad = tn * len * u * r.next(), a = r.uniform(0, 6.28), c = Math.cos(a) * rad, sn = Math.sin(a) * rad;
            s.star(chx + look.x * len * u + e1x * c + e2x * sn, chy + look.y * len * u + e1y * c + e2y * sn,
                    chz + look.z * len * u + e1z * c + e2z * sn, r.uniform(0.06, 0.12), (float) (0.9 * k), r);
        }
    }

    /**
     * The pool of light where the cone meets the ground ahead (animatic.prism_frame: an oval round 0.66 of its length,
     * 0.26 of it across and 0.36 along), if the cone gets down to the ground there.
     */
    private void pool(Matter.Sink s, Vec3d look, double len, double k, double apx, double apy, double apz, double tn) {
        double hx = look.x, hz = look.z, hl = Math.sqrt(hx * hx + hz * hz);
        if (hl < 0.2 || k <= 0.01) {
            return;
        }
        hx /= hl;
        hz /= hl;
        // the axis at 0.66 of the length: is the ground within the cone's radius under it?
        double d = 0.66 * len;
        double ax = apx + look.x * d, ay = apy + look.y * d, az = apz + look.z * d;
        double gy = Matter.ground.below(s.ox + ax, s.oy + ay + 0.5, s.oz + az);
        if (Double.isNaN(gy)) {
            return;
        }
        double top = gy - s.oy + 0.02, rad = 0.5 + d * tn;
        k *= smooth((rad - (ay - top)) / 1.0);
        if (k <= 0.01) {
            return;
        }
        float a = (float) (0.5 * k);
        double cx = hx * 0.64 * len, cz = hz * 0.64 * len, ex = hx * 0.66 * len, ez = hz * 0.66 * len;
        double ra = 0.26 * len, rl = 0.36 * len;
        double px = 0, pz = 0;
        for (int q = 0; q <= 40; ++q) {
            double t = 2 * Math.PI * q / 40, c = Math.cos(t) * ra, sn = Math.sin(t) * rl;
            // across (the look's right) and along it
            double x = ex - hz * c + hx * sn, z = ez + hx * c + hz * sn;
            if (q > 0) {
                s.tri(Matter.GLOW, cx, top, cz, px, top, pz, x, top, z, 1, 1, 1, a, 0, 0);
            }
            px = x;
            pz = z;
        }
    }

    /** The flakes the wings shed from their trailing edges, rate a second each, keeping keep of the edges' speed. */
    private void shed(Memory m, double rate, double dt, double keep, double size0, double size1, double ext, Vec3d pp) {
        boolean speed = dt > 1e-4 && dt < 0.2;
        for (int i = 0; i < 6; ++i) {
            if (!drawn[i] || i < 2 && ext >= 0.3) {
                continue;
            }
            for (int q = 0, c = m.rnd.count(rate, dt); q < c; ++q) {
                int fi = m.rnd.below(23);
                double u = m.rnd.uniform(0.5, 1.0);
                Matter.edgePoint(wings[i].f, fi, u, -0.8, tmp, 0);
                double px = pp.x + tmp[0], py = pp.y + tmp[1], pz = pp.z + tmp[2];
                double vx = 0, vy = 0, vz = 0;
                if (speed && m.hasPrev[i]) {
                    Matter.edgePoint(m.prev[i], fi, u, -0.8, tmp2, 0);
                    vx = (px - m.px - tmp2[0]) / dt * keep;
                    vy = (py - m.py - tmp2[1]) / dt * keep;
                    vz = (pz - m.pz - tmp2[2]) / dt * keep;
                }
                m.flakes.add(px, py, pz, vx + m.rnd.gauss() * 0.15, vy + m.rnd.gauss() * 0.15, vz + m.rnd.gauss() * 0.15,
                        m.rnd, 0.9, 1.8, size0, size1, 1.8, Matter.ground);
            }
        }
    }

}
