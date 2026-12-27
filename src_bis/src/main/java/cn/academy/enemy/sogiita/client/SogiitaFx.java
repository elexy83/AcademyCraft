package cn.academy.enemy.sogiita.client;

import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import cn.academy.enemy.sogiita.EntitySogiita;
import cn.academy.enemy.sogiita.SogiitaEffects;
import cn.academy.enemy.sogiita.client.SogiitaBrush.Arc;
import cn.academy.enemy.sogiita.client.SogiitaBrush.Burst;
import cn.academy.enemy.sogiita.client.SogiitaBrush.Coil;
import cn.academy.enemy.sogiita.client.SogiitaBrush.Place;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Along;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Cloud;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Column;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Curve;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Dust;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Floor;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Ring;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Stones;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Thing;
import cn.academy.enemy.sogiita.client.SogiitaSmoke.Trail;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;

import static cn.academy.enemy.sogiita.client.SogiitaSmoke.UP;
import static cn.academy.enemy.sogiita.client.SogiitaSmoke.out;
import static cn.academy.enemy.sogiita.client.SogiitaSmoke.smooth;

/**
 * What Sogiita Gunha's power makes, alive in the world (client only): paint when he gathers it, drawn smoke when he strikes, light
 * for his Super Sugoi Punch alone. Ported from the approved clips (tools/sogiita/animatic.py, animatic2.py): begins() is what
 * comes with his gestures, strikes() what comes when the server says that a blow lands (SogiitaEffects). Spec: SOGIITA_GUNHA.md,
 * « Refonte », R.6.
 */
public final class SogiitaFx {

    private SogiitaFx() {}

    private static final List<Thing> LIVE = new ArrayList<>();
    private static final SogiitaPaint PAINT = new SogiitaPaint();
    private static final VertexConsumerProvider.Immediate BUFFERS = VertexConsumerProvider.immediate(new BufferAllocator(1 << 18));
    private static Object world;
    /** How far the image is between two ticks. */
    static float delta = 1;
    private static long seeds = 1;

    static void init() {
        EntitySogiita.clientHook = SogiitaFx::tick;
        CoreShaderRegistrationCallback.EVENT.register(c -> c.register(AcademyCraft.id("gunha_dust"), VertexFormats.POSITION_COLOR_TEXTURE_LIGHT, p -> SogiitaPaint.dustProgram = p));
        WorldRenderEvents.AFTER_ENTITIES.register(SogiitaFx::render);
    }

    static void clear() {
        LIVE.clear();
    }

