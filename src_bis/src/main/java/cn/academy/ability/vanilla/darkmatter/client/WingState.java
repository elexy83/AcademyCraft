package cn.academy.ability.vanilla.darkmatter.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The animation of a player's wings (pure math, no client class; kept by his EntityWings): springs pull each wing
 * toward the pose of his state (spread at rest, swept back while walking, tucked when sneaking, raised when falling,
 * beating in flight, gliding fast, banking in turns), then cycles and actions are laid over them: the burst of the
 * deployment, the beat of the double jump, Glittering Gale's great beat, Wing Strike's blade, Wing Lance, the cradle of
 * Matter Sphere, the mirrors of Sunlight Prism, the folding away into a shower of feathers. Also the feathers they shed
 * and the light trails of their tips.
 * <p>
 * The same math as tools/darkmatter/wings.py, which previews it: keep them in sync.
 */
public final class WingState {

    public static final int ACTION_FLAP = 0, ACTION_STRIKE = 1, ACTION_GALE = 2, ACTION_LANCE = 3, ACTION_DEPLOY = 4;

    /** Duration of the folding away (seconds). */
    public static final double VANISH_TIME = 0.5;

    /** A wing's pose. Angles in degrees. */
    public static final class Pose {
        /** elevation (up +), sweep (forward +), twist (leading edge forward +) */
        public double raise, sweep, twist;
        /** fold: 0 open, 1 folded; spread of the primaries; cup: the tips toward the back +; blade: 0 to 1 */
        public double fold, spread = 1, cup, blade;
        /** joint offsets (humerus, forearm, hand) */
        public double w1, w2, w3;
        public double scale = 1, alpha = 1, glow = 1, wind;

        void copy(Pose p) {
            raise = p.raise;
            sweep = p.sweep;
            twist = p.twist;
            fold = p.fold;
            spread = p.spread;
            cup = p.cup;
            blade = p.blade;
            w1 = p.w1;
            w2 = p.w2;
            w3 = p.w3;
            scale = p.scale;
            alpha = p.alpha;
            glow = p.glow;
            wind = p.wind;
        }
    }

    /** What the wings see of their player in a frame. */
    public static final class Inputs {
        public double time;
        public boolean onGround = true, flying, sneaking, sprinting, swimming;
        /** blocks per tick */
        public double hspeed, vy;
        /** degrees per second, turning right + */
        public double yawRate;
        /** the walk's phase (radians) */
        public double limb;
        public int pairs = 3;
        public int action = -1;
        public double actionTime;
        public boolean sphere, prism;
        /** seconds since the wings were folded away, negative if they aren't */
        public double vanishTime = -1;
    }

    private static final class Spring {
        double x, v;

        double step(double target, double omega, double zeta, double dt) {
            double a = omega * omega * (target - x) - 2 * zeta * omega * v;
            v += a * dt;
            x += v * dt;
            return x;
        }
    }

    // ---- poses: per pair {raise, sweep, fold, twist, spread, cup}
    private static final int NP = 6;
    private static final double[] OMEGA = { 10, 10, 9, 12, 8, 10 };
    private static final double ZETA = 0.72;

