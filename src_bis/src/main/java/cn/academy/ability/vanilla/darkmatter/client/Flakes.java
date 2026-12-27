package cn.academy.ability.vanilla.darkmatter.client;

/**
 * The flakes of white matter that leave Dark Matter's wings and spells (pure math, no client class): small shards that
 * drift, slow down, wobble and fall slowly, as the approved clips move them (tools/darkmatter/animatic.py Flake, the
 * game's shed feathers of wings.py step_shed). World coordinates; they die at the end of their life or on the ground
 * under the point they were born at. Drawn by Matter.Sink#flakes.
 */
public final class Flakes {

    /** The height of the ground under a point (world), NaN if there is none near. */
    public interface Ground {
        double below(double x, double y, double z);
    }

    /** No ground: the flakes only die of age (the offline previews give their own). */
    public static final Ground NONE = (x, y, z) -> Double.NaN;

    /** The most flakes alive in this set. */
    public final int max;
    final double[] x, y, z, vx, vy, vz, rot, spin, age, life, size, seed, drag, floor;
    int n;

    public Flakes(int max) {
        this.max = max;
        x = new double[max];
        y = new double[max];
        z = new double[max];
        vx = new double[max];
        vy = new double[max];
        vz = new double[max];
        rot = new double[max];
        spin = new double[max];
        age = new double[max];
        life = new double[max];
        size = new double[max];
        seed = new double[max];
        drag = new double[max];
        floor = new double[max];
    }

    public int size() {
        return n;
    }

    public void clear() {
        n = 0;
    }

    /**
     * A new flake at p moving at v (blocks a second): its life (seconds) and size (blocks) drawn between the bounds,
     * its drag (per second), the ground under it from g.
     */
    public void add(double px, double py, double pz, double ux, double uy, double uz, Rand rnd, double life0,
                    double life1, double size0, double size1, double drag, Ground g) {
        if (n >= max) {
            return;
        }
        int i = n++;
        x[i] = px;
        y[i] = py;
        z[i] = pz;
        vx[i] = ux;
        vy[i] = uy;
        vz[i] = uz;
        rot[i] = rnd.uniform(0, 6.28);
        spin[i] = rnd.uniform(-5, 5);
        age[i] = 0;
        life[i] = rnd.uniform(life0, life1);
        size[i] = rnd.uniform(size0, size1);
        seed[i] = rnd.uniform(0, 100);
        this.drag[i] = drag;
        double f = g == null ? Double.NaN : g.below(px, py, pz);
        floor[i] = Double.isNaN(f) ? Double.NEGATIVE_INFINITY : f;
    }

    /** The default flake of the wings (animatic.py Flake): life 0.9 to 1.8 s, size 0.012 to 0.028, drag 1.8. */
    public void add(double px, double py, double pz, double ux, double uy, double uz, Rand rnd, Ground g) {
        add(px, py, pz, ux, uy, uz, rnd, 0.9, 1.8, 0.012, 0.028, 1.8, g);
    }

    /** Moves the flakes by dt seconds (in steps of at most 1/60 s), as the clips do; the dead ones go. */
    public void step(double dt) {
        while (dt > 1e-9 && n > 0) {
            double h = Math.min(dt, 1 / 60.0);
            step1(h);
            dt -= h;
        }
    }

    /** One step: gravity 0.9, the drag, a wobble. */
    private void step1(double dt) {
        for (int i = 0; i < n; ) {
            double a = age[i] += dt;
            vy[i] -= 0.9 * dt;
            double k = Math.exp(-drag[i] * dt);
            vx[i] *= k;
            vy[i] *= k;
            vz[i] *= k;
            x[i] += (vx[i] + Math.sin(a * 4 + seed[i]) * 0.25) * dt;
            y[i] += vy[i] * dt;
            z[i] += (vz[i] - Math.cos(a * 3.3 + seed[i]) * 0.25) * dt;
            rot[i] += spin[i] * dt;
            if (a >= life[i] || y[i] <= floor[i] + 0.01) {
                remove(i);
            } else {
                ++i;
            }
        }
    }

    private void remove(int i) {
        int l = --n;
        x[i] = x[l];
        y[i] = y[l];
        z[i] = z[l];
        vx[i] = vx[l];
        vy[i] = vy[l];
        vz[i] = vz[l];
        rot[i] = rot[l];
        spin[i] = spin[l];
        age[i] = age[l];
        life[i] = life[l];
        size[i] = size[l];
        seed[i] = seed[l];
        drag[i] = drag[l];
        floor[i] = floor[l];
    }

    /** How opaque a flake is: it appears in 0.08 s and fades over the last 35 % of its life. */
    double alpha(int i) {
        return Math.min(1, age[i] / 0.08) * Math.min(1, (life[i] - age[i]) / (0.35 * life[i]));
    }

    /** The normal of a flake (unit, into out), turning with it (animatic.py Flake.normal, a little up). */
    void normal(int i, double[] out) {
        double a = rot[i], b = seed[i];
        double nx = Math.cos(a) * Math.sin(b), ny = Math.cos(a) * Math.cos(b) + 0.4, nz = -Math.sin(a);
        double l = Math.sqrt(nx * nx + ny * ny + nz * nz);
        out[0] = nx / l;
        out[1] = ny / l;
        out[2] = nz / l;
    }

    /** A small random generator (SplitMix64): the same draws from the same seed, cheap to make for each thing drawn. */
    public static final class Rand {
        private long s;

        public Rand() {}

        public Rand(long seed) {
            seed(seed);
        }

        public Rand seed(long seed) {
            s = seed * 0x9E3779B97F4A7C15L ^ 0x2545F4914F6CDD1DL;
            return this;
        }

        public Rand seed(long a, long b) {
            return seed(a * 0x632BE59BD9B4E019L + b);
        }

        public Rand seed(double a, long b) {
            return seed(Double.doubleToLongBits(a), b);
        }

        /** In [0, 1). */
        public double next() {
            long v = s += 0x9E3779B97F4A7C15L;
            v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
            v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
            return ((v ^ (v >>> 31)) >>> 11) * 0x1.0p-53;
        }

        public double uniform(double a, double b) {
            return a + (b - a) * next();
        }

        /** In [0, n). */
        public int below(int n) {
            return Math.min(n - 1, (int) (next() * n));
        }

        /** Normal, mean 0, deviation 1. */
        public double gauss() {
            double u = 1 - next(), v = next();
            return Math.sqrt(-2 * Math.log(u)) * Math.cos(2 * Math.PI * v);
        }

        /** How many things happen in dt at rate a second: the whole part, and the rest by chance. */
        public int count(double rate, double dt) {
            double c = rate * dt;
            int k = (int) c;
            return k + (next() < c - k ? 1 : 0);
        }
    }

}