    /** Each tick of his on this client. */
    private static void tick(EntitySogiita e) {
        double now = SogiitaBody.clock.getAsDouble();
        if (e.clientActionTicks == 0) {
            begins(e, now - MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true) / 20);
        }
        if (e.isPhase2() && !e.isVanished() && e.clientAction != EntitySogiita.ACT_PHASE) {
            wisp(e, now);
        }
    }

    /** All along his second breath: small puffs rise off his shoulders and his back like steam, one of the five colours after the other. */
    static void wisp(EntitySogiita e, double now) {
        Rand r = new Rand(seeds += 16);
        Place him = place(e);
        double x0 = r.uniform(-.46, .46);
        Vec3d at = him.point(x0, r.uniform(.05, .28), r.uniform(1.05, 1.42)), go = him.way(.35 * x0 + r.gauss() * .10, r.uniform(0, .25), r.uniform(1.5, 2.3));
        SogiitaSmoke.Tones tones = SogiitaSmoke.columnTones(FIVE[e.age / 6 % 5]);
        double size = r.uniform(.07, .125), turn = r.uniform(-16, 16), life = r.uniform(.75, 1.10);
        int look = r.below(4);
        boolean flip = r.next() < .5;
        LIVE.add((p, t) -> {
            double x = t - now, s = size * out(x, 14) * (1 + .9 * x / life) * (1 - Math.pow(SogiitaSmoke.clamp((x / life - .35) / .65), 1.5));
            Vec3d c = at.add(go.multiply(out(x, 1.3) / 1.3));
            p.lobe(c.x, c.y, c.z, s, tones.at(1, .35, .5), turn + 40 * x, look, flip);
            return x < life;
        });
    }

    private static void render(WorldRenderContext ctx) {
        if (ctx.world() != world) {
            world = ctx.world();
            clear();
        }
        if (LIVE.isEmpty()) {
            return;
        }
        delta = ctx.tickCounter().getTickDelta(true);
        Camera c = ctx.camera();
        Vector3f l = c.getDiagonalPlane(), u = c.getVerticalPlane(), f = c.getHorizontalPlane();
        PAINT.look(c.getPos(), new Vec3d(-l.x, -l.y, -l.z), new Vec3d(u.x, u.y, u.z), new Vec3d(f.x, f.y, f.z), c.getPos(),
                ctx.projectionMatrix().m11() * MinecraftClient.getInstance().getFramebuffer().textureHeight / 2);
        draw(PAINT, SogiitaBody.clock.getAsDouble());
        PAINT.flush(BUFFERS);
    }

    static void draw(SogiitaPaint p, double now) {
        for (int i = 0; i < LIVE.size(); ) {   // (one of them may add others)
            Thing t = LIVE.get(i);
            if (t.draw(p, now)) {
                ++i;
            } else {
                LIVE.remove(t);
            }
        }
    }

    // ---------------------------------------------------------------- what the blows are made of

    private static <T extends Thing> T add(T t) {
        LIVE.add(t);
        return t;
    }

    /** Something made when its time comes, if he is still doing the same thing. */
    private static void later(EntitySogiita e, double t, Runnable make) {
        int id = e.clientActionId;
        LIVE.add((p, now) -> {
            if (now < t) {
                return true;
            }
            if (e.clientActionId == id) {
                make.run();
            }
            return false;
        });
    }

    private static Vec3d feet(EntitySogiita e) {
        return e.getLerpedPos(delta);
    }

    private static Place place(EntitySogiita e) {
        return Place.of(feet(e), MathHelper.lerpAngleDegrees(delta, e.prevBodyYaw, e.bodyYaw));
    }

    private static Supplier<Vec3d> over(EntitySogiita e, double y) {
        return () -> feet(e).add(0, y, 0);
    }

    /** A stroke that winds around him: around a point y blocks above his feet, its radius and its height from one value to another. */
    private static void coil(EntitySogiita e, double y, int color, double t0, double a0, double turn, double r0, double r1, double h0, double h1, double power, double width, double length,
                             double stay, double gone) {
        coil(e, over(e, y), color, t0, a0, turn, r0, r1, h0, h1, power, width, length, stay, gone);
    }

    private static void coil(EntitySogiita e, Supplier<Vec3d> around, int color, double t0, double a0, double turn, double r0, double r1, double h0, double h1, double power, double width,
                             double length, double stay, double gone) {
        add(new Coil(around, SogiitaBrush.helix(place(e), a0, turn, u -> r0 + (r1 - r0) * u, u -> h0 + (h1 - h0) * Math.pow(u, power)), color, t0, width, length, stay, gone));
    }

    /** He draws his fist back: one stroke of the brush turns at his feet. */
    private static void feetStroke(EntitySogiita e, int color, double t0, boolean stays) {
        Vec3d here = feet(e);
        add(new Coil(stays ? () -> here : over(e, 0), SogiitaBrush.helix(place(e), 200, 330, u -> 1 + .35 * u, u -> .10 + .42 * Math.pow(u, 1.8)), color, t0, .42, .26, .12, .28));
    }

    /** The smoke of a blow: from p, along d; r0, r1: its radius, from its beginning to its end. */
    private static Cloud plume(long seed, double t0, Vec3d p, Vec3d d, double length, Curve bend, int color, double r0, double r1, int n) {
        return plume(seed, t0, p, d, length, bend, color, r0, r1, n, .85, .80);
    }

    private static Cloud plume(long seed, double t0, Vec3d p, Vec3d d, double length, Curve bend, int color, double r0, double r1, int n, double power, double end) {
        Vec3d w = d.normalize().multiply(length);
        return new Cloud(seed, t0, t -> p.add(w.multiply(t)).add(bend.at(t)), t -> r0 + r1 * Math.pow(t, power) * SogiitaBrush.rounded(t, end, 1.175 * (1 - end), .10), n, SogiitaSmoke.tones(color));
    }

    private static final Curve STRAIGHT = t -> Vec3d.ZERO;

    /** The smoke that hides him: it covers him at once, stays a moment, comes apart. opens: the one he steps out of, that flies off all around as soon as it has hidden his coming. */
    private static void puff(long seed, double t0, Vec3d at, int color, double r, double h, boolean opens) {
        Cloud c = new Cloud(seed, t0, t -> at.add(0, .12 + (h - .24) * t, 0), t -> r * Math.sqrt(Math.max(.30, 1 - MathHelper.square(2 * t - 1) * .75)), 36, SogiitaSmoke.tones(color));
        c.quick = 80;
        c.rise = .7;
        c.first = .86;
        c.burst = opens ? 1.3 : .35;
        c.opens = opens ? .12 : 0;
        add(opens ? c.lasts(.03, .02, .28) : c.lasts(.10, .05, .36));
    }

    private static void stamp(long seed, Vec3d at, double t0, int n, double least, double most, double speed) {
        Dust d = add(new Dust(seed, new Floor(at.y)));
        SogiitaBrush.stamp(d, seed, at, t0, n, least, most, speed);
    }

    private static boolean doing(EntitySogiita e, int id) {
        return e.clientActionId == id && !e.isRemoved();
    }

    /** The small lobes and the dust he leaves behind him as he crosses the ground. */
    private static void rush(EntitySogiita e, long seed, int color, double t0, double t1, double life) {
        int id = e.clientActionId;
        BooleanSupplier on = () -> doing(e, id);
        Floor floor = new Floor(e.getY());
        Trail trail = new Trail(seed, t1, SogiitaSmoke.tones(color), .24, .44, .15, life, .25, floor);
        add(new Along(() -> place(e).point(0, .35, .42), on, t0, t1, .011, trail::leave));
        add(trail);
        Dust dust = new Dust(seed + 1, floor);
        Rand r = new Rand(seed + 2);
        add(new Along(over(e, 0), on, t0, t1, .010, (t, q) -> {
            Place p = place(e);
            dust.add(t, q.add(p.way(r.gauss() * .22, .3, .10)), p.way(r.gauss() * 1.3, r.uniform(.2, 1.8), r.uniform(.1, .6)), r.uniform(.18, .38), r.uniform(.7, 1.2), .68, .9, 3, .16);
        }));
        LIVE.add((p, now) -> dust.draw(p, now) || now < t1);
        SogiitaBrush.stamp(dust, seed, place(e).point(0, .3, 0), t0 - .01, 18, .22, .42, 3.2);
        add(new SogiitaBrush.SpeedLines(() -> place(e), on, t0 + .01, 3.2, .10, new double[][] { { -.55, .15, .62, 1 }, { .50, .15, 1.02, .7 }, { -.42, .15, 1.50, .85 }, { .35, .15, 1.86, .6 } }));
    }

    // ---------------------------------------------------------------- what comes with his gestures

    /** An action of his starts at t0 (seconds of SogiitaBody.clock). */
    static void begins(EntitySogiita e, double t0) {
        long seed = seeds += 16;
        int color = e.getColor();
        Supplier<Place> him = () -> place(e);
        switch (e.clientAction) {
            case EntitySogiita.ACT_PUNCH -> {
                int side = e.getArg() == 1 ? 1 : -1;   // the fist that goes: 1 the left one
                feetStroke(e, color, t0 + .02, false);
                add(new SogiitaBrush.ArmStrokes(him, new Vec3d(-.175 * side, -.866, 1.001), new Vec3d(0, -1, 0), t0 + .22, .16, .42));
                later(e, t0 + .20, () -> stamp(seed, place(e).point(-.12 * side, -.55, 0), t0 + .20, 16, .16, .30, 2.2));
            }
            case EntitySogiita.ACT_SWEEP -> {
                feetStroke(e, color, t0, false);
                add(new Arc(him, 0, 0, 1.32, Arc.AHEAD, Arc.LEFT, -60, 95, 1.02, .20, t0 + hit(EntitySogiita.SWEEP_HIT) - .07, true));
            }
            case EntitySogiita.ACT_CHOP -> {
                coil(e, 0, color, t0 + .02, 200, 520, 1.15, .55, .10, 2.45, 1.3, .40, .30, .20, .26);
                add(new Arc(him, 0, 0, 1.35, Arc.ABOVE, Arc.AHEAD, -30, 148, 1.30, .28, t0 + hit(EntitySogiita.CHOP_HIT) - .145, false));
            }
            case EntitySogiita.ACT_UPPERCUT -> {
                feetStroke(e, color, t0 + .01, false);
                add(new Arc(him, -.25, 0, 1.35, Arc.UNDER, Arc.AHEAD, -50, 165, 1.10, .22, t0 + hit(EntitySogiita.UPPER_HIT) - .10, false));
            }
            case EntitySogiita.ACT_AIR_COMBO -> {
                coil(e, .85, color, t0 + hit(EntitySogiita.AIR_HIT) - .30, 150, 300, .80, 1.05, 0, .35, 1.6, .30, .20, .10, .24);
                add(new Arc(him, 0, 0, 1.35, Arc.RIGHT, Arc.AHEAD, -30, 140, 1.10, .22, t0 + hit(EntitySogiita.AIR_HIT) - .18, false));
            }
            case EntitySogiita.ACT_SLAM -> {
                coil(e, 2, color, t0 + hit(EntitySogiita.SLAM_HIT) - .26, 20, 320, .62, .40, -.25, .55, 1.6, .26, .14, .10, .24);
                add(new Arc(him, 0, 0, 1.45, Arc.ABOVE, Arc.AHEAD, -25, 150, 1.25, .26, t0 + hit(EntitySogiita.SLAM_HIT) - .09, false));
            }
            case EntitySogiita.ACT_CHARGE -> add(new SogiitaLight.Charge(e, him, t0, e.getArg(), seed));
            case EntitySogiita.ACT_SUPER -> {
                Vector3f b = e.getBeam();
                Vec3d way = new Vec3d(b.x, b.y, b.z), end = e.getPos().add(0, EntitySogiita.BEAM_EYE, 0).add(way.normalize().multiply(EntitySogiita.BEAM_FROM)).add(way);
                Vec3d fist = Place.facing(e.getPos(), way).point(.261, -.854, .863);   // where his fist is once it has struck
                add(new SogiitaLight.Beam(t0, fist, end, way.length() < EntitySogiita.BEAM_RANGE - .1, seed));
                Vec3d f = Place.facing(e.getPos(), way).point(.261, -.654, .863);
                Place there = Place.facing(f, way);
                double flat = Math.hypot(way.x, way.z);
                add(new SogiitaBrush.ArmStrokes(() -> there, Vec3d.ZERO, new Vec3d(0, -flat, way.y), t0 + .06, .14, .62));
            }
            case EntitySogiita.ACT_RUSH -> {
                feetStroke(e, color, t0 - .05, true);
                rush(e, seed, color, t0 + .05, t0 + hit(EntitySogiita.RUSH_HIT) - .03, .60);
                add(new SogiitaBrush.ArmStrokes(him, new Vec3d(-.175, -.95, .98), new Vec3d(0, -1, 0), t0 + hit(EntitySogiita.RUSH_HIT) - .08, .16, .42));
            }
            case EntitySogiita.ACT_DASH -> {
                feetStroke(e, color, t0 - .05, true);
                rush(e, seed, color, t0 + .05, t0 + hit(EntitySogiita.DASH_LEN), .60);
            }
            case EntitySogiita.ACT_RING -> {
                coil(e, 0, color, t0 + .02, 200, 480, 1.05, 1.50, .08, .95, 1.8, .44, .28, .22, .26);
                add(new Arc(him, -.30, -.15, 1.30, Arc.ABOVE, Arc.AHEAD, -30, 150, 1.20, .28, t0 + hit(EntitySogiita.RING_HIT) - .145, false));
            }
            case EntitySogiita.ACT_DIVE -> dive(e, seed, color, t0);
            case EntitySogiita.ACT_PHASE -> phase(e, seed, t0);
            case EntitySogiita.ACT_LEAVE -> {
                Vec3d here = feet(e);   // it stays on the ground he leaves
                coil(e, () -> here, color, t0 + 26 / 20.0 - .24, 200, 480, 1.05, 1.35, .08, 1.1, 1.7, .42, .22, .20, .20);
                double t1 = t0 + hit(EntitySogiita.LEAVE_LEN);
                Trail trail = new Trail(seed, t1, SogiitaSmoke.tones(color), .40, .66, .20, 1, .1, new Floor(e.getY()));
                int id = e.clientActionId;
                add(new Along(over(e, .2), () -> doing(e, id), t0 + 26 / 20.0 + .13, t1, .007, trail::leave));
                add(trail);
            }
            default -> {
            }
        }
    }

    private static double hit(int ticks) {
        return ticks / 20.0;
    }

    /** He hangs in the air an instant, his fist up, the violet winds around him; then he falls like a comet. */
    private static void dive(EntitySogiita e, long seed, int color, double t0) {
        int id = e.clientActionId;
        double go = t0 + hit(EntitySogiita.DIVE_GO), t1 = t0 + hit(EntitySogiita.DIVE_LEN);
        coil(e, .9, color, go - .24, 200, 560, 1.15, .45, -.55, 1.75, 1.2, .38, .22, .20, .14);
        Trail trail = new Trail(seed, t1, SogiitaSmoke.tones(color), .34, .62, .20, .62, .1, new Floor(e.getY()));
        add(new Along(() -> place(e).point(0, -.42, 1.35), () -> doing(e, id), go + .02, t1, .0055, trail::leave));
        add(trail);
        later(e, go, () -> add(new SogiitaBrush.SpeedLines(() -> place(e), () -> doing(e, id), go + .03, 2.6, .11,
                new double[][] { { -.55, -.27, 1.1, .9 }, { .50, -.67, 1.1, .7 }, { .10, .18, 1.1, .8 }, { -.15, -.97, 1.1, .6 } })));
    }

    /** Of the columns of the wall: how far to his left, how high, how wide (E02 3m02s: pink, blue, red, yellow, green). */
    private static final double[][] WALL = { { -4.9, 5.4, 1.15 }, { -2.75, 6.6, 1.25 }, { 0, 8.3, 1.65 }, { 2.7, 7.0, 1.25 }, { 4.85, 5.9, 1.2 } };
    private static final int[] FIVE = { SogiitaSmoke.PINK, SogiitaSmoke.BLUE, SogiitaSmoke.RED, SogiitaSmoke.YELLOW, SogiitaSmoke.GREEN };

    /** His second breath: he raises his fist, five painted ribbons turn at his feet, five columns of smoke shoot up behind him. */
    private static void phase(EntitySogiita e, long seed, double t0) {
        double up = t0 + 12.5 / 20, end = t0 + 60 / 20.0;
        add(new SogiitaBrush.Ribbons(() -> {   // on the ground, even before he is back on it
            Place p = place(e);
            double g = SogiitaPaint.ground.at(p.at().x, p.at().y, p.at().z);
            return Double.isNaN(g) ? p : new Place(new Vec3d(p.at().x, g, p.at().z), p.left(), p.front());
        }, up - .22, end));
        later(e, up - .025, () -> {
            Place p = place(e);
            Floor floor = new Floor(p.at().y);
            Dust dust = add(new Dust(seed, floor));
            SogiitaBrush.stamp(dust, seed, p.at(), up - .025, 18, .2, .36, 2.6);
            Rand r = new Rand(seed + 1);
            for (int i = 0; i < 110; ++i) {
                double q = r.uniform(-7, 7), fast = Math.abs(q) < 2 ? 1.2 : 3;   // (it doesn't hide him)
                dust.add(up + .03 * Math.abs(q) / 7 + r.uniform(0, .08), p.point(q * .8, r.uniform(1, 1.8), .2), p.way(q * .25 + r.gauss() * .6, -r.uniform(.8, fast), r.uniform(.1, .7)),
                        r.uniform(.5, 1), r.uniform(1.1, 2), .7, .6, 2.4, .2);
            }
            for (double t = up + .5; t < end; t += .03) {   // it goes on at their feet
                double q = r.uniform(-6.4, 6.4);
                dust.add(t, p.point(q, r.uniform(1, 1.6), .2), p.way(q * .12, -r.uniform(.5, 1.4), .2), r.uniform(.45, .85), 1.1, .6, .6, 2.4, .2);
            }
            for (int n = 0; n < 5; ++n) {
                double[] c = WALL[n];
                double far = 2.6 + .35 * Math.abs(n - 2);
                Vec3d foot = p.point(c[0], far, 0);
                double g = floor.at(foot.x, foot.z), low = Double.isNaN(g) ? 0 : g - foot.y;
                int k = n;
                add(new Column(seed + n, up + .05 * Math.abs(n - 2), end + .06 * Math.abs(n - 2), t -> p.point(c[0] + .16 * c[0] * Math.pow(t, 1.5), far, low + c[1] * t), c[2],
                        SogiitaSmoke.columnTones(FIVE[n]), 36, t -> (.70 + .30 * smooth(1.6 * t) + .15 * Math.sin(6 * t + k)) * SogiitaBrush.rounded(t, .84, .19, .14), p.left(), p.front()));
            }
        });
    }

    // ---------------------------------------------------------------- what comes when a blow lands

    /** The three blows that throw it into the air and down: each is gone when the next one comes. */
    private static Cloud quick(Cloud c) {
        return c.lasts(.26, .26, .38);
    }

    /** What the server says (SogiitaEffects): what, at which place, which way the smoke goes. */
    public static void strikes(EntitySogiita e, int what, int color, Vec3d at, Vec3d dir) {
        strikes(e, what, color, at, dir, SogiitaBody.clock.getAsDouble());
    }

    static void strikes(EntitySogiita e, int what, int color, Vec3d at, Vec3d dir, double now) {
        long seed = seeds += 16;
        Rand r = new Rand(seed);
        Vec3d d = dir.lengthSquared() < 1e-6 ? UP : dir.normalize();
        Place p = Math.hypot(d.x, d.z) < 1e-3 ? place(e) : Place.facing(at, d);
        Vec3d f = p.front();
        switch (what) {
            case SogiitaEffects.PUNCH -> {   // a straight plume that goes up a little
                Curve axis = t -> at.add(d.multiply(8 * t)).add(0, Math.pow(t, 1.2), 0);
                add(new Cloud(seed, now, axis, t -> .30 + 1.30 * Math.pow(t, .85) * SogiitaBrush.rounded(t), 62, SogiitaSmoke.tones(color)));
                raise(seed, now, axis, d, 80, 20, 2, 7, false);
            }
            case SogiitaEffects.SWEEP -> {   // it turns with his arm
                Vec3d s = UP.crossProduct(d);
                Curve axis = t -> at.add(d.multiply(8 * t)).add(s.multiply((1.1 * Math.sin(Math.PI * Math.min(1, .9 * t)) - .3) * Math.sqrt(t))).add(0, .9 * Math.pow(t, 1.2), 0);
                add(new Cloud(seed, now, axis, t -> .30 + 1.25 * Math.pow(t, .85) * SogiitaBrush.rounded(t), 62, SogiitaSmoke.tones(color)));
                raise(seed, now, axis, d, 70, 16, 2, 6, false);
            }
            case SogiitaEffects.RUSH -> {   // the longest one
                Cloud c = plume(seed, now, at, d.add(0, .06, 0), 9, t -> new Vec3d(0, .55 * Math.pow(t, 1.3), 0), color, .32, 1.40, 70);
                add(c);
                raise(seed, now, t -> at.add(d.multiply(9 * t)), d, 90, 24, 2, 8, true);
            }
            case SogiitaEffects.CHOP -> chop(e, seed, now, color, at, f);
            case SogiitaEffects.UPPERCUT -> add(quick(plume(seed, now, at, d, 6, STRAIGHT, color, .32, 1.05, 50)));
            case SogiitaEffects.AIR_HOOK -> {   // (d is to his left and a little ahead: it bends forwards)
                Vec3d w = place(e).front();
                add(quick(plume(seed, now, at, d, 7, t -> w.multiply(Math.sin(Math.PI * Math.min(1, .9 * t)) * Math.sqrt(t)), color, .30, 1.15, 54)));
            }
            case SogiitaEffects.SLAM -> add(quick(plume(seed, now, at, d, 6, STRAIGHT, color, .32, 1.05, 50)));
            case SogiitaEffects.LANDS -> {
                Floor floor = new Floor(at.y);
                add(new Ring(seed, now, at, x -> .35 + 2.35 * out(x, 9), SogiitaSmoke.tones(color), 44, x -> .60, .80, .34, .40, 26, floor)).on = .35;
                burst(new Burst(30, 4.2, 24), at, now, seed, floor);
            }
            case SogiitaEffects.JUMP -> stamp(seed, at, now, 18, .22, .40, 3.4);
            case SogiitaEffects.TOUCH -> stamp(seed, at, now, 14, .18, .32, 2.4);
            case SogiitaEffects.RING -> ring(seed, now, color, at, Place.facing(at, f));
            case SogiitaEffects.DIVE -> {
                Floor floor = new Floor(at.y);
                SogiitaSmoke.Tones tones = SogiitaSmoke.tones(color);
                Cloud c = new Cloud(seed, now, t -> at.add(0, .35 + 2.3 * t, 0), t -> 1.55 * Math.sqrt(Math.max(.22, 1 - MathHelper.square(1.25 * t - .25))), 50, (t, o, near) -> tones.at(1, o, near));
                c.quick = 22;
                c.rise = .5;
                c.first = .40;
                c.burst = 1.2;
                c.opens = .06;
                c.floor = floor;
                add(c.lasts(.05, .04, .36));
                add(new Ring(seed + 1, now, at, x -> .5 + 3.3 * out(x, 8), tones, 64, x -> .68, .80, .36, .38, 44, floor)).on = .4;
                burst(new Burst(42, 7.2, .40, .75, .72, 44, 1.5, 6, 3.5, 9, .15), at, now, seed, floor);
            }
            case SogiitaEffects.VANISH, SogiitaEffects.APPEAR -> {
                puff(seed, now, at, color, 1.02, 2.1, what == SogiitaEffects.APPEAR);
                stamp(seed, at, now, 14, .18, .32, 2.4);
            }
            case SogiitaEffects.LEAVE -> {   // he takes off on a column of smoke
                Floor floor = new Floor(at.y);
                Cloud c = plume(seed, now, at.add(0, .35, 0), UP, 6.5, STRAIGHT, color, .95, .25, 54, 1, .70);
                c.quick = 7;
                add(c.lasts(.55, .45, .45));
                add(new Ring(seed + 1, now, at, x -> .5 + 1.9 * out(x, 9), SogiitaSmoke.tones(color), 40, x -> .72, .80, .55, .45, 20, floor)).on = .4;
                burst(new Burst(34, 5, .40, .75, .45, 22, 1.2, 4.2, 3, 7, .13), at, now, seed, floor);
            }
            case SogiitaEffects.GONE -> {
                Cloud c = new Cloud(seed, now, t -> at.add(0, .1 + 2 * t, 0), t -> 1.65 * Math.sqrt(Math.max(.30, 1 - MathHelper.square(2 * t - 1) * .75)), 46, SogiitaSmoke.tones(color));
                c.quick = 80;
                c.rise = .35;
                c.first = .80;
                c.burst = .9;
                add(c.lasts(.38, .05, .62));
            }
            case SogiitaEffects.POP -> puff(seed, now, at, color, .62, 1.2, false);
            case SogiitaEffects.FALL -> {
                puff(seed, now, at, color, 1.02, 1.7, true);
                stamp(seed, at, now, 18, .22, .40, 3);
            }
            case SogiitaEffects.FIVE -> {
                for (int i = 0; i < 5; ++i) {   // one of each colour, over their heads
                    double a = 2 * Math.PI * (i + r.uniform(-.2, .2)) / 5;
                    puff(seed + i, now + .09 * i, at.add(Math.cos(a) * 1.9, 2.2 + r.uniform(0, 1.2), Math.sin(a) * 1.9), FIVE[i], .74, 1.4, false);
                }
            }
            default -> {
            }
        }
    }

    private static void burst(Burst b, Vec3d at, double now, long seed, Floor floor) {
        Dust dust = new Dust(seed, floor);
        Stones stones = new Stones(seed + 1, SogiitaBrush.EARTH, floor);
        b.out(dust, stones, at, now, seed + 2);
        add(dust);
        add(stones);
    }

    /** What the smoke of a blow raises under it, and a few stones it carries; earth: it tears them off the ground. */
    private static void raise(long seed, double now, Curve axis, Vec3d d, int puffs, int rocks, double slow, double fast, boolean earth) {
        Floor floor = new Floor(axis.at(0).y - .8);
        Dust dust = new Dust(seed, floor);
        Stones stones = new Stones(seed + 1, earth ? SogiitaBrush.EARTH : SogiitaBrush.DARK_STONE, floor);
        SogiitaBrush.alongGround(dust, seed + 2, now, axis, puffs, 9, .4, .7, .45, .95);
        Rand r = new Rand(seed + 3);
        Vec3d s = UP.crossProduct(d).normalize();
        for (int i = 0; i < rocks; ++i) {
            double t = r.uniform(.1, 1);
            Vec3d c = axis.at(t);
            double g = floor.at(c.x, c.z);
            if (earth && !(c.y - g < 3)) {
                continue;
            }
            c = earth ? new Vec3d(c.x, g + .3 * (c.y - g), c.z) : c.add(r.gauss() * .35, r.gauss() * .35, r.gauss() * .35);
            stones.add(now - Math.log(1 - .97 * t) / 9, c, s.multiply(r.gauss() * 2.4).add(d.multiply(r.uniform(slow, fast))).add(0, r.uniform(1.5, 5.5), 0),
                    earth ? r.uniform(.04, .10) : r.uniform(.03, .08), .3);
        }
        add(dust);
        add(stones);
    }

    /** Both fists on the ground: the smoke runs along it in three furrows and lifts it as it passes. */
    private static void chop(EntitySogiita e, long seed, double now, int color, Vec3d at, Vec3d f) {
        Vec3d p = at.add(f.multiply(1.5)).add(0, .42, 0);
        Floor floor = new Floor(at.y);
        Dust dust = new Dust(seed, floor);
        Stones stones = new Stones(seed + 1, SogiitaBrush.EARTH, floor);
        double[][] ways = { { 0, 7, 46 }, { -19, 5.6, 34 }, { 19, 5.6, 34 } };
        for (int k = 0; k < 3; ++k) {
            double a = Math.toRadians(ways[k][0]), l = ways[k][1];
            Vec3d d = new Vec3d(f.x * Math.cos(a) + f.z * Math.sin(a), 0, f.z * Math.cos(a) - f.x * Math.sin(a));
            Curve axis = t -> {   // it follows the ground
                Vec3d c = p.add(d.multiply(l * t));
                return new Vec3d(c.x, floor.slope(c.x, c.z) + .42 + .22 * t, c.z);
            };
            Cloud c = new Cloud(seed + 4 + k, now + .012 * k, axis, t -> .34 + .42 * Math.pow(t, .6) * SogiitaBrush.rounded(t), (int) ways[k][2], SogiitaSmoke.tones(color));
            c.quick = 7.5;
            c.floor = floor;
            add(c.lasts(.16, .60, .45));
            SogiitaBrush.alongGround(dust, seed + 8 + k, now, axis, 34, 7.5, .45, .35, .35, .70);
            Rand r = new Rand(seed + 12 + k);
            for (int i = 0; i < 12; ++i) {
                double t = r.uniform(.05, .95);
                Vec3d q = axis.at(t);
                stones.add(now - Math.log(1 - .97 * t) / 7.5, q.add(0, -.32 - .22 * t, 0), d.multiply(r.uniform(.5, 3)).add(UP.crossProduct(d).multiply(r.gauss() * 1.1)).add(0, r.uniform(2.5, 6.5), 0),
                        r.uniform(.05, .13), .5);
            }
        }
        new Burst(20, 3.2, 12).out(dust, stones, p.add(0, -.42, 0), now, seed + 15);
        add(dust);
        add(stones);
    }

    /** His fist on the ground: a ring of smoke runs out all around him, up to nine blocks (EntitySogiita.tickRing: the same speed). */
    private static void ring(long seed, double now, int color, Vec3d at, Place p) {
        Floor floor = new Floor(at.y);
        DoubleUnaryOperator size = x -> .56 + .040 * x;
        add(new Ring(seed, now, at, x -> 1.5 + 13 * x, SogiitaSmoke.tones(color), 92, size, 1.15, .60, .42, 90, floor));
        Dust dust = new Dust(seed + 1, floor);
        Stones stones = new Stones(seed + 2, SogiitaBrush.EARTH, floor);
        new Burst(30, 5.4, .35, .65, .62, 20, 1.2, 4.2, 3, 7, .13).out(dust, stones, p.point(-.340, -.745, 0), now, seed + 3);
        Rand r = new Rand(seed + 4);
        for (int i = 0; i < 150; ++i) {   // what the ring raises as it goes by, and drags along
            double q = 9.2 * Math.sqrt(r.uniform(.05, 1)), b = r.uniform(0, 2 * Math.PI), c = Math.cos(b), s = Math.sin(b), t = now + (q - 1.5) / 13, go = r.uniform(3.5, 7.5);
            double y = floor.slope(at.x + c * q, at.z + s * q);
            dust.add(t, new Vec3d(at.x + c * (q - .5), y + .12, at.z + s * (q - .5)), new Vec3d(c * go, r.uniform(.1, .5), s * go), r.uniform(.50, .95), r.uniform(.6, 1), r.uniform(.34, .56), .7, 3.4, .12);
            if (r.next() < .22) {
                go = r.uniform(1, 4);
                stones.add(t, new Vec3d(at.x + c * q, y + .1, at.z + s * q), new Vec3d(c * go, r.uniform(2.5, 6), s * go), r.uniform(.04, .12), .5);
            }
        }
        add(dust);
        add(stones);
    }

}