    private static final double[][] DISPLAY = { { 40, -20, 0.2, 4, 1, -0.3 }, { 4, -26, 0.2, 4, 1, -0.3 }, { -28, -34, 0.22, 4, 1, -0.3 } };
    private static final double[][] WALK = { { 44, -42, 0.46, 6, 0.85, 0.1 }, { 20, -46, 0.48, 6, 0.85, 0.1 }, { -4, -50, 0.5, 6, 0.85, 0.1 } };
    private static final double[][] SPRINT = { { 52, -62, 0.68, 10, 0.7, 0.2 }, { 34, -64, 0.7, 10, 0.7, 0.2 }, { 14, -66, 0.72, 10, 0.7, 0.2 } };
    private static final double[][] SNEAK = { { 18, -74, 0.95, 0, 0.6, 0 }, { 10, -76, 0.96, 0, 0.6, 0 }, { 4, -78, 0.97, 0, 0.6, 0 } };
    private static final double[][] SWIM = { { 12, -80, 0.98, 0, 0.6, 0 }, { 8, -82, 0.98, 0, 0.6, 0 }, { 4, -84, 0.98, 0, 0.6, 0 } };
    private static final double[][] FALL = { { 58, -12, 0.06, -22, 1.15, -0.6 }, { 30, -16, 0.06, -22, 1.15, -0.6 }, { 2, -20, 0.08, -22, 1.15, -0.6 } };
    private static final double[][] RISE = { { -8, -20, 0.18, 12, 0.95, 0.5 }, { -22, -24, 0.2, 12, 0.95, 0.5 }, { -38, -28, 0.22, 12, 0.95, 0.5 } };
    private static final double[][] HOVER = { { 26, -10, 0.12, 0, 1.05, 0 }, { 0, -14, 0.12, 0, 1.05, 0 }, { -24, -18, 0.14, 0, 1.05, 0 } };
    private static final double[][] GLIDE = { { 14, -34, 0.08, 4, 1.05, -0.2 }, { -2, -38, 0.08, 4, 1.05, -0.2 }, { -18, -42, 0.1, 4, 1.05, -0.2 } };
    private static final double[][] PRISM = { { 50, -6, 0, 0, 1.18, 0 }, { 8, -8, 0, 0, 1.18, 0 }, { -38, -10, 0, 0, 1.18, 0 } };
    private static final double[] SPHERE_MAIN = { 8, 62, 0.32, -35, 0.9, 0.8 };
    /** The double jump's beat: the wings raised high, then thrown down. */
    private static final double[] FLAP_UP = { 68, 46, 24 }, FLAP_DOWN = { -24, -38, -52 };
    /** With fewer pairs, the wings spread less: raise offsets per pair, for 1 and 2 pairs. */
    private static final double[][] FEW_PAIRS = { { -18, 0, 0 }, { -6, -10, 0 } };

    private final Spring[][][] springs = new Spring[3][2][NP];
    private boolean ready;
    private final Spring flapW = new Spring(), bank = new Spring(), turn = new Spring(), sphereW = new Spring(),
            prismW = new Spring(), wind = new Spring();
    private final double[] tmp = new double[NP];
    /** The phase of the flight beats, integrated over time: a beat's period changes with the speed. */
    private double flapPhase;

    /** The poses of the last update, [pair][side: 0 left, 1 right]. */
    public final Pose[][] poses = new Pose[3][2];

    /** Feathers shed by the wings (world positions). */
    public final List<Shed> sheds = new ArrayList<>();
    /** The last positions of each wing's tip (space of the drawing, relative to the player), newest first. */
    public final Trail[][] trails = new Trail[3][2];
    /** Client time of the last update. */
    public double lastTime = -1;
    /** The action instance whose burst of feathers was thrown, and whether the folding away threw its own. */
    public double burstOf = -1;
    public boolean vanishBurst;

    final Random random = new Random();

    public WingState() {
        for (int k = 0; k < 3; ++k) {
            for (int s = 0; s < 2; ++s) {
                for (int p = 0; p < NP; ++p) {
                    springs[k][s][p] = new Spring();
                }
                poses[k][s] = new Pose();
                trails[k][s] = new Trail();
            }
        }
    }

    // ---- helpers

    static double clamp01(double x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }

    static double smooth(double x) {
        x = clamp01(x);
        return x * x * (3 - 2 * x);
    }

    static double bump(double x) {
        return x <= 0 || x >= 1 ? 0 : Math.sin(Math.PI * x);
    }

