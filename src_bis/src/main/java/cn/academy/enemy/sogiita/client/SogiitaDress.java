package cn.academy.enemy.sogiita.client;

import cn.academy.Resources;
import cn.academy.enemy.sogiita.client.SogiitaCloth.Box;
import cn.academy.enemy.sogiita.client.SogiitaCloth.Part;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * What Sogiita Gunha wears over his skin (client only), from the points of SogiitaCloth: his white jacket laid on his shoulders,
 * its violet lining, its two empty sleeves with their gold buttons, its high collar folded over, his headband with its knot and
 * its two tails. The chosen look (the jacket B, the headband A), drawn as the approved clips draw it (tools/sogiita/scene.py,
 * look.py); sogiita_coat.png, made by tools/sogiita/export.py, has the creases and the seams.
 */
final class SogiitaDress {

    private SogiitaDress() {}

    private static final Identifier COAT = Resources.getTexture("entities/sogiita_coat");
    static final Identifier HAIR = Resources.getTexture("entities/sogiita_hair");
    /** As the entities' cutout layer, but its picture is smooth: the creases are drawn, not in pixels. */
    static final RenderLayer COAT_LAYER = RenderLayer.of("academy_sogiita_coat", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 262144, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(COAT, true, false))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));

    private static final double[] WHITE = { 240, 238, 242 }, FOLD = { 178, 174, 190 }, LINING = { 117, 87, 129 }, DEEP = { 84, 60, 98 },
            GOLD = { 222, 178, 74 }, GOLD_EDGE = mix(GOLD, new double[] { 120, 84, 30 }, .45), BAND = { 240, 240, 243 };

    private static double[] mix(double[] a, double[] b, double k) {
        return new double[] { a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k };
    }

    private static double smooth(double x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    // ---------------------------------------------------------------- the pen

    /** Puts points of his space (pixels, SogiitaCloth) into the game's entity vertices. */
    static final class Pen {
        private final VertexConsumer vc;
        private final MatrixStack.Entry en;
        private final int light, overlay;
        private int r = 255, g = 255, b = 255;
        private float nx, ny = 1, nz;

        Pen(VertexConsumer vc, MatrixStack.Entry en, int light, int overlay) {
            this.vc = vc;
            this.en = en;
            this.light = light;
            this.overlay = overlay;
        }

        /** 0 to 255. */
        void color(double r, double g, double b) {
            this.r = MathHelper.clamp((int) Math.round(r), 0, 255);
            this.g = MathHelper.clamp((int) Math.round(g), 0, 255);
            this.b = MathHelper.clamp((int) Math.round(b), 0, 255);
        }

        void color(double[] c) {
            color(c[0], c[1], c[2]);
        }

        void normal(double x, double y, double z) {
            nx = (float) x;
            ny = (float) -y;
            nz = (float) -z;
        }

        /** The normal of a cloth, bent towards the sky (as the game does for leaves): what is white stays white on all its sides. */
        void cloth(double x, double y, double z) {
            double l = Math.sqrt(x * x + y * y + z * z) + 1e-9;
            x /= l;
            y = y / l + 1.1;
            z /= l;
            l = Math.sqrt(x * x + y * y + z * z) + 1e-9;
            normal(x / l, y / l, z / l);
        }

        void put(double x, double y, double z, float u, float v) {
            vc.vertex(en, (float) x / 16, (float) (24 - y) / 16, (float) -z / 16).color(r, g, b, 255).texture(u, v).overlay(overlay).light(light)
                    .normal(en, nx, ny, nz);
        }
    }

    // ---------------------------------------------------------------- the picture

    /** A part of sogiita_coat.png (export.py): from the middle of its first pixel to the middle of its last. */
    private record Tile(int x, int y, int w, int h) {
        float u(double s) {
            return (float) ((x + .5 + s * (w - 1)) / 512);
        }

        float v(double t) {
            return (float) ((y + .5 + t * (h - 1)) / 192);
        }
    }

    /** Each part, large for a near look and small from afar. */
    private static final Tile[] PANEL = { new Tile(2, 2, 128, 128), new Tile(134, 134, 32, 32) }, INSIDE = { new Tile(134, 2, 128, 128),
            new Tile(170, 134, 32, 32) }, SLEEVE_R = { new Tile(266, 2, 64, 128), new Tile(206, 134, 16, 32) }, SLEEVE_L = { new Tile(334, 2, 64, 128),
            new Tile(226, 134, 16, 32) }, FLAP = { new Tile(2, 134, 128, 48), new Tile(246, 134, 32, 12) };
    private static final Tile PLAIN = new Tile(282, 134, 8, 8);
    private static final float PU = PLAIN.u(.5), PV = PLAIN.v(.5);

    // ---------------------------------------------------------------- smooth surfaces

    /** Catmull-Rom, k times finer: the weights of the four points around, for each step. */
    private static final double[][][] CR = new double[4][][];

    static {
        for (int k = 1; k <= 3; ++k) {
            CR[k] = new double[k][];
            for (int q = 0; q < k; ++q) {
                double t = q / (double) k, t2 = t * t, t3 = t2 * t;
                CR[k][q] = new double[] { .5 * (-t + 2 * t2 - t3), .5 * (2 - 5 * t2 + 3 * t3), .5 * (t + 4 * t2 - 3 * t3), .5 * (t3 - t2) };
            }
        }
    }

    /** n points of a line of p (from o, every step numbers), k times finer, into out (from oo, every ostep numbers). */
    private static void finer(double[] p, int o, int step, int n, int k, double[] out, int oo, int ostep) {
        for (int i = 0; i < n - 1; ++i) {
            int b = o + i * step, c = b + step, a = i > 0 ? b - step : -1, d = i < n - 2 ? c + step : -1;
            for (int q = 0; q < k; ++q) {
                double[] w = CR[k][q];
                int to = oo + (i * k + q) * ostep;
                for (int x = 0; x < 3; ++x) {
                    double pb = p[b + x], pc = p[c + x], pa = a < 0 ? 2 * pb - pc : p[a + x], pd = d < 0 ? 2 * pc - pb : p[d + x];
                    out[to + x] = w[0] * pa + w[1] * pb + w[2] * pc + w[3] * pd;
                }
            }
        }
        int last = o + (n - 1) * step, to = oo + (n - 1) * k * ostep;
        out[to] = p[last];
        out[to + 1] = p[last + 1];
        out[to + 2] = p[last + 2];
    }

    /** The normals of a grid of n lines of m points. */
    private static void normals(double[] p, int n, int m, double[] out) {
        for (int i = 0; i < n; ++i) {
            int ia = Math.max(0, i - 1) * m, ib = Math.min(n - 1, i + 1) * m;
            for (int j = 0; j < m; ++j) {
                int a = 3 * (ia + j), b = 3 * (ib + j), c = 3 * (i * m + Math.max(0, j - 1)), d = 3 * (i * m + Math.min(m - 1, j + 1));
                double ux = p[b] - p[a], uy = p[b + 1] - p[a + 1], uz = p[b + 2] - p[a + 2];
                double vx = p[d] - p[c], vy = p[d + 1] - p[c + 1], vz = p[d + 2] - p[c + 2];
                double x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx, l = Math.sqrt(x * x + y * y + z * z) + 1e-9;
                int o = 3 * (i * m + j);
                out[o] = x / l;
                out[o + 1] = y / l;
                out[o + 2] = z / l;
            }
        }
    }

    // Drawn by the render thread only: the same tables from one image to the next
    private static final int PN = SogiitaCloth.NU * 3 + 1, PM = SogiitaCloth.NV * 3 + 1;
    private static final double[] ROWS_ = new double[3 * PN * SogiitaCloth.ROWS], P = new double[3 * PN * PM], N = new double[3 * PN * PM];
    private static final double[] LIVE = new double[PN * PM];
    private static final double[][] TONE = new double[4][];

    private static final double[][] CREASES = { { -.98, .34, -.30, .52, .050 }, { .98, .30, .36, .58, .055 }, { -.62, 1.02, -.50, .60, .085 },
            { -.12, 1.02, -.20, .70, .060 }, { .34, 1.02, .22, .52, .080 }, { .74, 1.02, .70, .72, .060 }, { .16, .22, .05, .44, .040 } };

    /** What the picture already shades at a point of the panel: his folds of the moment don't shade it twice. */
    private static double crease(double u, double v) {
        double k = 0;
        for (double[] c : CREASES) {
            double dx = c[2] - c[0], dy = c[3] - c[1], l = Math.sqrt(dx * dx + dy * dy), t = ((u - c[0]) * dx + (v - c[1]) * dy) / (l * l);
            if (t >= 0 && t <= 1) {
                double d = Math.abs((u - c[0]) * dy - (v - c[1]) * dx) / l;
                k = Math.max(k, smooth((c[4] * Math.pow(1 - t, .8) - d) / .04 + .5));
            }
        }
        return k;
    }

    // ---------------------------------------------------------------- the jacket

    /**
     * Draws all of it but the hair. fine: 3 near, 2, 1 far (how many times finer than the cloth's points); size: 0 the large
     * picture, 1 the small one.
     */
    static void draw(Pen pen, SogiitaCloth c, float[] pose, int fine, int size) {
        panel(pen, c.panel, fine, size);
        for (int s = 0; s < 2; ++s) {
            sleeve(pen, c.sleeves[s], s == 0 ? -1 : 1, c.parts[SogiitaCloth.BODY], fine, size);
        }
        collar(pen, c.parts[SogiitaCloth.BODY], c.parts[SogiitaCloth.HEAD], c, pose, size);
        band(pen, c.parts[SogiitaCloth.HEAD], c.tails, Math.min(fine, 2));
    }

    private static int pn, pm;

    private static void panel(Pen pen, double[] cloth, int k, int size) {
        int cols = SogiitaCloth.COLS, rows = SogiitaCloth.ROWS, n = pn = SogiitaCloth.NU * k + 1, m = pm = SogiitaCloth.NV * k + 1;
        for (int j = 0; j < rows; ++j) {
            finer(cloth, 3 * j, 3 * rows, cols, k, ROWS_, 3 * j, 3 * rows);
        }
        for (int i = 0; i < n; ++i) {
            finer(ROWS_, 3 * i * rows, 3, rows, k, P, 3 * i * m, 3);
        }
        normals(P, n, m, N);
        folds(n, m, k);
        if (TONE[k] == null) {
            double[] t = new double[n * m];
            for (int i = 0; i < n; ++i) {
                for (int j = 0; j < m; ++j) {
                    t[i * m + j] = crease(-1 + 2.0 * i / (n - 1), j / (m - 1.0));
                }
            }
            TONE[k] = t;
        }
        double[] tone = TONE[k];
        for (int side = 1; side >= -1; side -= 2) {   // outside, inside
            Tile tile = (side > 0 ? PANEL : INSIDE)[size];
            double[] light = side > 0 ? WHITE : LINING, dark = side > 0 ? FOLD : DEEP;
            double most = side > 0 ? .8 : 1;
            for (int i = 0; i + 1 < n; ++i) {
                for (int j = 0; j + 1 < m; ++j) {
                    for (int q = 0; q < 4; ++q) {
                        int a = side > 0 ? q : 3 - q, x = i + (a == 1 || a == 2 ? 1 : 0), y = j + (a >= 2 ? 1 : 0), v = x * m + y, o = 3 * v;
                        double was = tone[v], now = Math.max(was, most * LIVE[v]);
                        pen.color(255 * shade(light[0], dark[0], was, now), 255 * shade(light[1], dark[1], was, now), 255 * shade(light[2], dark[2], was, now));
                        pen.cloth(N[o] * side, N[o + 1] * side, N[o + 2] * side);
                        pen.put(P[o] + N[o] * THICK * side, P[o + 1] + N[o + 1] * THICK * side, P[o + 2] + N[o + 2] * THICK * side,
                                tile.u(x / (n - 1.0)), tile.v(y / (m - 1.0)));
                    }
                }
            }
        }
        pen.color(EDGE);
        for (int i = 0; i + 1 < n; ++i) {   // its hem, its two sides: the thickness of the cloth
            edge(pen, i * m + m - 1, (i + 1) * m + m - 1, 1);
        }
        for (int j = 0; j + 1 < m; ++j) {
            edge(pen, j, j + 1, m);
            edge(pen, (n - 1) * m + j, (n - 1) * m + j + 1, -m);
        }
    }

    private static final double THICK = .24;
    private static final double[] EDGE = mix(WHITE, FOLD, .6), CUFF = mix(WHITE, FOLD, .5), BAND_EDGE = mix(BAND, FOLD, .5), TURNED = mix(WHITE, FOLD, .85);

    /** The picture's colour being already shaded by was, what to multiply it by to shade it by now. */
    private static double shade(double light, double dark, double was, double now) {
        return (light + (dark - light) * now) / (light + (dark - light) * was);
    }

    /** back: from a point of the edge to the one before it, inside the cloth. */
    private static void edge(Pen pen, int a, int b, int in) {
        int i = 3 * a, j = 3 * b, k = in == 1 ? i - 3 : i + 3 * in;
        pen.cloth(P[i] - P[k], P[i + 1] - P[k + 1], P[i + 2] - P[k + 2]);
        for (int q = 0; q < 4; ++q) {
            int o = q == 0 || q == 3 ? i : j;
            double s = q < 2 ? THICK : -THICK;
            pen.put(P[o] + N[o] * s, P[o + 1] + N[o + 1] * s, P[o + 2] + N[o + 2] * s, PU, PV);
        }
    }

    /** How deep in a fold each point is: where its neighbours, at the same distances whatever the fineness, are nearer to us than it is. */
    private static void folds(int n, int m, int k) {
        java.util.Arrays.fill(LIVE, 0, n * m, 0);
        double[] by = k == 3 ? new double[] { 2, 2, 4, 4 } : k == 2 ? new double[] { 1, 1.125, 3, 5.06 } : new double[] { 1, 1.5 };
        for (int s = 0; s < by.length; s += 2) {
            int d = (int) by[s];
            double w = .85 / by[s + 1];
            for (int i = 0; i < n; ++i) {
                for (int j = 0; j < m; ++j) {
                    int v = i * m + j;
                    if (i >= d && i < n - d) {
                        LIVE[v] += w * bend(v, d * m);
                    }
                    if (j >= d && j < m - d) {
                        LIVE[v] += w * bend(v, d);
                    }
                }
            }
        }
        for (int v = 0; v < n * m; ++v) {
            LIVE[v] = smooth((Math.min(1, LIVE[v]) - .30) / .12);
        }
    }

    private static double bend(int v, int d) {
        int o = 3 * v, a = 3 * (v - d), b = 3 * (v + d);
        return (P[a] + P[b] - 2 * P[o]) * N[o] + (P[a + 1] + P[b + 1] - 2 * P[o + 1]) * N[o + 1] + (P[a + 2] + P[b + 2] - 2 * P[o + 2]) * N[o + 2];
    }

    // ---------------------------------------------------------------- its sleeves

    private static final int SIDES = 16, RINGS = (SogiitaCloth.SLEEVE_N - 1) * 3 + 1;
    private static final double[] C = new double[3 * RINGS], RING = new double[3 * RINGS * (SIDES + 1)], IN = new double[3 * RINGS * (SIDES + 1)],
            RN = new double[3 * RINGS * (SIDES + 1)];
    private static final double[] COS = new double[SIDES + 1], SIN = new double[SIDES + 1];

    static {
        for (int i = 0; i <= SIDES; ++i) {
            COS[i] = Math.cos(2 * Math.PI * i / SIDES);
            SIN[i] = Math.sin(2 * Math.PI * i / SIDES);
        }
    }

    private static void sleeve(Pen pen, double[] path, int side, Part torso, int k, int size) {
        int n = (SogiitaCloth.SLEEVE_N - 1) * k + 1, w = SIDES + 1;
        finer(path, 0, 3, SogiitaCloth.SLEEVE_N, k, C, 0, 3);
        double ax = torso.m[0], ay = torso.m[3], az = torso.m[6], dx = 0, dy = 0, dz = 0;
        for (int i = 0; i < n; ++i) {
            int p = 3 * Math.max(0, i - 1), q = 3 * Math.min(n - 1, i + 1);
            dx = C[q] - C[p];
            dy = C[q + 1] - C[p + 1];
            dz = C[q + 2] - C[p + 2];
            double l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9;
            dx /= l;
            dy /= l;
            dz /= l;
            double d = ax * dx + ay * dy + az * dz;
            ax -= d * dx;
            ay -= d * dy;
            az -= d * dz;
            l = Math.sqrt(ax * ax + ay * ay + az * az) + 1e-9;
            ax /= l;
            ay /= l;
            az /= l;
            double bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax, t = i / (n - 1.0);
            // empty: flat, a little open at the cuff, its start under the collar
            double wide = (1.78 - .24 * Math.sin(Math.PI * t) + .07 * Math.sin(9 * t + side)) * (.45 + .55 * smooth(t / .10));
            double deep = .46 + .08 * Math.pow(Math.sin(11 * t + 1.3 * side), 2) + .26 * smooth((t - .72) / .28);
            for (int j = 0; j < w; ++j) {
                int o = 3 * (i * w + j);
                double c = COS[j] * wide, s = SIN[j] * deep, nc = COS[j] / wide, ns = SIN[j] / deep;
                double x = ax * c + bx * s, y = ay * c + by * s, z = az * c + bz * s;
                RING[o] = C[3 * i] + x;
                RING[o + 1] = C[3 * i + 1] + y;
                RING[o + 2] = C[3 * i + 2] + z;
                IN[o] = C[3 * i] + .80 * x;
                IN[o + 1] = C[3 * i + 1] + .80 * y;
                IN[o + 2] = C[3 * i + 2] + .80 * z;
                RN[o] = ax * nc + bx * ns;
                RN[o + 1] = ay * nc + by * ns;
                RN[o + 2] = az * nc + bz * ns;
            }
        }
        laidOutside(n, w, side);
        Tile tile = (side < 0 ? SLEEVE_R : SLEEVE_L)[size];
        pen.color(255, 255, 255);
        for (int i = 0; i + 1 < n; ++i) {
            for (int j = 0; j < SIDES; ++j) {
                for (int q = 0; q < 4; ++q) {
                    int x = i + (q == 1 || q == 2 ? 1 : 0), y = j + (q >= 2 ? 1 : 0), o = 3 * (x * w + y);
                    pen.cloth(RN[o], RN[o + 1], RN[o + 2]);
                    pen.put(RING[o], RING[o + 1], RING[o + 2], tile.u(y / (double) SIDES), tile.v(x / (n - 1.0)));
                }
            }
        }
        pen.color(LINING);   // its lining is only seen from the cuff: none near the shoulder, where it would show through
        for (int i = n / 2; i + 1 < n; ++i) {
            for (int j = 0; j < SIDES; ++j) {
                for (int q = 3; q >= 0; --q) {
                    int o = 3 * ((i + (q == 1 || q == 2 ? 1 : 0)) * w + j + (q >= 2 ? 1 : 0));
                    pen.cloth(-RN[o], -RN[o + 1], -RN[o + 2]);
                    pen.put(IN[o], IN[o + 1], IN[o + 2], PU, PV);
                }
            }
        }
        pen.color(CUFF);
        pen.cloth(dx, dy, dz);
        for (int j = 0; j < SIDES; ++j) {
            int o = 3 * ((n - 1) * w + j);
            pen.put(RING[o], RING[o + 1], RING[o + 2], PU, PV);
            pen.put(IN[o], IN[o + 1], IN[o + 2], PU, PV);
            pen.put(IN[o + 3], IN[o + 4], IN[o + 5], PU, PV);
            pen.put(RING[o + 3], RING[o + 4], RING[o + 5], PU, PV);
        }
        if (size == 0) {   // its two gold buttons, on both its flat sides
            for (double t = 80 / 90.0; t < 1; t += 6 / 90.0) {
                button(pen, t * (n - 1), w, 3);
                button(pen, t * (n - 1), w, SIDES - 3);
            }
        }
    }

    private static final double[] BC = new double[3], BN = new double[3], BD = new double[3];

    private static void button(Pen pen, double at, int w, int j) {
        int i = (int) at;
        double f = at - i;
        for (int x = 0; x < 3; ++x) {
            double a = RING[3 * (i * w + j) + x], b = RING[3 * ((i + 1) * w + j) + x], c = C[3 * i + x], d = C[3 * (i + 1) + x];
            BC[x] = a + (b - a) * f;
            BD[x] = d - c;
            BN[x] = BC[x] - (c + (d - c) * f);
        }
        unit(BN);
        double ax = BN[1] * BD[2] - BN[2] * BD[1], ay = BN[2] * BD[0] - BN[0] * BD[2], az = BN[0] * BD[1] - BN[1] * BD[0];
        double l = Math.sqrt(ax * ax + ay * ay + az * az) + 1e-9;
        ax /= l;
        ay /= l;
        az /= l;
        double bx = BN[1] * az - BN[2] * ay, by = BN[2] * ax - BN[0] * az, bz = BN[0] * ay - BN[1] * ax;
        pen.color(GOLD);
        pen.cloth(BN[0], BN[1], BN[2]);
        for (int q = 0; q < 3; ++q) {   // an octagon in three quads
            int[] c = q == 0 ? new int[] { 0, 1, 2, 3 } : q == 1 ? new int[] { 0, 3, 4, 7 } : new int[] { 7, 4, 5, 6 };
            for (int v : c) {
                corner(pen, v, .30, .14, ax, ay, az, bx, by, bz);
            }
        }
        pen.color(GOLD_EDGE);
        for (int v = 0; v < 8; ++v) {
            double c = Math.cos(Math.PI * (v + .5) / 4), s = Math.sin(Math.PI * (v + .5) / 4);
            pen.cloth(ax * c + bx * s, ay * c + by * s, az * c + bz * s);
            corner(pen, v, .30, .14, ax, ay, az, bx, by, bz);
            corner(pen, v, .36, 0, ax, ay, az, bx, by, bz);
            corner(pen, v + 1, .36, 0, ax, ay, az, bx, by, bz);
            corner(pen, v + 1, .30, .14, ax, ay, az, bx, by, bz);
        }
    }

    private static void corner(Pen pen, int v, double r, double out, double ax, double ay, double az, double bx, double by, double bz) {
        double c = Math.cos(Math.PI * v / 4) * r, s = Math.sin(Math.PI * v / 4) * r;
        pen.put(BC[0] + BN[0] * out + ax * c + bx * s, BC[1] + BN[1] * out + ay * c + by * s, BC[2] + BN[2] * out + az * c + bz * s, PU, PV);
    }

    private static void unit(double[] a) {
        double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]) + 1e-9;
        a[0] /= l;
        a[1] /= l;
        a[2] /= l;
    }

    /** The nearest point of the panel to a point, among one in step of those from x0 to x1, y0 to y1 (its number), or -1 if it is farther than r. */
    private static int nearest(double[] p, int o, int x0, int x1, int y0, int y1, int step, double r) {
        int best = -1;
        double least = r * r;
        for (int x = x0; x <= x1; x += step) {
            for (int y = y0; y <= y1; y += step) {
                int v = 3 * (x * pm + y);
                double dx = p[o] - P[v], dy = p[o + 1] - P[v + 1], dz = p[o + 2] - P[v + 2], d = dx * dx + dy * dy + dz * dz;
                if (d < least) {
                    least = d;
                    best = x * pm + y;
                }
            }
        }
        return best;
    }

    /** A sleeve lies on the jacket: what would come through its lining goes back into its thickness; past its edges it hangs as it wants. */
    private static void laidOutside(int n, int w, int side) {
        int half = pn / 2, step = Math.max(1, pn / 27), from = side < 0 ? 0 : half - 2 * step, to = side < 0 ? half + 2 * step : pn - 1, by = 5 * step;
        for (int i = 0; i < n; ++i) {
            double start = 1 - smooth((i / (n - 1.0) / .40 - .6) / .4);
            int c = nearest(C, 3 * i, from, to, 0, pm - 1, step, 4.6);
            if (c < 0) {
                continue;
            }
            int cx = c / pm, cy = c % pm;
            for (int j = 0; j < w; ++j) {
                int o = 3 * (i * w + j), v = nearest(RING, o, Math.max(from, cx - by), Math.min(to, cx + by), Math.max(0, cy - by), Math.min(pm - 1, cy + by), step, 2.4);
                if (v < 0) {
                    continue;
                }
                int e = 3 * v;
                double h = (RING[o] - P[e]) * N[e] + (RING[o + 1] - P[e + 1]) * N[e + 1] + (RING[o + 2] - P[e + 2]) * N[e + 2];
                if (h >= .06) {
                    continue;
                }
                double in = Math.min(Math.min(v / pm, pn - 1 - v / pm), pm - 1 - v % pm) / (double) step;   // how far it is from its edges
                double up = Math.max(start, smooth((in - .5) / 2) * (1 - smooth((-h - 1.0) / .6))) * (.06 - h);
                for (int x = 0; x < 3; ++x) {
                    RING[o + x] += N[e + x] * up;
                    IN[o + x] += N[e + x] * up;
                }
            }
        }
    }

    // ---------------------------------------------------------------- its collar

    private static final int AROUND = 33, STAND = 4, FOLDED = 7;
    private static final double SPAN = 2.2, TOP = 3.0, FOOT = .45, HIGH = .88;
    /** In the space of his torso from its neck: the collar outside and inside, what joins it to the jacket, its flap over and under. */
    private static final double[] C_OUT = new double[3 * AROUND * STAND], C_IN = C_OUT.clone(), C_YOKE = C_OUT.clone(),
            C_FLAP = new double[3 * AROUND * FOLDED], C_UNDER = C_FLAP.clone(), Q = C_FLAP.clone(), QN = C_FLAP.clone();
    private static final double[] PHI = new double[AROUND];
    private static int yoke0, yoke1;

    /** A point of a squarish ring around his neck: phi 0 behind him, positive to his left. */
    private static void ring(double phi, double rx, double rz, double y, double[] out, int o) {
        double s = Math.sin(phi), c = Math.cos(phi), r = Math.pow(Math.pow(Math.abs(s / rx), 3.2) + Math.pow(Math.abs(c / rz), 3.2), -1 / 3.2);
        out[o] = s * r;
        out[o + 1] = y;
        out[o + 2] = -c * r;
    }

    static {
        double[] g = new double[3];
        yoke0 = AROUND;
        for (int i = 0; i < AROUND; ++i) {
            double f = PHI[i] = -SPAN + 2 * SPAN * i / (AROUND - 1);
            ring(f, 1, 1, 0, g, 0);
            boolean yoke = Math.abs(f) < SPAN * .80;
            if (yoke) {
                yoke0 = Math.min(yoke0, i);
                yoke1 = i;
            }
            for (int j = 0; j < STAND; ++j) {
                double v = j / (STAND - 1.0);
                int o = 3 * (i * STAND + j);
                ring(f, 4.9 + .40 * v, 4.75 + .50 * v, -.2 + (TOP + .5) * v, C_OUT, o);
                for (int x = 0; x < 3; ++x) {
                    C_IN[o + x] = C_OUT[o + x] - g[x] * .06;
                    C_OUT[o + x] += g[x] * .10;
                }
                ring(f, 4.95 - 1.5 * v, 4.85 - 2.6 * v, -.15 + .55 * v, C_YOKE, o);
            }
            double low = -.75 + .15 * smooth((Math.abs(f) / SPAN - .72) / .28), up = .3 + TOP + .12;
            for (int j = 0; j < FOLDED; ++j) {
                double q = j / (FOLDED - 1.0);
                int o = 3 * (i * FOLDED + j);
                ring(f, 5.38 + .50 * q, 5.33 + .50 * q, up - (up - low) * Math.pow(q, 1.1), C_UNDER, o);
                for (int x = 0; x < 3; ++x) {
                    C_FLAP[o + x] = C_UNDER[o + x] + g[x] * .20;
                }
            }
        }
    }

    private static final Box[] ARMS = { new Box(), new Box() };
    private static final double[] TURN = new double[9], AXIS = new double[3], ONE = new double[3];

    /**
     * The collar goes with his neck, its top more than its foot, so that it never comes before his mouth when his torso turns or
     * leans under his head. His arms lift it when they rise; raised over his head, it is caught between the arm and his cheek.
     */
    private static void collar(Pen pen, Part torso, Part head, SogiitaCloth cloth, float[] pose, int size) {
        double[] a = TURN, t = torso.m, h = head.m;
        for (int i = 0; i < 3; ++i) {   // his head seen from his torso, as an axis and an angle
            for (int j = 0; j < 3; ++j) {
                a[3 * i + j] = t[i] * h[j] + t[3 + i] * h[3 + j] + t[6 + i] * h[6 + j];
            }
        }
        double wx = a[7] - a[5], wy = a[2] - a[6], wz = a[3] - a[1], s = Math.sqrt(wx * wx + wy * wy + wz * wz);
        double angle = Math.min(1.5, Math.atan2(s / 2, (a[0] + a[4] + a[8] - 1) / 2));
        AXIS[0] = wx / (s + 1e-9);
        AXIS[1] = wy / (s + 1e-9);
        AXIS[2] = wz / (s + 1e-9);
        double[] free = { 1 - SogiitaCloth.raised(pose, SogiitaCloth.RARM), 1 - SogiitaCloth.raised(pose, SogiitaCloth.LARM) };
        for (int i = 0; i < 2; ++i) {
            ARMS[i].set(cloth.parts[SogiitaCloth.RARM + i], SogiitaCloth.RARM + i, .32, SogiitaCloth.COLLAR);
        }
        pen.color(WHITE);
        around(pen, C_OUT, 0, AROUND - 1, STAND, FOOT, HIGH, angle, torso, free, 1, null);
        around(pen, C_YOKE, yoke0, yoke1, STAND, FOOT, FOOT, angle, torso, free, 1, null);
        pen.color(LINING);
        around(pen, C_IN, 0, AROUND - 1, STAND, FOOT, HIGH, angle, torso, free, -1, null);
        pen.color(CUFF);
        around(pen, C_UNDER, 0, AROUND - 1, FOLDED, HIGH, FOOT, angle, torso, free, 1, null);
        pen.color(255, 255, 255);
        around(pen, C_FLAP, 0, AROUND - 1, FOLDED, HIGH, FOOT, angle, torso, free, -1, FLAP[size]);
    }

    /** One surface around his neck, its lines (m points) turned with his head from k0 to k1 of the way. face: the side its normals look at. */
    private static void around(Pen pen, double[] p, int i0, int i1, int m, double k0, double k1, double angle, Part torso, double[] free, int face, Tile tile) {
        for (int j = 0; j < m; ++j) {
            double q = angle * (k0 + (k1 - k0) * j / (m - 1.0)), c = Math.cos(q), s = Math.sin(q);
            double wx = AXIS[0], wy = AXIS[1], wz = AXIS[2];
            for (int i = 0; i < AROUND; ++i) {
                int o = 3 * (i * m + j);
                double x = p[o], y = p[o + 1], z = p[o + 2], d = (x * wx + y * wy + z * wz) * (1 - c);
                double rx = x * c + (wy * z - wz * y) * s + wx * d, ry = y * c + (wz * x - wx * z) * s + wy * d, rz = z * c + (wx * y - wy * x) * s + wz * d;
                Q[o] = torso.x(rx, ry, rz);
                Q[o + 1] = torso.y(rx, ry, rz);
                Q[o + 2] = torso.z(rx, ry, rz);
                for (int b = 0; b < 2; ++b) {
                    if (free[b] > 0) {
                        ONE[0] = Q[o];
                        ONE[1] = Q[o + 1];
                        ONE[2] = Q[o + 2];
                        ARMS[b].push(ONE, 0);
                        for (int e = 0; e < 3; ++e) {
                            Q[o + e] += (ONE[e] - Q[o + e]) * free[b];
                        }
                    }
                }
            }
        }
        normals(Q, AROUND, m, QN);
        for (int i = i0; i < i1; ++i) {
            for (int j = 0; j + 1 < m; ++j) {
                for (int q = 0; q < 4; ++q) {
                    int x = i + (q == 1 || q == 2 ? 1 : 0), y = j + (q >= 2 ? 1 : 0), o = 3 * (x * m + y);
                    pen.cloth(-QN[o] * face, -QN[o + 1] * face, -QN[o + 2] * face);
                    pen.put(Q[o], Q[o + 1], Q[o + 2], tile == null ? PU : tile.u((PHI[x] / SPAN + 1) / 2), tile == null ? PV : tile.v(y / (m - 1.0)));
                }
            }
        }
    }

    // ---------------------------------------------------------------- his headband

    private static final int TAIL_RINGS = (SogiitaCloth.TAIL_N - 1) * 2 + 1;
    private static final double[] L = new double[3 * TAIL_RINGS], W0 = L.clone(), W1 = L.clone(), WN = L.clone();

    private static void band(Pen pen, Part head, double[][] tails, int k) {
        double y0 = 5.2, y1 = 6.75, h = 4.42, i = h - .45;
        pen.color(BAND);
        for (int s = -1; s <= 1; s += 2) {
            quad(pen, head, 0, 0, s, -h * s, y0, s * h, h * s, y0, s * h, h * s, y1, s * h, -h * s, y1, s * h);
            quad(pen, head, s, 0, 0, s * h, y0, h * s, s * h, y0, -h * s, s * h, y1, -h * s, s * h, y1, h * s);
        }
        pen.color(BAND_EDGE);
        for (int up = 0; up < 2; ++up) {
            double y = up == 0 ? y0 : y1, n = up == 0 ? -1 : 1;
            for (int s = -1; s <= 1; s += 2) {
                quad(pen, head, 0, n, 0, -h, y, s * h, h, y, s * h, i, y, s * i, -i, y, s * i);
                quad(pen, head, 0, n, 0, s * h, y, -h, s * h, y, h, s * i, y, i, s * i, y, -i);
            }
        }
        pen.color(BAND);   // its knot
        double x = .75, a = 5.95 - .65, b = 5.95 + .65, c = -h - .95, d = -h + .05;
        for (int s = -1; s <= 1; s += 2) {
            double z = s < 0 ? c : d, y = s < 0 ? a : b;
            quad(pen, head, 0, 0, s, -x * s, a, z, x * s, a, z, x * s, b, z, -x * s, b, z);
            quad(pen, head, s, 0, 0, s * x, a, s < 0 ? c : d, s * x, a, s < 0 ? d : c, s * x, b, s < 0 ? d : c, s * x, b, s < 0 ? c : d);
            quad(pen, head, 0, s, 0, -x * s, y, d, x * s, y, d, x * s, y, c, -x * s, y, c);
        }
        for (int t = 0; t < 2; ++t) {
            tail(pen, head, tails[t], t, k);
        }
    }

    private static void quad(Pen pen, Part p, double nx, double ny, double nz, double... v) {
        double[] m = p.m;
        pen.cloth(m[0] * nx + m[1] * ny + m[2] * nz, m[3] * nx + m[4] * ny + m[5] * nz, m[6] * nx + m[7] * ny + m[8] * nz);
        for (int i = 0; i < 12; i += 3) {
            pen.put(p.x(v[i], v[i + 1], v[i + 2]), p.y(v[i], v[i + 1], v[i + 2]), p.z(v[i], v[i + 1], v[i + 2]), PU, PV);
        }
    }

    /** One of its two tails, a ribbon that twists, a shade where it turns over, its end cut slantwise. */
    private static void tail(Pen pen, Part head, double[] path, int which, int k) {
        int n = (SogiitaCloth.TAIL_N - 1) * k + 1;
        finer(path, 0, 3, SogiitaCloth.TAIL_N, k, L, 0, 3);
        double ax = head.m[1], ay = head.m[4], az = head.m[7];
        for (int i = 0; i < n; ++i) {
            int p = 3 * Math.max(0, i - 1), q = 3 * Math.min(n - 1, i + 1), o = 3 * i;
            double dx = L[q] - L[p], dy = L[q + 1] - L[p + 1], dz = L[q + 2] - L[p + 2], l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9;
            dx /= l;
            dy /= l;
            dz /= l;
            double d = ax * dx + ay * dy + az * dz;
            ax -= d * dx;
            ay -= d * dy;
            az -= d * dz;
            l = Math.sqrt(ax * ax + ay * ay + az * az) + 1e-9;
            ax /= l;
            ay /= l;
            az /= l;
            double u = i / (n - 1.0), r = twist(u, which), c = Math.cos(r), s = Math.sin(r), w = .66 * (1 + .25 * u);
            double sx = ax * c + (dy * az - dz * ay) * s, sy = ay * c + (dz * ax - dx * az) * s, sz = az * c + (dx * ay - dy * ax) * s;
            W0[o] = L[o] - sx * w;
            W0[o + 1] = L[o + 1] - sy * w;
            W0[o + 2] = L[o + 2] - sz * w;
            W1[o] = L[o] + sx * w;
            W1[o + 1] = L[o + 1] + sy * w;
            W1[o + 2] = L[o + 2] + sz * w;
            WN[o] = dy * sz - dz * sy;
            WN[o + 1] = dz * sx - dx * sz;
            WN[o + 2] = dx * sy - dy * sx;
        }
        int e = 3 * (n - 1), f = 3 * (n - 1 - (k > 1 ? 1 : 0));
        for (int x = 0; x < 3; ++x) {
            W0[e + x] = W1[e + x] - (W1[e + x] - W0[f + x]) * .9;
        }
        for (int i = 0; i + 1 < n; ++i) {
            double turn = Math.abs(Math.cos(twist((i + .5) / (n - 1.0), which)));
            for (int strip = 0; strip < 2; ++strip) {
                if (strip == 0) {
                    pen.color(TURNED);
                } else {
                    double q = .85 * smooth((.55 - turn) / .10);
                    pen.color(WHITE[0] + (FOLD[0] - WHITE[0]) * q, WHITE[1] + (FOLD[1] - WHITE[1]) * q, WHITE[2] + (FOLD[2] - WHITE[2]) * q);
                }
                for (int q = 0; q < 4; ++q) {
                    int o = 3 * (i + (q == 1 || q == 2 ? 1 : 0));
                    double g = strip == 0 ? (q < 2 ? 0 : .28) : (q < 2 ? .28 : 1);
                    pen.cloth(WN[o], WN[o + 1], WN[o + 2]);
                    pen.put(W0[o] + (W1[o] - W0[o]) * g, W0[o + 1] + (W1[o + 1] - W0[o + 1]) * g, W0[o + 2] + (W1[o + 2] - W0[o + 2]) * g, PU, PV);
                }
            }
        }
    }

    private static double twist(double u, int which) {
        return 1.5 * Math.sin(2.6 * u + which);
    }

}
