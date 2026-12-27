package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroMotion;
import cn.academy.ability.vanilla.hydrohand.HydroMotion.Aim;
import cn.academy.ability.vanilla.hydrohand.HydroMotion.Blow;
import cn.academy.ability.vanilla.hydrohand.HydroMotion.Head;
import cn.academy.ability.vanilla.hydrohand.HydroMotion.Path;
import cn.academy.ability.vanilla.hydrohand.HydroMotion.V3;
import cn.academy.ability.vanilla.hydrohand.skill.HydroDrill;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import static cn.academy.ability.vanilla.hydrohand.HydroMotion.*;

/**
 * The water currents of one player (client only), held by his EntitySerpents: what each does, as the approved
 * animatics show it (POWER_DESIGN.md § 9.6). On its orbit round him, or on a job: out of the bucket, a blow (A from
 * the side, B from above, C from the ground, D the whip), the armour's spiral, the vortex's ring, the drill, the ball,
 * the flight to a typhoon, back into the bucket, falling apart. The jobs follow HydroData (armour, vortex, drill, ball)
 * and the server's messages (HydroEffects: blows, typhoon, the ball's return).
 * <p>
 * Positions in the sheets' frame (x, y level, z up) with the world's axes, round the player's feet (the currents go
 * with him, running or not); what is left in the world (hits, drops, wet ground) in the world's coordinates of that
 * frame. When a job ends, the body of the current still lies along the way it came (Current.past) until it has swum
 * on: nothing jumps when it settles on its orbit.
 */
public final class Currents {

    public static final int END_DISMISS = 1, END_COLLAPSE = 2;
    private static final double DT = 1 / 240.0;
    /** Seconds the way of a settled current is kept for its body (longer than any body takes to swim past it). */
    private static final double PAST = 5.0;

    final PlayerEntity player;
    /** The summon's own turn of the orbits (radians): no current has to swim all the way round. */
    double phase;
    final Current[] cur = new Current[MAX];
    /** Where the currents follow the player (the sheets' frame, world): his feet, this frame. */
    V3 follow;
    /** The partial tick of the frame being drawn. */
    float partial;
    /** Drops thrown into the world: {t0, x, y, z, vx, vy, vz, r, life, floor}. */
    final List<double[]> drops = new ArrayList<>();
    final List<Fx> fx = new ArrayList<>();
    /** The end of the currents: how, since when (client time, -1: out). */
    public int endKind;
    public double endStart = -1;
    private double overSince = -1, sphereZeroSince = -1, thrownAt = -100;
    private int seeds;

    static final class Current {
        final int k;
        boolean alive;
        Job job;
        /** The way its last job brought it to its orbit, until pastEnd, known from pastFrom (null: none recent). */
        Head past;
        double pastEnd, pastFrom = -1e9;

        Current(int k) {
            this.k = k;
        }
    }

    public Currents(PlayerEntity player) {
        this.player = player;
        for (int k = 0; k < MAX; ++k) {
            cur[k] = new Current(k);
        }
        follow = feet(1);
    }

    // ---------------------------------------------------------------- the frames

    static V3 sheet(Vec3d p) {
        return v(p.x, -p.z, p.y);
    }

    static Vec3d mc(V3 p) {
        return new Vec3d(p.x, p.z, -p.y);
    }

    V3 feet(float pt) {
        return sheet(player.getLerpedPos(pt));
    }

    /** The way the player faces (head), level, in the sheets' frame. */
    V3 facing() {
        double yaw = Math.toRadians(player.getHeadYaw());
        return v(-Math.sin(yaw), -Math.cos(yaw), 0);
    }

    /** The turn of the sheets' frame (whose player faces -y) to the way he faces. */
    double psiFacing() {
        V3 f = facing();
        return Math.atan2(f.y, f.x) + Math.PI / 2;
    }

    /** The bucket's mouth in the player's right hand, round the follow point. */
    V3 mouth() {
        double yaw = Math.toRadians(player.getBodyYaw());
        V3 f = v(-Math.sin(yaw), -Math.cos(yaw), 0), right = f.cross(V3.Z);
        return feet(partial).sub(follow).add(right, 0.38).add(f, 0.42).add(0, 0, 0.95);
    }

    /**
     * The follow point at the time (once a frame): the player's feet as drawn. Not smoothed: what turns round him goes
     * with him at once (a spring after him let him run through his own currents).
     */
    public void frame(double t, float pt) {
        partial = pt;
        follow = feet(pt);
    }

    /** The time (seconds, the game's: it stops with the game), and the ground under a point; the offline previews set theirs. */
    public static java.util.function.DoubleSupplier clock = cn.lambdalib2.util.GameTimer::getTime;
    public static java.util.function.ToDoubleFunction<V3> ground = Currents::groundUnder;

    static double floor(V3 p) {
        return ground.applyAsDouble(p);
    }