    static double easeOutCubic(double x) {
        x = clamp01(x);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    static double easeInCubic(double x) {
        x = clamp01(x);
        return x * x * x;
    }

    static double easeOutBack(double x, double s) {
        x = clamp01(x) - 1;
        return 1 + (s + 1) * x * x * x + s * x * x;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static void mix(double[] into, double[] b, double t) {
        for (int i = 0; i < NP; ++i) {
            into[i] += (b[i] - into[i]) * t;
        }
    }

    // ---- the poses of the states

    private void base(Inputs in, int k, double[] out) {
        if (in.swimming) {
            System.arraycopy(SWIM[k], 0, out, 0, NP);
        } else if (in.flying) {
            System.arraycopy(HOVER[k], 0, out, 0, NP);
            mix(out, GLIDE[k], smooth((in.hspeed - 0.12) / 0.4));
        } else if (!in.onGround) {
            System.arraycopy(FALL[k], 0, out, 0, NP);
            mix(out, RISE[k], smooth((in.vy + 0.25) / 0.4));
        } else if (in.sneaking) {
            System.arraycopy(SNEAK[k], 0, out, 0, NP);
        } else {
            System.arraycopy(DISPLAY[k], 0, out, 0, NP);
            mix(out, WALK[k], smooth(in.hspeed / 0.2));
            if (in.sprinting) {
                mix(out, SPRINT[k], smooth((in.hspeed - 0.15) / 0.12));
            }
        }
    }

    private void target(Inputs in, int k, double[] out) {
        base(in, k, out);
        if (in.pairs < 3) {
            out[0] += FEW_PAIRS[Math.max(0, in.pairs - 1)][k];
        }
        double sw = sphereW.x, pw = prismW.x;
        if (sw > 1e-3) {
            if (k == 0) {
                mix(out, SPHERE_MAIN, sw);
            } else {
                out[0] += 14 * sw;
                out[1] -= 8 * sw;
            }
        }
        if (pw > 1e-3) {
            mix(out, PRISM[k], pw);
        }
    }

    /** Steps the springs to the time of the inputs and computes the poses. */
    public void update(Inputs in) {
        double dt = lastTime < 0 ? 0 : Math.min(0.1, Math.max(0, in.time - lastTime));
        lastTime = in.time;
        if (!ready) {
            for (int k = 0; k < 3; ++k) {
                target(in, k, tmp);
                for (int s = 0; s < 2; ++s) {
                    for (int p = 0; p < NP; ++p) {
                        springs[k][s][p].x = tmp[p];
                    }
                }
            }
            ready = true;
        }
        int steps = Math.max(1, (int) Math.ceil(dt / 0.02));
        double h = dt / steps;
        if (dt > 0) {
            for (int i = 0; i < steps; ++i) {
                sphereW.step(in.sphere ? 1 : 0, 9, 0.9, h);
                prismW.step(in.prism ? 1 : 0, 7, 0.9, h);
                double glide = smooth((in.hspeed - 0.12) / 0.4);
                flapW.step(in.flying ? 1 - 0.75 * glide : 0, 6, 1, h);
                flapPhase = (flapPhase + 2 * Math.PI * h / lerp(0.9, 1.4, glide)) % (2 * Math.PI);
                boolean airborne = in.flying || !in.onGround;
                bank.step(airborne ? Math.max(-30, Math.min(30, in.yawRate * 0.1)) : 0, 5, 0.8, h);
                turn.step(Math.max(-14, Math.min(14, in.yawRate * 0.04)), 6, 0.7, h);
                wind.step(Math.min(1, in.hspeed * 2.5 + Math.abs(in.vy) * 1.5 + (in.flying ? 0.6 : 0)), 4, 1, h);
                for (int k = 0; k < 3; ++k) {
                    target(in, k, tmp);
                    double lag = 1 - 0.12 * k;
                    for (int s = 0; s < 2; ++s) {
                        for (int p = 0; p < NP; ++p) {
                            springs[k][s][p].step(tmp[p], OMEGA[p] * lag, ZETA, h);
                        }
                    }
                }
            }
        }
        for (int k = 0; k < 3; ++k) {
            for (int s = 0; s < 2; ++s) {
                pose(in, k, s, in.actionTime, poses[k][s]);
            }
        }
    }

    /**
     * The pose of a wing (side 0 left, 1 right) from its springs, with the cycles and the action at actionTime (a past
     * time for the ghosts of Wing Strike's blade).
     */
    public void pose(Inputs in, int k, int side, double actionTime, Pose P) {
        int s = side == 0 ? 1 : -1;
        Spring[] sp = springs[k][side];
        P.raise = sp[0].x;
        P.sweep = sp[1].x;
        P.fold = sp[2].x;
        P.twist = sp[3].x;
        P.spread = sp[4].x;
        P.cup = sp[5].x;
        P.blade = P.w1 = P.w2 = P.w3 = 0;
        P.scale = P.alpha = P.glow = 1;
        P.wind = wind.x;
        double t = in.time;
        // breathing at rest, the walk's bob
        double idle = (in.onGround && !in.flying ? 1 : 0) * (1 - smooth(in.hspeed / 0.15));
        P.raise += 3.0 * Math.sin(1.5 * t + 0.9 * k) * idle;
        P.fold += 0.025 * Math.sin(1.5 * t + 1.2 + 0.9 * k) * idle;
        double walk = (in.onGround ? 1 : 0) * smooth(in.hspeed / 0.2);
        P.raise += 3.5 * Math.sin(2 * in.limb + k) * walk;
        // beating in flight: big strokes, the lower pairs later, the tips whipping after the root
        double fw = flapW.x;
        if (fw > 1e-3) {
            double glide = smooth((in.hspeed - 0.12) / 0.4);
            double ph = flapPhase - 0.5 * k;
            double amp = lerp(34, 12, glide);
            P.raise += amp * Math.sin(ph) * fw;
            P.fold += 0.2 * Math.max(0, Math.cos(ph)) * fw;
            P.twist += -18 * Math.cos(ph) * fw;
            P.cup += -0.6 * Math.cos(ph) * fw;
            P.w2 += 14 * (Math.sin(ph - 0.7) - Math.sin(ph)) * fw;
            P.w3 += 18 * (Math.sin(ph - 1.4) - Math.sin(ph)) * fw;
        }
        // banking into turns, the wings lagging behind a turning body
        P.raise += s * bank.x;
        P.sweep += -s * turn.x;
        // actions
        double at = actionTime;
        switch (in.action) {
            case ACTION_FLAP -> {
                double u = (at - 0.025 * k) / 0.42;
                P.raise = lerp(P.raise, FLAP_UP[k], bump(u / 0.34));
                P.raise = lerp(P.raise, FLAP_DOWN[k], bump((u - 0.22) / 0.5));
                P.fold -= 0.16 * bump((u - 0.15) / 0.55);
                P.twist += 16 * bump((u - 0.2) / 0.5);
                P.w2 -= 12 * bump((u - 0.25) / 0.5);
                P.w3 -= 20 * bump((u - 0.3) / 0.5);
            }
            case ACTION_GALE -> {
                double tt = at - 0.03 * k;
                double an = smooth(tt / 0.16), st = easeOutCubic((tt - 0.16) / 0.13), rc = smooth((tt - 0.32) / 0.3);
                P.raise += lerp(40 * an, -8, st) * (1 - rc);
                P.sweep += lerp(-32 * an, 66, st) * (1 - rc);
                P.fold += lerp(0.2 * an, -0.25, st) * (1 - rc);
                P.twist += lerp(-10 * an, 32, st) * (1 - rc);
                P.w3 += -16 * bump((tt - 0.12) / 0.3);
            }
            case ACTION_STRIKE -> {
                if (k == 0 && s == -1) {
                    double[] d = strikePose(at);
                    if (d != null) {
                        P.raise += d[0];
                        P.sweep += d[1];
                        P.fold += d[2];
                        P.twist += d[3];
                        P.blade = d[4];
                    }
                } else {
                    P.sweep -= (k == 0 ? 25 : 12) * bump(at / 0.35);
                }
            }
            case ACTION_LANCE -> {
                if (k > 0) {
                    double b = lanceExtension(at);
                    P.raise += 18 * b;
                    P.sweep -= 30 * b;
                }
            }
            default -> {}
        }
        P.fold = clamp01(P.fold);
        // appearing: each pair bursts out after the previous one, unfolding past its pose and settling
        if (in.action == ACTION_DEPLOY) {
            double tk = clamp01((at - 0.07 * k) / 0.7);
            double unfold = easeOutCubic(tk);
            P.scale *= easeOutBack(tk, 1.6);
            P.fold = lerp(1, P.fold, unfold);
            P.spread *= lerp(0.3, 1, easeOutBack(tk, 2.0));
            P.raise += -24 * (1 - unfold);
            P.alpha *= clamp01(tk / 0.2);
            P.glow *= 1 + 1.6 * (1 - smooth(tk / 0.45));
        }
        // folding away: the wings close and shrink into a shower of feathers
        if (in.vanishTime >= 0) {
            double u = clamp01(in.vanishTime / VANISH_TIME);
            P.fold = lerp(P.fold, 1, smooth(u));
            P.scale *= 1 - easeInCubic(u);
            P.alpha *= 1 - u * u;
        }
        P.scale *= 1 + 0.08 * prismW.x;
        P.glow *= 1 + 0.6 * prismW.x + 0.3 * sphereW.x;
    }

    /** The weight of Sunlight Prism's pose (0 to 1). */
    public double prismWeight() {
        return prismW.x;
    }

    /** The weight of Matter Sphere's pose (0 to 1). */
    public double sphereWeight() {
        return sphereW.x;
    }

    /** The main right wing of Wing Strike, t seconds after the strike: {raise, sweep, fold, twist, blade}, null after. */
    static double[] strikePose(double t) {
        if (t < 0 || t >= 0.45) {
            return null;
        }
        double[] wind = { 35, -28, -0.1, 0, 0.6 }, cut = { -58, 112, -0.25, 20, 1 };
        double[] out = new double[5];
        if (t < 0.09) {
            double e = (t / 0.09) * (t / 0.09);
            for (int i = 0; i < 5; ++i) {
                out[i] = wind[i] * e;
            }
        } else if (t < 0.2) {
            double e = easeOutCubic((t - 0.09) / 0.11);
            for (int i = 0; i < 5; ++i) {
                out[i] = lerp(wind[i], cut[i], e);
            }
        } else {
            double e = smooth((t - 0.2) / 0.25);
            for (int i = 0; i < 5; ++i) {
                out[i] = cut[i] * (1 - e);
            }
        }
        return out;
    }

    /** The extension of the main wings of Wing Lance (0 to 1), t seconds after the strike. */
    public static double lanceExtension(double t) {
        if (t < 0 || t > 0.6) {
            return 0;
        }
        return t < 0.12 ? t / 0.12 : t < 0.38 ? 1 : 1 - (t - 0.38) / 0.22;
    }

    // ---- shed feathers and trails

    /** A feather shed by the wings, drifting down. */
    public static final class Shed {
        public double x, y, z, vx, vy, vz, rot, spin, age, life, size, seed;

        public double alpha() {
            return Math.min(1, age / 0.1) * Math.min(1, (life - age) / (0.35 * life));
        }
    }

    public void shed(double x, double y, double z, double vx, double vy, double vz) {
        if (sheds.size() >= 160) {
            sheds.remove(0);
        }
        Shed f = new Shed();
        f.x = x;
        f.y = y;
        f.z = z;
        f.vx = vx;
        f.vy = vy;
        f.vz = vz;
        f.rot = random.nextDouble() * Math.PI * 2;
        f.spin = (random.nextDouble() - 0.5) * 5;
        f.life = 1.6 + random.nextDouble() * 1.4;
        f.size = 0.16 + random.nextDouble() * 0.14;
        f.seed = random.nextDouble() * 100;
        sheds.add(f);
    }

    /** Moves the shed feathers by dt seconds: they slow down, sway and slowly fall. */
    public void stepSheds(double dt) {
        if (dt <= 0) {
            return;
        }
        double drag = Math.exp(-1.8 * dt);
        sheds.removeIf(f -> {
            f.age += dt;
            if (f.age >= f.life) {
                return true;
            }
            f.vy -= 0.9 * dt;
            f.vx *= drag;
            f.vy *= drag;
            f.vz *= drag;
            f.x += f.vx * dt + Math.sin(f.age * 4 + f.seed) * 0.25 * dt;
            f.y += f.vy * dt;
            f.z += f.vz * dt + Math.cos(f.age * 3.3 + f.seed) * 0.25 * dt;
            f.rot += f.spin * dt;
            return false;
        });
    }

    /** The last positions of a wing tip (newest first), kept for 0.14 s. */
    public static final class Trail {
        static final int MAX = 24;
        final double[] t = new double[MAX], p = new double[MAX * 3];
        int size;

        public void push(double time, double x, double y, double z) {
            if (size > 0 && time - t[0] < 1 / 120.0) {
                return;
            }
            int n = Math.min(size, MAX - 1);
            System.arraycopy(t, 0, t, 1, n);
            System.arraycopy(p, 0, p, 3, n * 3);
            t[0] = time;
            p[0] = x;
            p[1] = y;
            p[2] = z;
            size = n + 1;
            while (size > 1 && time - t[size - 1] > 0.14) {
                --size;
            }
        }

        public void clear() {
            size = 0;
        }

        public int size() {
            return size;
        }

        public double time(int i) {
            return t[i];
        }

        public double x(int i) {
            return p[3 * i];
        }

        public double y(int i) {
            return p[3 * i + 1];
        }

        public double z(int i) {
            return p[3 * i + 2];
        }
    }

}