    /** The ground's height under a point (world, the sheets' frame), up to 6 blocks down. */
    private static double groundUnder(V3 p) {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) {
            return p.z - 6;
        }
        Vec3d from = mc(p).add(0, 0.2, 0);
        HitResult hit = w.raycast(new RaycastContext(from, from.add(0, -6.2, 0), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, net.minecraft.block.ShapeContext.absent()));
        return hit.getType() == HitResult.Type.MISS ? p.z - 6 : hit.getPos().y;
    }

    List<V3> world(List<V3> local) {
        List<V3> out = new ArrayList<>(local.size());
        for (V3 p : local) {
            out.add(p.add(follow));
        }
        return out;
    }

    private Current free(V3 near) {
        Current best = null;
        double bd = Double.MAX_VALUE;
        for (Current c : cur) {
            if (c.alive && c.job == null) {
                double d = near == null ? -c.k : orbitPoint(c.k, slot(c.k, now(), phase)).dist(near);
                if (d < bd) {
                    bd = d;
                    best = c;
                }
            }
        }
        return best;
    }

    private List<Current> home() {
        List<Current> l = new ArrayList<>();
        for (Current c : cur) {
            if (c.alive && c.job == null) {
                l.add(c);
            }
        }
        return l;
    }

    static double now() {
        return clock.getAsDouble();
    }

    // ---------------------------------------------------------------- following HydroData

    /** Out of the bucket: all the currents (summoned) or none (already out when first seen). */
    public void start(HydroData data, boolean summoned) {
        double t = now();
        endStart = -1;
        int n = Math.min(MAX, data.total);
        for (Current c : cur) {
            c.alive = c.k < n;
            c.job = null;
            c.past = null;
        }
        if (summoned) {
            summon(t, n);
        } else {
            phase = new Random(player.getId()).nextDouble() * TAU;
        }
    }

    /**
     * Each leaves the bucket in turn; the order and the summon's turn of the orbits are chosen so that none swims too
     * far round the player (animatic.py serpents_setup()).
     */
    private void summon(double t, int n) {
        V3 p0 = mouth();
        double[][][] turns = new double[36][n][n];
        double[] o = new double[2];
        for (int step = 0; step < 36; ++step) {
            for (int j = 0; j < n; ++j) {
                for (int k = 0; k < n; ++k) {
                    swimOut(k, p0, t + 0.25 + 0.3 * j, TAU * step / 36, o);
                    turns[step][j][k] = o[1];
                }
            }
        }
        int[] order = new int[n], best = new int[n];
        for (int i = 0; i < n; ++i) {
            order[i] = i;
        }
        double[] bestScore = { Double.MAX_VALUE };
        int[] bestStep = { 0 };
        permute(order, 0, p -> {
            for (int step = 0; step < 36; ++step) {
                double mx = 0, sum = 0;
                for (int j = 0; j < p.length; ++j) {
                    double a = turns[step][j][p[j]];
                    mx = Math.max(mx, a);
                    sum += a;
                }
                double score = mx + 0.3 * sum;
                if (score < bestScore[0]) {
                    bestScore[0] = score;
                    bestStep[0] = step;
                    System.arraycopy(p, 0, best, 0, p.length);
                }
            }
        });
        phase = TAU * bestStep[0] / 36;
        for (int j = 0; j < n; ++j) {
            Current c = cur[best[j]];
            c.alive = true;
            c.job = new Emerge(c, p0, t + 0.25 + 0.3 * j);
        }
    }

    interface Visit {
        void accept(int[] p);
    }

    static void permute(int[] a, int i, Visit visit) {
        if (i >= a.length) {
            visit.accept(a);
            return;
        }
        for (int j = i; j < a.length; ++j) {
            int x = a[i];
            a[i] = a[j];
            a[j] = x;
            permute(a, i + 1, visit);
            a[j] = a[i];
            a[i] = x;
        }
    }

    /** Every tick: as many currents as the player has, doing what his skills do. */
    public void tick(HydroData data) {
        double t = now();
        if (endStart >= 0) {
            return;
        }
        if (!data.active) {
            return;
        }
        for (Current c : cur) {
            if (c.past != null && t - c.pastEnd > PAST) {
                c.past = null;
            }
            if (c.job != null && c.job.over(t)) {
                Job old = c.job, next = old.next(t);
                if (old.lost()) {
                    c.alive = false;
                }
                if (next == null) {
                    settle(c, old, t);
                } else {
                    c.job = next;
                }
            }
        }
        int want = Math.min(MAX, data.total), have = 0;
        for (Current c : cur) {
            if (c.alive && (c.job == null || !c.job.lost())) {
                ++have;
            }
        }
        if (have < want) {               // more water (a new bucket): out of the bucket
            int j = 0;
            V3 p0 = mouth();
            for (Current c : cur) {
                if (!c.alive && have < want) {
                    c.alive = true;
                    c.job = new Emerge(c, p0, t + 0.15 + 0.3 * j++);
                    ++have;
                }
            }
            overSince = -1;
        } else if (have > want) {        // water lost (a few ticks later than the jobs that lose it, if any)
            if (overSince < 0) {
                overSince = t;
            } else if (t - overSince > 0.3) {
                for (int pass = 0; pass < 3 && have > want; ++pass) {
                    for (int k = MAX - 1; k >= 0 && have > want; --k) {
                        Current c = cur[k];
                        boolean pick = c.alive && switch (pass) {
                            case 0 -> c.job instanceof InBall;
                            case 1 -> c.job == null;
                            default -> c.job == null || !c.job.lost();
                        };
                        if (pick) {
                            c.alive = false;
                            c.job = null;
                            c.past = null;
                            --have;
                        }
                    }
                }
                overSince = -1;
            }
        } else {
            overSince = -1;
        }
        flags(data, t);
    }

    /** A job is over: the current is on its orbit again, its body still along the way it came (none if it is gone). */
    private void settle(Current c, Job old, double t) {
        c.job = null;
        if (old.lost() || old.hidden(t)) {
            c.past = null;
            return;
        }
        double from = old.from();
        c.past = fullHead(old);
        c.pastFrom = from;
        c.pastEnd = t;
    }

    /** Where current c is on its orbit, after the way its last job brought it there: its body lies along both. */
    Head orbitHead(Current c) {
        Head orbit = onOrbit(c.k, phase), past = c.past;
        double end = c.pastEnd;
        return past == null ? orbit : t -> t < end ? past.at(t) : orbit.at(t);
    }

    /** From when that way is known (a body's trail stops there: before, the current was in the bucket...). */
    double orbitFrom(Current c) {
        return c.past == null ? -1e9 : c.pastFrom;
    }

    /** Job j's head, after the way its current came before it (for the jobs that leave from the orbit). */
    Head fullHead(Job j) {
        Head past = j.c.past;
        double end = j.c.pastEnd;
        return past == null ? j::head : t -> t < end ? past.at(t) : j.head(t);
    }

    private <J extends Job> List<J> jobs(Class<J> type) {
        List<J> l = new ArrayList<>();
        for (Current c : cur) {
            if (c.alive && type.isInstance(c.job)) {
                l.add(type.cast(c.job));
            }
        }
        return l;
    }

    private void flags(HydroData data, double t) {
        // the armour: one current winds round him
        List<Armour> armour = jobs(Armour.class);
        armour.removeIf(a -> a.tOff < Double.MAX_VALUE);
        if (data.armor && armour.isEmpty()) {
            Current c = free(null);
            if (c != null) {
                c.job = new Armour(c, t);
            }
        } else if (!data.armor) {
            armour.forEach(a -> a.release(t));
        }
        // the vortex: three currents spin out to a ring
        List<Vortex> vortex = jobs(Vortex.class);
        vortex.removeIf(a -> a.tR < Double.MAX_VALUE);
        if (data.vortex && vortex.isEmpty()) {
            int j = 0;
            for (Current c : home()) {
                if (j < 3) {
                    c.job = new Vortex(c, j++, t);
                }
            }
        } else if (!data.vortex) {
            vortex.forEach(a -> a.release(t));
        }
        // the drill: one current flies to the aimed block
        List<Drill> drill = jobs(Drill.class);
        drill.removeIf(a -> a.tR < Double.MAX_VALUE);
        if (data.drill && drill.isEmpty()) {
            Current best = null;
            double bd = Double.MAX_VALUE, psi = psiFacing();
            for (Current c : home()) {
                double d = length(swimTo(c.k, t + 0.1, phase, Math.toRadians(235) + psi, Math.toRadians(305) + psi).arc);
                if (d < bd) {
                    bd = d;
                    best = c;
                }
            }
            if (best != null) {
                best.job = new Drill(best, t);
            }
        } else if (!data.drill) {
            drill.forEach(a -> a.release(t));
        }
        if (data.drill) {
            for (Drill d : jobs(Drill.class)) {
                d.tick(t);
            }
        }
        // the ball: the currents pour into it in front of him
        List<Dive> dives = jobs(Dive.class);
        if (data.sphere > 0) {
            sphereZeroSince = -1;
            if (dives.isEmpty()) {
                ball(t, data.sphere);
            }
        } else if (!dives.isEmpty()) {
            if (sphereZeroSince < 0) {
                sphereZeroSince = t;
            }
            if (t - thrownAt < 1.0) {           // thrown: they are in the ball, flying
                for (Dive d : dives) {
                    d.c.job = new InBall(d.c, t);
                }
            } else if (t - sphereZeroSince > 0.25) {   // let go before it was thrown: they swim home from it
                for (Dive d : dives) {
                    d.c.job = new Home(d.c, ballAt(), t, 3.0, 5.5);
                }
            }
        }
    }

    // ---------------------------------------------------------------- the server's messages

    /** Serpent Strike: a current strikes the target with blow `kind`, hitting in hitTicks. */
    public void strike(Entity target, int kind, int hitTicks) {
        double t = now(), tHit = t + hitTicks / 20.0;
        Aim aim = aim(target);
        Current best = null;
        double bd = Double.MAX_VALUE;
        for (Current c : home()) {
            double d = swimCost(c.k, kind, t, phase, aim);
            if (d < bd) {
                bd = d;
                best = c;
            }
        }
        if (best == null) {
            hitOnly(target, tHit, 1.0);
            return;
        }
        Blow b = HydroMotion.blow(best.k, kind, phase, aim, tHit, t, ++seeds);
        best.job = new Strike(best, b, target, false, 2);
    }

    /** Hydra Rush: the currents strike in turn, gap ticks apart, each with a different blow if it can. */
    public void rush(Entity target, String kinds, int firstTicks, int gapTicks) {
        double t = now();
        Aim aim = aim(target);
        List<Current> free = home();
        int n = Math.min(kinds.length(), free.size());
        if (n == 0) {
            for (int j = 0; j < kinds.length(); ++j) {
                hitOnly(target, t + (firstTicks + gapTicks * j) / 20.0, 0.6);
            }
            return;
        }
        double[] hits = new double[n];
        for (int j = 0; j < n; ++j) {
            hits[j] = t + (firstTicks + gapTicks * j) / 20.0;
        }
        int[] kindOf = new int[n];
        for (int j = 0; j < n; ++j) {
            kindOf[j] = kindIndex(kinds.charAt(j));
        }
        // who strikes when, with which blow: the shortest swims (animatic2.py rush_setup())
        double[][][] cost = new double[n][n][4];
        for (int i = 0; i < n; ++i) {
            for (int j = 0; j < n; ++j) {
                for (int kd = 0; kd < 4; ++kd) {
                    cost[i][j][kd] = swimCost(free.get(i).k, kd, Math.max(t, hits[j] - 0.35), phase, aim);
                }
            }
        }
        int[] who = new int[n], kindOrder = kindOf.clone(), bestWho = new int[n], bestKinds = kindOf.clone();
        for (int i = 0; i < n; ++i) {
            who[i] = i;
        }
        double[] bestCost = { Double.MAX_VALUE };
        permute(who, 0, p -> permute(kindOrder, 0, q -> {
            double s = 0;
            for (int j = 0; j < p.length; ++j) {
                s += cost[p[j]][j][q[j]];
            }
            if (s < bestCost[0] - 1e-9) {
                bestCost[0] = s;
                System.arraycopy(p, 0, bestWho, 0, p.length);
                System.arraycopy(q, 0, bestKinds, 0, q.length);
            }
        }));
        for (int j = 0; j < n; ++j) {
            Current c = free.get(bestWho[j]);
            Blow b = HydroMotion.blow(c.k, bestKinds[j], phase, aim, hits[j], t, ++seeds);
            c.job = new Strike(c, b, target, true, 40 + j);
        }
        for (int j = n; j < kinds.length(); ++j) {
            hitOnly(target, t + (firstTicks + gapTicks * j) / 20.0, 0.6);
        }
    }

    private Aim aim(Entity target) {
        V3 to = sheet(target.getLerpedPos(partial)).sub(follow);
        return Aim.of(to, target.getWidth(), target.getHeight());
    }

    /** A hit without a current to show it (none free here): only its splash. */
    private void hitOnly(Entity target, double tHit, double scale) {
        V3 at = sheet(target.getPos()).add(0, 0, target.getHeight() * 0.6), d = at.sub(feet(1)).level().norm();
        fx.add(new Burst(at, d, scale, tHit, ++seeds, scale < 1 ? 5 : 6, scale < 1 ? 8 : 14, scale < 1 ? 0.4 : 0.5));
    }

    /** Hydro Sphere thrown: the currents in the ball fly with it. */
    public void thrown() {
        thrownAt = now();
    }

    /** The ball burst at `from`: count currents come back from it, the rest of its water is lost. */
    public void returnFrom(Vec3d from, int count, int ticks) {
        double t = now();
        List<InBall> in = jobs(InBall.class);
        V3 p = sheet(from);
        int j = 0;
        for (InBall b : in) {
            if (j < count) {
                b.c.job = new Return(b.c, p, t + 0.30 + 0.08 * j, j);
                ++j;
            } else {
                b.c.alive = false;
                b.c.job = null;
                b.c.past = null;
            }
        }
    }

    /** Typhoon: count currents fly to the point (on the ground, world) and become its spout in ticks; they are lost. */
    public void typhoon(Vec3d to, int count, int ticks, float radius) {
        double t = now(), tSpout = t + ticks / 20.0;
        V3 spot = sheet(to);
        V3 local = spot.sub(follow);
        double psi = Math.atan2(local.y, local.x) + Math.PI / 2;
        List<Current> free = home();
        free.sort((a, b) -> Double.compare(
                length(swimTo(a.k, t, phase, Math.toRadians(235) + psi, Math.toRadians(305) + psi).arc),
                length(swimTo(b.k, t, phase, Math.toRadians(235) + psi, Math.toRadians(305) + psi).arc)));
        for (int j = 0; j < Math.min(count, free.size()); ++j) {
            Current c = free.get(j);
            c.job = new ToTyphoon(c, j, spot, psi, t + 0.12 * j, tSpout, radius / 3.0);
        }
    }

    /** The armour turned a blow away, coming along `came` (the sheets' frame). */
    public void parry(V3 came) {
        for (Armour a : jobs(Armour.class)) {
            a.parry(now(), came.norm());
            return;
        }
    }

    /** The vortex hit something at `at` (world, the sheets' frame). */
    public void vortexHit(V3 at) {
        V3 local = at.sub(follow);
        double a = Math.atan2(local.y, local.x);
        V3 T = v(-Math.sin(a), Math.cos(a), 0);
        V3 c = follow.add(R6 * Math.cos(a), R6 * Math.sin(a), Math.max(0.4, Math.min(2.0, local.z))).add(T, -0.2);
        fx.add(new Burst(c, T, 0.6, now(), ++seeds, 5, 10, 0.45));
    }

    /**
     * The currents end: back into the bucket (dismissed) or falling apart. Those flying to a typhoon keep flying: that
     * water is spent there (a typhoon cast with the last three currents ends them as it starts).
     */
    public void end(int kind) {
        double t = now();
        endKind = kind;
        endStart = t;
        for (Current c : cur) {
            if (c.alive && c.job != null && c.job.lost() && !c.job.over(t)) {
                continue;
            }
            if (!c.alive || c.job != null && (c.job.hidden(t) || c.job.lost())) {
                c.alive = false;
                c.job = null;
                c.past = null;
                continue;
            }
            Job old = c.job;
            Head was = old == null ? orbitHead(c) : fullHead(old);
            double from = old == null ? orbitFrom(c) : old.from();
            double len = old == null ? BODY : old.bodyLength(t);
            c.job = kind == END_DISMISS ? new IntoBucket(c, was, from, len, t) : new Collapse(c, was, from, len, t);
        }
    }

    /** Whether the end is over (nothing left to draw). */
    public boolean ended(double t) {
        if (endStart < 0) {
            return false;
        }
        for (Current c : cur) {
            if (c.alive && c.job != null && !c.job.over(t)) {
                return false;
            }
        }
        return fx.isEmpty() && drops.isEmpty();
    }

    // ---------------------------------------------------------------- drawing

    /** Draws the currents and what they left at time t (frame() done). */
    public void draw(Water.Sink s, double t) {
        for (Current c : cur) {
            if (!c.alive) {
                continue;
            }
            if (c.job == null) {
                s.rope(world(trail(orbitHead(c), t, BODY, orbitFrom(c), DT)), t, c.k, 1, Water.DEFAULT);
            } else if (!c.job.hidden(t)) {
                c.job.draw(s, t);
            }
        }
        for (Iterator<Fx> it = fx.iterator(); it.hasNext(); ) {
            if (!it.next().draw(s, t)) {
                it.remove();
            }
        }
        for (Iterator<double[]> it = drops.iterator(); it.hasNext(); ) {
            double[] e = it.next();
            double a = t - e[0];
            if (a > e[8]) {
                it.remove();
                continue;
            }
            if (a < 0) {
                continue;
            }
            V3 v0 = v(e[4], e[5], e[6]);
            V3 p = v(e[1], e[2], e[3]).add(v0, a).add(0, 0, 0.5 * G * a * a);
            if (p.z < e[9] + 0.02) {
                continue;
            }
            V3 vn = v0.add(0, 0, G * a);
            s.drop(p, e[7], vn.len() > 1e-6 ? vn.norm() : V3.Z, 1.2 + 0.08 * Math.min(8.0, vn.len()));
        }
    }

    void throwDrop(double t0, V3 p, V3 vel, double r, double life, double floor) {
        drops.add(new double[] { t0, p.x, p.y, p.z, vel.x, vel.y, vel.z, r, life, floor });
    }

    // ---------------------------------------------------------------- the jobs

    abstract class Job {
        final Current c;
        final double start;

        Job(Current c, double start) {
            this.c = c;
            this.start = start;
        }

        /** The head round the follow point at t. */
        abstract V3 head(double t);

        abstract boolean over(double t);

        /** The current is gone when it is over. */
        boolean lost() {
            return false;
        }

        /** Not drawn (in the ball, in the bucket). */
        boolean hidden(double t) {
            return false;
        }

        /** The job after this one (null: on its orbit). */
        Job next(double t) {
            return null;
        }

        /** What held it ended (the armour taken off...). */
        void release(double t) {}

        double bodyLength(double t) {
            return BODY;
        }

        /**
         * From when the trail of its body may go back: for a job leaving from the orbit, as far as the way before it
         * is known; one coming out of something (the bucket, the ball, a splash) starts there (its own start).
         */
        double from() {
            return orbitFrom(c);
        }

        void draw(Water.Sink s, double t) {
            s.rope(world(trail(fullHead(this), t, bodyLength(t), from(), DT)), t, c.k, 1, Water.DEFAULT);
        }
    }

    /** Out of the bucket: up like a jet, round the player to its place (animatic.py spiral_out()). */
    final class Emerge extends Job {
        final V3 p0;
        final double tArr;
        final Head h;
        final int seed;

        Emerge(Current c, V3 p0, double tk) {
            super(c, tk);
            this.p0 = p0;
            double[] o = new double[2];
            List<V3> pts = swimOut(c.k, p0, tk, phase, o);
            tArr = o[0];
            h = way(new double[] { -1e9, tk, tArr }, new Head[] { still(p0), leg(pts, tk, tArr, 5.0, orbitSpeed(c.k)),
                    onOrbit(c.k, phase) });
            seed = ++seeds;
        }

        @Override
        V3 head(double t) {
            return h.at(t);
        }

        @Override
        boolean over(double t) {
            return t > tArr + 0.05;
        }

        @Override
        boolean hidden(double t) {
            return t < start;
        }

        @Override
        double from() {
            return start;
        }

        @Override
        void draw(Water.Sink s, double t) {
            s.rope(world(trail(h, t, BODY, start, DT)), t, c.k, 1, Water.DEFAULT);
            double age = t - start;
            V3 m = p0.add(follow);
            if (age < 0.16) {      // the jet: a knot of foam at the mouth as the current springs out
                for (int i = 0; i < 4; ++i) {
                    double a = TAU * i / 4 + c.k;
                    s.ball(m.add(0.05 * Math.cos(a), 0.05 * Math.sin(a), 0.03 + 0.25 * age), 0.045 * (1 - age / 0.16));
                }
            }
            s.fallingDrops(m.add(0, 0, 0.04), age, 10 + c.k + seed, 4, 2.2, 1.2, 2.5, 0.007, 0.013, null, 0.7, follow.z);
        }
    }

    /** Swims home from p0 (round the follow point), leaving at t0. */
    final class Home extends Job {
        final Head h;
        final double tArr;

        Home(Current c, V3 p0, double t0, double v0, double speed) {
            super(c, t0);
            double[] ta = new double[1];
            h = HydroMotion.home(p0, c.k, t0, phase, v0, speed, 0.4, ta);
            tArr = ta[0];
        }

        @Override
        V3 head(double t) {
            return h.at(t);
        }

        @Override
        boolean over(double t) {
            return t >= tArr;
        }

        @Override
        double from() {
            return start;
        }

        @Override
        void draw(Water.Sink s, double t) {
            s.rope(world(trail(h, t, BODY, start, DT)), t, c.k, 1, Water.DEFAULT);
        }
    }

    /** A blow (Serpent Strike, Hydra Rush): its way follows the target if it moves. */
    final class Strike extends Job {
        final Blow b;
        final Entity target;
        final boolean rush;
        final int seed;
        /** The target's feet when planned, and as it is (round the follow point). */
        final V3 planned;
        V3 delta = V3.ZERO;
        boolean hit;
        int sprayed;

        Strike(Current c, Blow b, Entity target, boolean rush, int seed) {
            super(c, b.dep);
            this.b = b;
            this.target = target;
            this.rush = rush;
            this.seed = seed + seeds * 7;
            planned = b.feet;
        }

        /** How much the way follows the target: none on the orbit, all when it hits. */
        double anchor(double t) {
            if (t <= b.dep || t >= b.back) {
                return 0;
            }
            if (t < b.hit) {
                return ease((t - b.dep) / Math.max(1e-3, b.hit - b.dep));
            }
            return t < b.out ? 1 : 1 - ease((t - b.out) / Math.max(1e-3, b.back - b.out));
        }

        @Override
        V3 head(double t) {
            return b.head.at(t).add(delta, anchor(t));
        }

        @Override
        boolean over(double t) {
            return t >= b.arr;
        }

        @Override
        double bodyLength(double t) {
            return rush ? BODY + (STRETCH[b.kind] - 1.2) * bump(t, b.dep + 0.15, b.back, 0.15)
                    : BODY + STRETCH[b.kind] * bump(t, b.dep + 0.05, b.out, 0.1);
        }

        @Override
        void draw(Water.Sink s, double t) {
            if (target.isAlive() && t < b.out) {
                delta = sheet(target.getLerpedPos(partial)).sub(follow).sub(planned);
            }
            super.draw(s, t);
            if (!hit && t >= b.hit) {
                hit = true;
                V3 at = b.at.add(delta).add(follow);
                fx.add(rush ? new Burst(at, b.axis, 0.6, b.hit, seed, 5, 8, 0.4) : new Burst(at, b.axis, 1.0, b.hit, seed, 6, 14, 0.5));
            }
            while (sprayed < b.spray.size() && b.spray.get(sprayed)[0] <= t) {
                double[] e = b.spray.get(sprayed++);
                V3 p = v(e[1], e[2], e[3]).add(delta, anchor(e[0])).add(follow);
                throwDrop(e[0], p, v(e[4], e[5], e[6]), e[7], 0.5, b.feet.add(delta).add(follow).z);
            }
        }
    }

    // ---------------------------------------------------------------- Aqua Armor (5C)

    static final double W_ARM = TAU / 1.1;

    /**
     * One current winds round the player from his feet to over his head, a spiral to its very head, and turns round
     * him like a turnstile; taken off, it slows down, unwinds from the top and swims home (animatic2.py armour).
     */
    final class Armour extends Job {
        final double tArm, tOn;
        final Path P;
        final double sSlot, sC0, lP;
        final List<V3> coil;
        /** Once taken off: when it lets go, its way out and home (in the coil's turning frame). */
        double tOff = Double.MAX_VALUE, a2 = Double.MAX_VALUE, b2 = Double.MAX_VALUE, tQ, tArr, rel;
        Path all;
        double lOut;
        V3 qOut;
        List<V3> out;

        Armour(Current c, double t) {
            super(c, t);
            tArm = t;
            tOn = t + 1.15;
            int k = c.k;
            double phiS = slot(k, tArm, phase), R = ORBITS[k][1];
            List<V3> tail = orbitArc(k, phiS - BODY / R, phiS, 30);
            coil = new ArrayList<>(281);
            for (int i = 0; i <= 280; ++i) {
                double u = i / 280.0, a = 0.4 + TAU * 3.5 * u, rz = 1.0 - 0.25 * smooth(0.82, 1.0, u);
                coil.add(v(0.66 * rz * Math.cos(a), 0.66 * rz * Math.sin(a), 0.12 + (2.4 - 0.12) * u));
            }
            V3 h0 = coil.get(0), o = orbitPoint(k, phiS);
            double phi1 = unwrapFrom(Math.atan2(h0.y, h0.x), phiS + 0.6), r0 = Math.hypot(o.x, o.y), r1 = Math.hypot(h0.x, h0.y);
            List<V3> dive = new ArrayList<>(51);
            for (int i = 0; i <= 50; ++i) {
                double u = i / 50.0, e = ease(u), phi = phiS + (phi1 - phiS) * u, r = r0 + (r1 - r0) * e;
                dive.add(v(r * Math.cos(phi), r * Math.sin(phi), o.z + (h0.z - o.z) * e));
            }
            // (turned back by its turn when it set out: it turns from where it starts)
            List<V3> p = polyline(tail, dive, coil);
            P = new Path(p);
            sSlot = length(tail);
            sC0 = length(polyline(tail, dive));
            lP = P.length();
            all = P;
        }

        /** How far the coil has turned at t: it speeds up as it closes, slows down as it lets go. */
        double spin(double t) {
            double a1 = tOn - 0.35, b1 = tOn + 0.1;
            double s = W_ARM * ((b1 - a1) * S((t - a1) / (b1 - a1)) + Math.max(0.0, Math.min(t, a2) - b1));
            if (a2 < Double.MAX_VALUE) {
                double u = Math.min(1.0, Math.max(0.0, (t - a2) / (b2 - a2)));
                s += W_ARM * (b2 - a2) * (u - S((t - a2) / (b2 - a2)));
            }
            return s;
        }

        private double S(double x) {
            x = Math.min(1.0, Math.max(0.0, x));
            return x * x * x - x * x * x * x / 2;
        }

        @Override
        void release(double t) {
            if (tOff < Double.MAX_VALUE) {
                return;
            }
            // it starts slowing down now and lets go 0.45 s later, its head out over his shoulder
            a2 = Math.max(t, tOn + 0.1);
            tOff = a2 + 0.45;
            V3 end = coil.get(coil.size() - 1), Tend = end.sub(coil.get(coil.size() - 2)).norm();
            V3 h = Tend.level().norm();
            qOut = v(0.95 * h.x, 0.95 * h.y, 2.25);
            out = bezier(end, end.add(Tend, 0.35), qOut.add(az(qOut), -0.6), qOut, 30);
            lOut = length(out);
            tQ = tOff + lOut / 4.5;
            b2 = tQ;
            double rq = spin(tQ);
            double[] ta = new double[1];
            List<V3> homeW = homeLeg(qOut.rotZ(rq), c.k, tQ, phase, 6.5, 0.4, ta);
            tArr = ta[0];
            List<V3> home = new ArrayList<>(homeW.size());
            for (V3 q : homeW) {
                home.add(q.rotZ(-rq));
            }
            all = new Path(polyline(List.of(P.p), out, home));
            rel = Math.min(0.7, tArr - tOff - 0.1);
            lHome = length(home);
        }

        double lHome;

        /** How far along its way the head is, NaN when on its orbit. */
        double sHead(double t) {
            if (t < tArm || t >= tArr && tOff < Double.MAX_VALUE) {
                return Double.NaN;
            }
            if (t < tOn) {
                return sSlot + progress(lP - sSlot, tArm, tOn, orbitSpeed(c.k), 1.5, t);
            }
            if (t < tOff) {
                return lP;
            }
            if (t < tQ) {
                return lP + progress(lOut, tOff, tQ, 0.5, 6.0, t);
            }
            return lP + lOut + progress(lHome, tQ, tArr, 6.0, orbitSpeed(c.k), t);
        }

        @Override
        V3 head(double t) {
            double s = sHead(t);
            return Double.isNaN(s) ? orbitPoint(c.k, slot(c.k, t, phase)) : all.at(s).rotZ(spin(t));
        }

        @Override
        boolean over(double t) {
            return tOff < Double.MAX_VALUE && t >= tArr;
        }

        @Override
        void draw(Water.Sink s, double t) {
            double sh = sHead(t);
            if (Double.isNaN(sh)) {
                super.draw(s, t);
                return;
            }
            double st = t < tOff ? Math.min(sh - BODY, sC0) : lerp(sC0, sh - BODY, ease((t - tOff) / Math.max(0.05, rel)));
            double turn = spin(t);
            List<V3> pts = window(all, st, sh, (int) (30 + 14 * Math.max(0, sh - st)));
            List<V3> w = new ArrayList<>(pts.size());
            for (V3 p : pts) {
                w.add(p.rotZ(turn).add(follow));
            }
            s.rope(w, t, 3, 1, ARMOUR);
        }

        /** An attack turned away (E06 10m02s): a splash on the coil facing it, a torn bit of water, drops. */
        void parry(double t, V3 came) {
            double turn = spin(t), facing = Math.atan2(-came.y, -came.x);
            V3 best = null;
            double bd = Double.MAX_VALUE;
            for (V3 p : coil) {
                V3 q = p.rotZ(turn);
                double da = Math.abs(((Math.atan2(q.y, q.x) - facing) % TAU + TAU + Math.PI) % TAU - Math.PI);
                double d = da + Math.abs(q.z - 1.3) * 2.0;
                if (d < bd) {
                    bd = d;
                    best = q;
                }
            }
            if (best == null) {
                return;
            }
            V3 radial = best.level().norm(), hit = best.add(radial, 0.06).add(follow);
            fx.add(new Burst(hit, came, 0.30, t, ++seeds, 5, 8, 0.35));
            V3 glance = came.sub(radial.mul(2 * came.dot(radial)));
            V3 outDir = glance.mul(0.7).add(V3.Z, 0.7).norm();
            fx.add(new Torn(hit, outDir.mul(2.6).add(0, 0, 0.6), t, ++seeds, floor(hit)));
        }
    }

    static final Water.Style ARMOUR = new Water.Style();

    static {
        ARMOUR.body(0.08, 0.06, 0.02);
        ARMOUR.end0 = 0.35;
        ARMOUR.end1 = 0.6;
        ARMOUR.flat = 0.6;
        ARMOUR.up = true;
        ARMOUR.flow = 1.0;
    }

    /** A bit of water torn off by a parried blow: it flies out, then falls in drops. */
    final class Torn extends Fx {
        final V3 hit, vb;
        final int seed;
        final double floor;

        Torn(V3 hit, V3 vb, double t0, int seed, double floor) {
            super(t0);
            this.hit = hit;
            this.vb = vb;
            this.seed = seed;
            this.floor = floor;
        }

        @Override
        boolean draw(Water.Sink s, double t) {
            double a = t - t0;
            if (a < 0) {
                return true;
            }
            if (a < 0.28) {
                List<V3> pb = new ArrayList<>();
                for (double f : new double[] { 0, 0.25, 0.5, 0.75, 1 }) {
                    pb.add(hit.add(vb, a * f).add(0, 0, 0.5 * G * (a * f) * (a * f)));
                }
                if (pb.get(4).dist(pb.get(0)) > 0.05) {
                    s.rope(pb, t, 5, 1, TORN);
                }
                return true;
            }
            s.fallingDrops(hit.add(vb, 0.28).add(0, 0, 0.5 * G * 0.28 * 0.28), a - 0.28, seed, 5, 1.2, 0.2, 0.8, 0.008, 0.014,
                    null, 0.8, floor);
            return a < 1.1;
        }
    }

    static final Water.Style TORN = new Water.Style().body(0.03, 0.02, 0.012);

    // ---------------------------------------------------------------- Serpent Vortex (6A)

    static final double R6 = 2.4, W_V = TAU / 0.8, D_UP = 0.5, D_DOWN = 0.7, ARC6 = 2.4 * Math.toRadians(165);
    /** Each current's height in the ring and its tilt. */
    static final double[][] RING = { { 1.15, 0.10 }, { 0.55, 0.12 }, { 1.90, 0.14 } };

    /**
     * Three currents spin out to a ring of 2.4 blocks, at three heights, a turn in 0.8 s, stretched along it (animatic2.py
     * vortex); let go, the ring closes at once (0.7 s, as in the clip) and they whirl on round the player, slowing down
     * until they are over their places (the clip planned its end two turns ahead; the game can't).
     */
    final class Vortex extends Job {
        final int j;
        final double t1;
        /** Let go at tR: the ring closes in D_DOWN, the whirl slows down in dS, over at tEnd. */
        double tR = Double.MAX_VALUE, dS = D_DOWN, tEnd = Double.MAX_VALUE, nextFling;
        final Random rnd;

        Vortex(Current c, int j, double t) {
            super(c, t);
            this.j = j;
            t1 = t;
            nextFling = t + D_UP * 0.6;
            rnd = new Random(++seeds);
        }

        @Override
        void release(double t) {
            if (tR < Double.MAX_VALUE) {
                return;
            }
            // the whirl ahead of the orbit ends a whole number of turns ahead: each current slows down over its place
            tR = Math.max(t, t1 + D_UP);
            double w = W_V - OMEGA, mR = D_UP / 2 + (tR - t1 - D_UP);
            double turns = Math.ceil(w * (mR + D_DOWN / 2) / TAU - 1e-6);
            dS = Math.max(D_DOWN, 2 * (turns * TAU / w - mR));
            tEnd = tR + dS;
        }

        double m(double t) {
            if (t < t1 + D_UP) {
                return ease((t - t1) / D_UP);
            }
            return 1 - ease((t - tR) / D_DOWN);
        }

        double M(double t) {
            if (t < t1) {
                return 0;
            }
            if (t < t1 + D_UP) {
                double u = (t - t1) / D_UP;
                return D_UP * (u * u * u - u * u * u * u / 2);
            }
            if (t < tR) {
                return D_UP / 2 + (t - t1 - D_UP);
            }
            // the whirl's speed falls as 1 - ease over dS
            double u = Math.min(1, (t - tR) / dS);
            return D_UP / 2 + (tR - t1 - D_UP) + dS * (u - (u * u * u - u * u * u * u / 2));
        }

        @Override
        V3 head(double t) {
            double th = slot(c.k, t, phase) + (W_V - OMEGA) * M(t);
            double zv = RING[j][0], tilt = RING[j][1];
            V3 ring = v(R6 * Math.cos(th), R6 * Math.sin(th), zv + tilt * Math.sin(th - Math.toRadians(40 * j)));
            return orbitPoint(c.k, th).lerp(ring, m(t));
        }

        @Override
        boolean over(double t) {
            return t >= tEnd;
        }

        @Override
        double bodyLength(double t) {
            return BODY + (ARC6 - BODY) * m(t);
        }

        @Override
        void draw(Water.Sink s, double t) {
            double m = m(t);
            List<V3> pts = world(trail(fullHead(this), t, bodyLength(t), from(), DT));
            Water.Style st = new Water.Style();
            st.body(0.11 - 0.01 * m, 0.075 - 0.005 * m, 0.025 - 0.005 * m);
            st.a = 0.45 - 0.15 * m;
            st.b = 0.82 + 0.04 * m;
            st.flat = 0.65 - 0.1 * m;
            st.twist = 20 * (1 - m);
            st.uscale = 1.0 - 0.65 * m;
            st.flow = 0.35 + 3.0 * m;
            s.rope(pts, t, c.k, 1, st);
            if (m > 0.6 && pts.size() > 2) {
                Path p = new Path(pts);
                List<V3> even = new ArrayList<>(61);
                for (int i = 0; i <= 60; ++i) {
                    even.add(p.at(p.length() * i / 60));
                }
                s.speedLines(even, c.k, follow);
            }
            // drops flung off the ring (every 0.05 s)
            while (nextFling < Math.min(t, tR + D_DOWN * 0.3)) {
                double tf = nextFling;
                nextFling += 0.05;
                if (m(tf) < 0.3) {
                    continue;
                }
                V3 p = head(tf), T = head(tf + 0.005).sub(p).norm(), radial = p.level().norm();
                V3 vel = T.mul(3.0 + 2.0 * rnd.nextDouble()).add(radial, 2.0 + 1.5 * rnd.nextDouble())
                        .add(0, 0, 0.5 + 1.5 * rnd.nextDouble());
                throwDrop(tf, p.add(follow), vel, 0.012 + 0.010 * rnd.nextDouble(), 0.45, follow.z);
            }
        }
    }

    // ---------------------------------------------------------------- Hydro Drill (9A)

    static final double W9 = 9.0;

    /**
     * One current flies to the aimed block and becomes a cone of twisting currents that bores it: the face wets, water
     * runs down it, chips and spray fly; let go, it is a current again and swims home (animatic2.py drill).
     */
    final class Drill extends Job {
        final double tGo, tA;
        final Head in;
        /** The aimed face (world), its normal (towards the player), the block, since when it bites it. */
        V3 face, n;
        BlockPos block;
        Direction side;
        double bite;
        final V3 basePlanned;
        V3 base;
        double tR = Double.MAX_VALUE, tArr = Double.MAX_VALUE;
        Head out;
        final Random rnd = new Random(++seeds);
        double nextSpray;

        Drill(Current c, double t) {
            super(c, t);
            tGo = t;
            aimFace(t);
            double psi = psiFacing();
            Swim sw = swimTo(c.k, tGo, phase, Math.toRadians(235) + psi, Math.toRadians(305) + psi);
            V3 o = orbitPoint(c.k, sw.phi);
            basePlanned = face.add(n, 0.79).sub(follow);
            base = basePlanned;
            List<V3> pts = polyline(sw.arc, bezier(o, o.add(orbitDir(c.k, sw.phi), 0.7).add(0, 0, 0.2),
                    basePlanned.add(n, 0.9).add(0, 0, 0.25), basePlanned, 60));
            tA = tGo + length(pts) / 7.0;
            in = way(new double[] { -1e9, tGo, tA }, new Head[] { onOrbit(c.k, phase), leg(pts, tGo, tA, orbitSpeed(c.k), 3.0),
                    still(basePlanned) });
            nextSpray = tA;
        }

        /** The face aimed at (the player's look, as far as the drill reaches). */
        void aimFace(double t) {
            MinecraftClient mc = MinecraftClient.getInstance();
            double range = HydroDrill.range(cn.academy.datapart.AbilityData.get(player).getSkillExp(HydroDrill.INSTANCE));
            Vec3d eye = player.getCameraPosVec(partial), look = player.getRotationVec(partial);
            HitResult hit = mc.world == null ? null : mc.world.raycast(new RaycastContext(eye, eye.add(look.multiply(range)),
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
            BlockPos was = block;
            if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK) {
                face = sheet(bh.getPos());
                Vec3d nn = Vec3d.of(bh.getSide().getVector());
                n = sheet(nn);
                block = bh.getBlockPos();
                side = bh.getSide();
            } else {
                face = sheet(eye.add(look.multiply(range)));
                n = sheet(look.multiply(-1)).norm();
                block = null;
            }
            if (block == null || !block.equals(was)) {
                bite = t;
            }
        }

        /** Each tick: the aim, the chips of the block bitten. */
        void tick(double t) {
            if (tR < Double.MAX_VALUE) {
                return;
            }
            aimFace(t);
            base = face.add(n, 0.79).sub(follow);
            if (block != null && t > tA && ((int) (t * 20)) % 3 == 0) {
                MinecraftClient.getInstance().particleManager.addBlockBreakingParticles(block, side);
            }
        }

        @Override
        void release(double t) {
            if (tR < Double.MAX_VALUE) {
                return;
            }
            tR = Math.max(t, tA);
            V3 b2 = base;
            double psi = psiFacing();
            V3 q = v(Math.cos(Math.toRadians(250)), Math.sin(Math.toRadians(250)), 1.5).rotZ(psi);
            List<V3> back = bezier(b2, b2.add(n, 0.9).add(0, 0, 0.3), q.add(az(q), -0.8), q, 60);
            double tQ = tR + length(back) / 6.0;
            double[] ta = new double[1];
            List<V3> home = homeLeg(q, c.k, tQ, phase, 5.5, 0.4, ta);
            tArr = ta[0];
            out = way(new double[] { -1e9, tR, tQ, tArr }, new Head[] { still(b2), leg(back, tR, tQ, 1.0, 6.0),
                    leg(home, tQ, tArr, 6.0, orbitSpeed(c.k)), onOrbit(c.k, phase) });
        }

        double anchor(double t) {
            return ease((t - tGo) / Math.max(1e-3, tA - tGo));
        }

        @Override
        V3 head(double t) {
            if (t >= tR) {
                return out.at(t);
            }
            return in.at(t).add(base.sub(basePlanned), anchor(t));
        }

        @Override
        boolean over(double t) {
            return t >= tArr;
        }

        @Override
        void draw(Water.Sink s, double t) {
            if (t < tR) {
                double sc = 1 - ease((t - tA) / 0.25);
                if (sc > 0.03) {
                    s.rope(world(trail(fullHead(this), t, BODY, from(), DT)), t, c.k, sc, Water.DEFAULT);
                }
            } else {
                s.rope(world(trail(out, t, BODY, tR, DT)), t, c.k, ease((t - tR) / 0.25), Water.DEFAULT);
            }
            double g = ease((t - tA + 0.05) / 0.3) * (1 - ease((t - tR) / 0.25));
            V3 cface = (t < tR ? face : base.add(follow).add(n, -0.79));
            cone(s, cface, n, t, g);
            if (t < tR && t > tA && block != null) {
                double p = Math.min(1, (t - Math.max(bite, tA)) / 0.6);
                marks(s, cface, n, p, (int) (block.asLong() & 1023));
                biteFoam(s, cface, n, t);
                while (nextSpray < t) {
                    double a = rnd.nextDouble() * TAU;
                    V3[] f = Water.basis(n);
                    V3 vel = f[0].mul(Math.cos(a) * 2.2).add(f[1], Math.sin(a) * 2.2).add(n, 1.0 + 1.6 * rnd.nextDouble())
                            .add(0, 0, 0.8);
                    throwDrop(nextSpray, cface.add(n, 0.05), vel, 0.009 + 0.007 * rnd.nextDouble(), 0.5, floor(cface));
                    nextSpray += 0.03;
                }
            } else {
                nextSpray = t;
            }
        }
    }

    /**
     * The drill (9A) at the face c, its normal n towards the player: five currents twisting from a ring 0.31 wide,
     * 0.78 off the face, to the point, and a core; g: how far it reaches from its ring to the face.
     */
    static void cone(Water.Sink s, V3 c, V3 n, double t, double g) {
        if (g < 0.02) {
            return;
        }
        V3[] f = Water.basis(n);
        V3 X = f[0], Zc = f[1];
        double spin = W9 * t;
        for (int k = 0; k < 5; ++k) {
            List<V3> pts = new ArrayList<>(41);
            for (int i = 0; i <= 40; ++i) {
                double fr = g * i / 40, r = 0.30 * (1 - fr) + 0.012, a = TAU * k / 5 + TAU * 1.3 * fr + spin;
                pts.add(c.add(n, 0.78 * (1 - fr) + 0.01).add(X, Math.cos(a) * r).add(Zc, Math.sin(a) * r));
            }
            double gg = g;
            s.tube(pts, u -> 0.042 * (1 - gg * u) + 0.008, Water.L_ROPE, 10, 0.6, 0.08, k, false, 1, -2.5 * t,
                    Water.ribbon(20, k, 0), Water.WHITE, 1);
        }
        List<V3> core = new ArrayList<>(21);
        for (int i = 0; i <= 20; ++i) {
            core.add(c.add(n, 0.55 * (1 - g * i / 20) + 0.01 + 0.23 * (1 - g)));
        }
        s.tube(core, u -> 0.03 * (1 - u) + 0.01, Water.L_ROPE, 10, 0.65, 0, 7, false, 1, -2.5 * t, null, Water.WHITE, 1);
    }

    /** What the drill leaves on the face as it bores (p 0..1): a dark wet patch, water running down (the cracks: Minecraft's). */
    static void marks(Water.Sink s, V3 c, V3 n, double p, int seed) {
        if (p <= 0) {
            return;
        }
        V3[] f = Water.basis(n);
        V3 a1 = f[0], a2 = f[1];
        int m = 28;
        List<V3> ring = new ArrayList<>(m + 2);
        ring.add(c.add(n, 0.006));
        for (int k = 0; k <= m; ++k) {
            double a = TAU * k / m, r = 0.27 * (0.35 + 0.65 * p) * (1 + 0.18 * Math.sin(3 * a + seed) + 0.1 * Math.sin(7 * a));
            ring.add(c.add(n, 0.006).add(a1, r * Math.cos(a)).add(a2, r * Math.sin(a)));
        }
        s.polygon(ring, Water.BLACK, 0.30f, Water.L_WET);
        boolean wall = Math.abs(n.z) < 0.5;
        if (!wall) {
            return;
        }
        V3 down = V3.Z.mul(-1), across = n.cross(V3.Z).norm();
        double[][] runs = { { -0.06, 0.62 }, { 0.08, 0.45 } };
        for (int k = 0; k < 2; ++k) {
            double L = runs[k][1] * p;
            if (L < 0.03) {
                continue;
            }
            V3 top = c.add(n, 0.007).add(across, runs[k][0]).add(down, 0.15);
            double w = 0.05 - 0.012 * k;
            s.polygon(List.of(top.add(across, -w), top.add(across, w), top.add(across, w * 0.6).add(down, L),
                    top.add(down, L + 0.05), top.add(across, -w * 0.6).add(down, L)), Water.BLACK, 0.30f, Water.L_WET);
        }
    }

    static void biteFoam(Water.Sink s, V3 c, V3 n, double t) {
        V3[] f = Water.basis(n);
        Random rnd = new Random(4);
        for (int k = 0; k < 14; ++k) {
            double a = TAU * (k + rnd.nextDouble() * 0.6 - 0.3) / 14 + 6.0 * t;
            s.ball(c.add(n, 0.02).add(f[0], 0.13 * Math.cos(a)).add(f[1], 0.13 * Math.sin(a)),
                    (0.028 + 0.022 * rnd.nextDouble()) * (0.8 + 0.2 * Math.sin(9 * t + k)));
        }
    }

    // ---------------------------------------------------------------- Hydro Sphere (3D)

    static final double BALL_R = 0.46, FILL = 0.48;

    /** The currents leave their places for the ball in turn, the one furthest round the player first. */
    void ball(double t, int count) {
        double psi = psiFacing();
        List<Current> free = home();
        List<double[]> order = new ArrayList<>();
        for (Current c : free) {
            double a = unwrapFrom(slot(c.k, t, phase), Math.toRadians(189) + psi);
            double swim = a <= Math.toRadians(309) + psi ? 0 : Math.toRadians(189) + psi + TAU - a;
            order.add(new double[] { c.k, swim });
        }
        order.sort((a, b) -> Double.compare(b[1], a[1]));
        int n = Math.min(count, order.size());
        for (int i = 0; i < n; ++i) {
            Current c = cur[(int) order.get(i)[0]];
            c.job = new Dive(c, t + 0.10 + 0.18 * i / Math.max(1, n - 1), n);
        }
    }

    /**
     * The ball's place in front of the player (round the follow point): it turns with his look, up and down too, and
     * is thrown from there (EntityHydroSphere.heldAt).
     */
    V3 ballAt() {
        return sheet(cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere.heldAt(player, partial)).sub(follow);
    }

    /** A current swims on along its orbit until it is in front of the player, then dives into the ball. */
    final class Dive extends Job {
        final double tArr;
        final Head h;
        final V3 into, planned;
        final int count;

        Dive(Current c, double tk, int count) {
            super(c, tk);
            this.count = count;
            double psi = psiFacing();
            int k = c.k;
            V3 ball = ballAt();
            planned = ball;
            Swim sw = swimTo(k, tk, phase, Math.toRadians(189) + psi, Math.toRadians(309) + psi);
            V3 o = orbitPoint(k, sw.phi), tan = orbitDir(k, sw.phi);
            V3 side = o.sub(ball).level().norm();
            into = ball.add(0.05 * Math.cos(2 * k), 0.05 * Math.sin(2 * k), 0.04 * (k - 1.5));
            double lift = Math.max(ball.z + 0.2, o.z);
            List<V3> pts = polyline(sw.arc, bezier(o, o.add(tan, 0.45), v(ball.x, ball.y, lift).add(side, 0.75), into, 60));
            tArr = tk + length(pts) / 4.5;
            h = way(new double[] { -1e9, tk, tArr }, new Head[] { onOrbit(k, phase), leg(pts, tk, tArr, orbitSpeed(k), 3.0),
                    still(into) });
        }

        double anchor(double t) {
            return ease((t - start) / Math.max(1e-3, tArr - start));
        }

        @Override
        V3 head(double t) {
            return h.at(t).add(ballAt().sub(planned), anchor(t));
        }

        /** How much of it has poured into the ball. */
        double poured(double t) {
            return Math.min(1.0, Math.max(0.0, (t - tArr) / FILL));
        }

        @Override
        boolean over(double t) {
            return false;
        }

        @Override
        double bodyLength(double t) {
            return BODY - BODY / FILL * Math.max(0.0, t - tArr);
        }

        @Override
        void draw(Water.Sink s, double t) {
            if (bodyLength(t) > 0.04) {
                s.rope(world(trail(fullHead(this), t, bodyLength(t), from(), DT)), t, c.k, 1, Water.DEFAULT);
            }
            // the first of them draws the ball
            List<Dive> all = jobs(Dive.class);
            for (Dive d : all) {
                if (d.c.k < c.k) {
                    return;
                }
            }
            double poured = 0;
            for (Dive d : all) {
                poured += d.poured(t);
            }
            poured /= Math.max(1, count);
            double R = EntityHydroSphereSize.size(count) * Math.cbrt(poured);
            if (R > 0.03) {
                pocket(s, ballAt().add(follow), R * (1 + 0.03 * Math.sin(t * 15)), t);
            }
        }
    }

    /** The pocket with its white bubbles gathered at its top inside, turning slowly (animatic.py pocket()). */
    static void pocket(Water.Sink s, V3 c, double R, double t) {
        s.pocket(c, R, 1);
        Random rnd = new Random(4);
        for (int i = 0; i < 18; ++i) {
            double a = rnd.nextDouble() * TAU + t * (0.6 + 0.8 * rnd.nextDouble());
            double tilt = rnd.nextDouble() * Math.toRadians(55);
            V3 d = v(Math.sin(tilt) * Math.cos(a), Math.sin(tilt) * Math.sin(a), Math.cos(tilt));
            s.ball(c.add(d, R * (0.6 + 0.22 * rnd.nextDouble())), R / BALL_R * (0.022 + 0.033 * rnd.nextDouble()));
        }
    }

    /** In the thrown ball (not drawn): until it bursts and they come back (or not, after a while: they come home). */
    final class InBall extends Job {
        InBall(Current c, double t) {
            super(c, t);
        }

        @Override
        V3 head(double t) {
            return ballAt();
        }

        @Override
        boolean over(double t) {
            return t > start + 8;
        }

        @Override
        boolean hidden(double t) {
            return true;
        }

        @Override
        Job next(double t) {
            return new Home(c, ballAt(), t, 3.0, 5.5);
        }
    }

    /** Back from where the ball burst (world): out of the splash, up and round to its place. */
    final class Return extends Job {
        final V3 from;
        final V3 fixed;
        final double tArr;
        final Head h;

        Return(Current c, V3 fromWorld, double tk, int j) {
            super(c, tk);
            from = fromWorld;
            fixed = follow;
            V3 p = from.sub(follow);
            V3 toward = p.level().mul(-1).norm(), side = toward.cross(V3.Z);
            V3 p0 = p.add(toward, 0.25).add(side, 0.25 * (j - 1)).add(0, 0, 0.1 * j);
            double speed = Math.max(5.0, p.level().len() / 1.2);
            double tA = tk + 0.8;
            List<V3> pts = null;
            for (int i = 0; i < 6; ++i) {
                pts = backWay(p0, toward, tA);
                tA = tk + length(pts) / speed;
            }
            pts = backWay(p0, toward, tA);       // it ends where its place is when it arrives
            tArr = tA;
            h = way(new double[] { -1e9, tk, tArr }, new Head[] { still(p0), leg(pts, tk, tArr, 6.5, orbitSpeed(c.k)),
                    onOrbit(c.k, phase) });
        }

        private List<V3> backWay(V3 p0, V3 toward, double tA) {
            V3 o = orbitPoint(c.k, slot(c.k, tA, phase)), tan = orbitDir(c.k, slot(c.k, tA, phase));
            return bezier(p0, p0.add(toward, 0.6).add(0, 0, 0.9), o.add(tan, -0.9).add(0, 0, 0.4), o, 80);
        }

        @Override
        V3 head(double t) {
            double w = 1 - ease((t - start) / Math.max(1e-3, tArr - start));
            return h.at(t).add(fixed.sub(follow), w);
        }

        @Override
        boolean over(double t) {
            return t >= tArr;
        }

        @Override
        boolean hidden(double t) {
            return t < start;
        }

        @Override
        double from() {
            return start;
        }

        @Override
        void draw(Water.Sink s, double t) {
            s.rope(world(trail(this::head, t, BODY, start, DT)), t, c.k, 1, Water.DEFAULT);
        }
    }

    // ---------------------------------------------------------------- Typhoon (8A)

    /** A current flies to the aimed spot and climbs round it as the spout starts; then it is the spout (lost). */
    final class ToTyphoon extends Job {
        final double tSpout, tEnd, scale;
        final Head h;
        final V3 fixed;

        ToTyphoon(Current c, int j, V3 spotWorld, double psi, double tk, double tSpout, double scale) {
            super(c, tk);
            this.tSpout = Math.max(tSpout, tk + 0.3);
            this.scale = scale;
            fixed = follow;
            V3 T8 = spotWorld.sub(follow);
            Swim sw = swimTo(c.k, tk, phase, Math.toRadians(235) + psi, Math.toRadians(305) + psi);
            V3 o = orbitPoint(c.k, sw.phi);
            double alpha = Math.toRadians(110 + 120 * j) + psi, r = scale;
            V3 e = T8.add(r * Math.cos(alpha), r * Math.sin(alpha), 0.35 * r);
            V3 te = v(-Math.sin(alpha), Math.cos(alpha), 0.25).norm();
            List<V3> fly = polyline(sw.arc, bezier(o, o.add(orbitDir(c.k, sw.phi), 1.0).add(0, 0, 1.2),
                    e.add(te, -1.6).add(0, 0, 1.0), e, 80));
            List<V3> climb = new ArrayList<>();
            for (int i = 0; i <= 30; ++i) {
                double u = i / 30.0, rr = (1.0 + 0.25 * u) * r, a = alpha + 2.2 * u;
                climb.add(T8.add(rr * Math.cos(a), rr * Math.sin(a), (0.35 + 1.4 * u) * r));
            }
            double lf = length(fly), vEnd = Math.min(14, Math.max(5, 1.2 * lf / (this.tSpout - tk)));
            tEnd = this.tSpout + length(climb) / 5.0;
            h = way(new double[] { -1e9, tk, this.tSpout, tEnd }, new Head[] { onOrbit(c.k, phase),
                    leg(fly, tk, this.tSpout, orbitSpeed(c.k), vEnd), leg(climb, this.tSpout, tEnd, vEnd, 5.0),
                    still(climb.get(climb.size() - 1)) });
        }

        /** How much the way is the world's (the spot doesn't follow the player). */
        double anchor(double t) {
            return ease((t - start) / Math.max(1e-3, tSpout - start));
        }

        @Override
        V3 head(double t) {
            return h.at(t).add(fixed.sub(follow), anchor(t));
        }

        @Override
        boolean over(double t) {
            return t > tSpout + 0.5;
        }

        @Override
        boolean lost() {
            return true;
        }

        @Override
        void draw(Water.Sink s, double t) {
            double sc = 1 - ease((t - tSpout - 0.1) / 0.35);
            if (sc > 0.03) {
                s.rope(world(trail(fullHead(this), t, BODY, from(), DT)), t, c.k, sc, Water.DEFAULT);
            }
        }
    }

    // ---------------------------------------------------------------- the end

    /** Dismissed: it swims round into the bucket, head first, and pours into it. */
    final class IntoBucket extends Job {
        final Head was;
        final double t0, tM, len, wasFrom;
        final Head h;
        final V3 m;

        IntoBucket(Current c, Head was, double wasFrom, double len, double t) {
            super(c, t);
            this.was = was;
            this.wasFrom = wasFrom;
            this.len = len;
            t0 = t + 0.1 * c.k;
            m = mouth();
            V3 p0 = was.at(t0), d = was.at(t0 + 1e-3).sub(p0);
            d = d.len() > 1e-7 ? d.norm() : orbitDir(c.k, slot(c.k, t0, phase));
            List<V3> pts = bezier(p0, p0.add(d, 0.6), m.add(0, 0, 0.6), m, 60);
            tM = t0 + length(pts) / 5.0;
            h = way(new double[] { -1e9, t0, tM }, new Head[] { was, leg(pts, t0, tM, 3.0, 4.0), still(m) });
        }

        /** Into the bucket as it is now (the player moves on). */
        @Override
        V3 head(double t) {
            return h.at(t).add(mouth().sub(m), ease((t - t0) / Math.max(1e-3, tM - t0)));
        }

        @Override
        boolean over(double t) {
            return t > tM + len / 5.0 + 0.1;
        }

        @Override
        double bodyLength(double t) {
            return len - 5.0 * Math.max(0, t - tM);
        }

        @Override
        void draw(Water.Sink s, double t) {
            double L = bodyLength(t);
            if (L > 0.05) {
                s.rope(world(trail(this::head, t, L, wasFrom, DT)), t, c.k, 1, Water.DEFAULT);
            }
            double age = t - tM;
            if (age > 0 && age < 0.25) {
                V3 m = mouth().add(follow);
                for (int i = 0; i < 3; ++i) {
                    double a = TAU * i / 3 + c.k;
                    s.ball(m.add(0.05 * Math.cos(a), 0.05 * Math.sin(a), 0.02), 0.035 * (1 - age / 0.25));
                }
            }
        }
    }

    /** Fallen apart: the current breaks into drops that fall and wet the ground (its water lost). */
    final class Collapse extends Job {
        final List<V3> body;
        final double floor;
        boolean thrown;

        Collapse(Current c, Head was, double wasFrom, double len, double t) {
            super(c, t);
            body = world(trail(was, t, len, wasFrom, DT));
            floor = floor(body.get(body.size() / 2));
        }

        @Override
        V3 head(double t) {
            return body.get(body.size() - 1).sub(follow);
        }

        @Override
        boolean over(double t) {
            return t > start + 0.2;
        }

        @Override
        boolean lost() {
            return true;
        }

        @Override
        void draw(Water.Sink s, double t) {
            double a = t - start;
            if (!thrown) {
                thrown = true;
                Random rnd = new Random(++seeds);
                Path p = new Path(body);
                int n = 16;
                for (int i = 0; i < n; ++i) {
                    V3 q = p.at(p.length() * (i + 0.5) / n);
                    V3 vel = v(rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5, 0.3 * rnd.nextDouble()).mul(1.6);
                    throwDrop(start + 0.05 * rnd.nextDouble(), q, vel, 0.014 + 0.012 * rnd.nextDouble(), 1.4, floor);
                }
                V3 mid = p.at(p.length() / 2);
                fx.add(new Wet(v(mid.x, mid.y, floor), 0.45 + 0.1 * rnd.nextDouble(), start + 0.35, ++seeds, 2.5));
            }
            double sc = 1 - a / 0.2;
            if (sc > 0.05) {
                List<V3> fall = new ArrayList<>(body.size());
                for (V3 q : body) {
                    fall.add(q.add(0, 0, 0.5 * G * a * a));
                }
                s.rope(fall, t, c.k, sc, Water.DEFAULT);
            }
        }
    }

    // ---------------------------------------------------------------- what is left in the world

    abstract static class Fx {
        final double t0;

        Fx(double t0) {
            this.t0 = t0;
        }

        /** false: over. */
        abstract boolean draw(Water.Sink s, double t);
    }

    /** The chosen hit (2D), at a place of the world. */
    static final class Burst extends Fx {
        final V3 at, d;
        final double scale, life, floor;
        final int seed, swirls, drops;

        Burst(V3 at, V3 d, double scale, double t0, int seed, int swirls, int drops, double life) {
            super(t0);
            this.at = at;
            this.d = d;
            this.scale = scale;
            this.seed = seed;
            this.swirls = swirls;
            this.drops = drops;
            this.life = life;
            floor = floor(at);
        }

        @Override
        boolean draw(Water.Sink s, double t) {
            s.burst(at, d, scale, t - t0, seed, swirls, drops, life, floor);
            return t - t0 < 1.3;
        }
    }

    /** Spent water darkening the ground, drying after a while. */
    static final class Wet extends Fx {
        final V3 at;
        final double r, dry;
        final int seed;

        Wet(V3 at, double r, double t0, int seed, double dry) {
            super(t0);
            this.at = at;
            this.r = r;
            this.seed = seed;
            this.dry = dry;
        }

        @Override
        boolean draw(Water.Sink s, double t) {
            double a = t - t0;
            if (a < 0) {
                return true;
            }
            s.wet(at, r, ease(a / 0.4), seed, (float) (1 - ease((a - dry) / 1.0)));
            return a < dry + 1.0;
        }
    }

    /** The sizes of the ball (EntityHydroSphere's). */
    static final class EntityHydroSphereSize {
        static double size(int serpents) {
            return cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere.sizeFor(serpents);
        }
    }

}
