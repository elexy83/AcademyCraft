package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.hydrohand.HydroMotion;
import cn.academy.ability.vanilla.hydrohand.HydroMotion.V3;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;

import static cn.academy.ability.vanilla.hydrohand.HydroMotion.*;

/**
 * The chosen water of Hydro Hand (1D, POWER_DESIGN.md § 9.1) drawn in the game (client only), as the sheets draw it
 * (tools/hydrohand/redesign.py, animatic.py): the currents are ropes of hydro_rope.png (u along the current, v across
 * its width on screen, its upper-left side lit), the foam and the spray white with their shade (hydro_spray.png read
 * by the normal seen from the camera), the skirt of a hit a flat see-through teal, the ball Baba's pocket.
 * <p>
 * Everything is given in the sheets' frame (x, y level, z up) with the world's axes: x = x, y = -z, z = y. A Sink
 * gathers what is drawn by kind and draws it at the end, the white water first (it hides what is behind it), then the
 * wet ground, the water under the lace, the ropes, the pocket, the skirts and streaks. Not lit by the sheets' light:
 * the world's light dims it.
 * <p>
 * Its volume (2026-12-24 in game: « trop plat »): under the lace of the ropes, on the skirts and in the ball, a water
 * shaded by its surface's normal against a light from the sky (and a little from the eye's left), and a light streak
 * along the lit side of the currents, as the anime's ropes and masses have them (E06, POWER_DESIGN.md § 9.1). How
 * much: `volume`.
 */
public final class Water {

    private Water() {}

    public static final Identifier ROPE = Resources.getTexture("effects/hydro_rope"),
            SPRAY = Resources.getTexture("effects/hydro_spray"), POCKET = Resources.getTexture("effects/hydro_pocket"),
            POCKET_PATCH = Resources.getTexture("effects/hydro_pocket_patch"), FLAT = Resources.getTexture("effects/hydro_flat");

    private static RenderLayer layer(String name, Identifier tex, boolean cull, boolean depth) {
        return RenderLayer.of("academy_hydro_" + name, VertexFormats.POSITION_COLOR_TEXTURE_LIGHT, VertexFormat.DrawMode.QUADS,
                262144, false, true, RenderLayer.MultiPhaseParameters.builder()
                        .program(RenderPhase.TEXT_PROGRAM)
                        .texture(new RenderPhase.Texture(tex, true, false))
                        .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                        .writeMaskState(depth ? RenderPhase.ALL_MASK : RenderPhase.COLOR_MASK)
                        .cull(cull ? RenderPhase.ENABLE_CULLING : RenderPhase.DISABLE_CULLING)
                        .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                        .build(false));
    }

    /** The kinds of water, in the order they are drawn. */
    static final int L_SPRAY = 0, L_WET = 1, L_FILL = 2, L_ROPE = 3, L_PATCH = 4, L_FLAT = 5, L_POCKET = 6;
    private static final RenderLayer[] LAYERS = {
            layer("spray", SPRAY, true, true),
            layer("wet", FLAT, false, false),
            layer("fill", FLAT, true, false),
            layer("rope", ROPE, true, false),
            layer("pocket_patch", POCKET_PATCH, true, false),
            layer("flat", FLAT, false, false),
            layer("pocket", POCKET, false, false),
    };

    /** The anime's colours (water_looks.py), 0..1. */
    static final float[] PATCH = { 56 / 255f, 122 / 255f, 142 / 255f }, WHITE = { 1, 1, 1 },
            PUDDLE_EDGE = { 0.87f, 0.89f, 0.90f }, BLACK = { 0, 0, 0 };
    /**
     * The anime's mass (E06 1m22s, 1m24s: 75,140,165 / 48,115,140 / 34,78,104), its light side and its shadow pushed
     * apart so that the volume reads in the game's light: its light side, its tone, its shadow.
     */
    static final float[] MASS_LIGHT = { 105 / 255f, 165 / 255f, 190 / 255f }, MASS = { 48 / 255f, 115 / 255f, 140 / 255f },
            MASS_SHADOW = { 28 / 255f, 66 / 255f, 92 / 255f };

    /**
     * How the water shows its volume (sheet planche_volume, 2026-12-24): 0 as first ported (the lace alone: flat);
     * 1 A, a teal band on the side away from the light (the anime's thin ropes); 2 B, the anime's mass in three tones
     * under the lace; 3 C, glass: clear in the middle, denser and darker towards the edges. 1 to 3 add the light
     * streak and rounder currents. The user chose C (2026-12-24).
     */
    public static int volume = 3;

    /** Blocks of current along one width of hydro_rope.png. */
    static final double FLOW_PERIOD = 2.0;
    /** The lit side of the ropes on screen. */
    private static final double UP_LEFT_X = -0.50, UP_LEFT_Y = 0.62;
    /** The radius of the lit sphere in hydro_spray.png (a little inside its disc). */
    private static final double MATCAP_K = 0.48;

    /** How a rope is drawn (animatic.py current()). */
    public static final class Style {
        double body = 0.11, tip = 0.075, tail = 0.025, flow = 0.35, a = 0.45, b = 0.82, flat = 0.65, uscale = 1.0;
        /** The ends in blocks (the armour's long body), instead of a and b. */
        double end0 = -1, end1 = -1;
        /** The twist of the ribbon (degrees), 0: its width level (the armour, the spout). */
        double twist = 20;
        boolean up;

        public Style() {}

        Style body(double body, double tip, double tail) {
            this.body = body;
            this.tip = tip;
            this.tail = tail;
            return this;
        }
    }

    static final Style DEFAULT = new Style();

    /** u (across from it), v (across, the other way), d: a frame round d. */
    static V3[] basis(V3 d) {
        d = d.norm();
        V3 u = V3.Z.sub(d.mul(V3.Z.dot(d)));
        if (u.len() < 1e-4) {
            u = V3.X.sub(d.mul(V3.X.dot(d)));
        }
        u = u.norm();
        return new V3[] { u, d.cross(u), d };
    }

    /** What is drawn in one render call. */
    public static final class Sink {

        private final float[][] data = new float[LAYERS.length][];
        private final int[] count = new int[LAYERS.length];
        /** The render origin (world, Minecraft's axes) and the camera (the sheets' frame). */
        final double ox, oy, oz;
        final V3 eye, right, up, fwd;
        /** Where the water's volume is lit from: the sky, a little from the eye and its left. */
        final V3 sun;
        final int light;
        /** Water nearer than this to the eye fades away (the player's own currents in first person), 0: none. */
        double nearFade;
        float alpha = 1;

        public Sink(Vec3d origin, int light) {
            ox = origin.x;
            oy = origin.y;
            oz = origin.z;
            this.light = light;
            Camera cam = MinecraftClient.getInstance().gameRenderer.getCamera();
            Vec3d p = cam.getPos();
            eye = v(p.x, -p.z, p.y);
            Quaternionf q = cam.getRotation();
            right = sheet(q.transform(new Vector3f(1, 0, 0)));
            up = sheet(q.transform(new Vector3f(0, 1, 0)));
            fwd = sheet(q.transform(new Vector3f(0, 0, -1)));
            sun = V3.Z.mul(0.75).add(fwd, -0.35).add(right, -0.30).norm();
        }

        private static V3 sheet(Vector3f m) {
            return v(m.x, -m.z, m.y);
        }

        private void put(int layer, V3 p, float r, float g, float b, float a, double u, double vv) {
            float[] d = data[layer];
            int n = count[layer] * 9;
            if (d == null || n + 9 > d.length) {
                float[] grown = new float[Math.max(4096, d == null ? 0 : d.length * 2)];
                if (d != null) {
                    System.arraycopy(d, 0, grown, 0, n);
                }
                data[layer] = d = grown;
            }
            if (nearFade > 0) {
                a *= (float) smooth(nearFade * 0.35, nearFade, p.dist(eye));
            }
            d[n] = (float) (p.x - ox);
            d[n + 1] = (float) (p.z - oy);
            d[n + 2] = (float) (-p.y - oz);
            d[n + 3] = r;
            d[n + 4] = g;
            d[n + 5] = b;
            d[n + 6] = a * alpha;
            d[n + 7] = (float) u;
            d[n + 8] = (float) vv;
            ++count[layer];
        }

        /** Draws what was gathered, with the matrix of the render origin. */
        public void flush(VertexConsumerProvider vcp, Matrix4f pose) {
            for (int l = 0; l < LAYERS.length; ++l) {
                if (count[l] == 0) {
                    continue;
                }
                VertexConsumer vc = vcp.getBuffer(LAYERS[l]);
                float[] d = data[l];
                for (int i = 0, n = count[l] * 9; i < n; i += 9) {
                    vc.vertex(pose, d[i], d[i + 1], d[i + 2]).color(d[i + 3], d[i + 4], d[i + 5], Math.min(1, d[i + 6]))
                            .texture(d[i + 7], d[i + 8]).light(light);
                }
                count[l] = 0;
            }
        }

        // ---------------------------------------------------------------- tubes

        /** The texture coordinates of hydro_spray.png for a normal (unit, the sheets' frame) seen from the camera. */
        private double[] matcap(V3 n) {
            double x = n.dot(right), y = n.dot(up), z = -n.dot(fwd);
            if (z < 0) {
                double l = Math.hypot(x, y);
                if (l > 1e-9) {
                    x /= l;
                    y /= l;
                }
            }
            return new double[] { 0.5 + MATCAP_K * x, 0.5 - MATCAP_K * y };
        }

        /**
         * The water under the lace at a point p of its surface (n: its normal, unit, outwards): its colour into rgb, and
         * how opaque it is, by `volume` (0: none).
         */
        float fill(V3 p, V3 n, float[] rgb) {
            double d = n.dot(sun);
            switch (volume) {
                case 1 -> {
                    System.arraycopy(MASS_SHADOW, 0, rgb, 0, 3);
                    return (float) (0.72 * smooth(0.25, -0.35, d));
                }
                case 2 -> {
                    System.arraycopy(d > 0.30 ? MASS_LIGHT : d > -0.25 ? MASS : MASS_SHADOW, 0, rgb, 0, 3);
                    return d > 0.30 ? 0.42f : d > -0.25 ? 0.58f : 0.75f;
                }
                case 3 -> {
                    V3 e = eye.sub(p);
                    double l = e.len(), f = 1 - (l < 1e-6 ? 1 : Math.abs(n.dot(e)) / l), k = smooth(0.45, -0.45, d);
                    for (int i = 0; i < 3; ++i) {
                        rgb[i] = (float) (MASS_LIGHT[i] + (MASS_SHADOW[i] - MASS_LIGHT[i]) * k);
                    }
                    return (float) (0.05 + 0.85 * Math.pow(f, 1.6));
                }
                default -> {
                    return 0;
                }
            }
        }

        private final float[] tone = new float[3];

        private void putFill(int layer, V3 p, V3 n, float alpha) {
            putFill(layer, p, n, alpha, 0);
        }

        /** least: a sheet of water (a skirt) never clearer than this, whichever way it faces. */
        private void putFill(int layer, V3 p, V3 n, float alpha, float least) {
            float a = Math.max(least, fill(p, n, tone));
            put(layer, p, tone[0], tone[1], tone[2], a * alpha, 0.5, 0.5);
        }

        /**
         * A tube along pts (tail first, redesign.py tube()): round, or flattened (flat < 1, its width along across);
         * radius(t) its half width; a rounded front (front) and a point at the tail. layer: L_ROPE (the rope's texture
         * across its width on screen, u0 sliding it), L_SPRAY (the white water) or L_FLAT (one colour).
         */
        void tube(List<V3> pts, DoubleUnaryOperator radius, int layer, int n, double flat, double lumps, int seed,
                  boolean front, double uscale, double u0, Across across, float[] rgb, float alpha) {
            int m = pts.size();
            if (m < 2) {
                return;
            }
            double[] Ls = new double[m];
            for (int i = 1; i < m; ++i) {
                Ls[i] = Ls[i - 1] + pts.get(i).dist(pts.get(i - 1));
            }
            double L = Ls[m - 1];
            if (L < 1e-5) {
                return;
            }
            V3[] T = new V3[m], U = new V3[m];
            for (int i = 0; i < m; ++i) {
                T[i] = pts.get(Math.min(i + 1, m - 1)).sub(pts.get(Math.max(i - 1, 0))).norm();
            }
            V3 u = basis(T[0])[0];
            for (int i = 0; i < m; ++i) {
                V3 h = across != null ? across.at(Ls[i] / L, pts.get(i), T[i]) : u;
                V3 w = h.sub(T[i].mul(h.dot(T[i])));
                u = w.len() < 1e-9 ? basis(T[i])[0] : w.norm();
                U[i] = u;
            }
            List<double[]> rings = new ArrayList<>(m + 7);   // c, t, u, r, th, l, tilt (normals of the front's rounding)
            for (int i = 0; i < m; ++i) {
                double r = radius.applyAsDouble(Ls[i] / L) *
                        (1 + lumps * (0.6 * Math.sin(Ls[i] * 11 + seed) + 0.4 * Math.sin(Ls[i] * 23 + 2 * seed)));
                rings.add(ring(pts.get(i), T[i], U[i], r, r * flat, Ls[i], 0));
            }
            double rEnd = radius.applyAsDouble(1.0), rStart = radius.applyAsDouble(0.0);
            V3 last = pts.get(m - 1);
            if (front) {
                for (int j = 1; j < 7; ++j) {
                    double ph = Math.PI / 2 * j / 7;
                    rings.add(ring(last.add(T[m - 1], rEnd * 0.9 * Math.sin(ph)), T[m - 1], U[m - 1], rEnd * Math.cos(ph),
                            rEnd * flat * Math.cos(ph), L + rEnd * 0.9 * Math.sin(ph), ph));
                }
            }
            V3 tailP = pts.get(0).add(T[0], -rStart * 0.8), headP = last.add(T[m - 1], front ? rEnd * 0.9 : 0);
            emitTube(rings, n, layer, tailP, -rStart * 0.8, T[0], headP, L + (front ? rEnd * 0.9 : 0), T[m - 1],
                    uscale, u0, rgb, alpha);
        }

        private static double[] ring(V3 c, V3 t, V3 u, double r, double th, double l, double tilt) {
            return new double[] { c.x, c.y, c.z, t.x, t.y, t.z, u.x, u.y, u.z, r, th, l, tilt };
        }

        private void emitTube(List<double[]> rings, int n, int layer, V3 tailP, double tailL, V3 tailT, V3 headP,
                              double headL, V3 headT, double uscale, double u0, float[] rgb, float alpha) {
            int R = rings.size();
            V3[][] P = new V3[R][n];
            double[][] VV = new double[R][n], UU = new double[R][n];
            boolean filled = layer == L_ROPE && volume > 0;
            V3[][] N = filled ? new V3[R][n] : null;
            V3 lastPw = null;
            for (int j = 0; j < R; ++j) {
                double[] g = rings.get(j);
                V3 c = v(g[0], g[1], g[2]), t = v(g[3], g[4], g[5]), u = v(g[6], g[7], g[8]), w = t.cross(u);
                double r = g[9], th = g[10], tilt = g[12];
                V3 pw = null;
                if (layer == L_ROPE) {
                    double px = -t.dot(up), py = t.dot(right), pl = Math.hypot(px, py);
                    if (pl > 1e-6) {
                        px /= pl;
                        py /= pl;
                        if (px * UP_LEFT_X + py * UP_LEFT_Y < 0) {
                            px = -px;
                            py = -py;
                        }
                        pw = right.mul(px).add(up, py);
                        lastPw = pw;
                    } else {
                        pw = lastPw;
                    }
                }
                double hw = 1e-9;
                double[] offs = new double[n];
                for (int k = 0; k < n; ++k) {
                    double a = TAU * k / n, ca = Math.cos(a), sa = Math.sin(a);
                    V3 p = c.add(u, r * ca).add(w, th * sa);
                    P[j][k] = p;
                    if (filled) {
                        V3 nr = u.mul(ca * Math.max(th, 1e-6)).add(w, sa * Math.max(r, 1e-6)).norm();
                        N[j][k] = nr.mul(Math.cos(tilt)).add(t, Math.sin(tilt)).norm();
                    }
                    if (layer == L_ROPE) {
                        offs[k] = pw == null ? 0 : p.sub(c).dot(pw);
                        hw = Math.max(hw, Math.abs(offs[k]));
                    } else if (layer == L_SPRAY) {
                        V3 nr = u.mul(ca * Math.max(th, 1e-6)).add(w, sa * Math.max(r, 1e-6)).norm();
                        V3 nn = nr.mul(Math.cos(tilt)).add(t, Math.sin(tilt)).norm();
                        double[] uv = matcap(nn);
                        UU[j][k] = uv[0];
                        VV[j][k] = uv[1];
                    }
                }
                if (layer == L_ROPE) {
                    for (int k = 0; k < n; ++k) {
                        double vb = pw == null ? 0.5 : Math.min(0.995, Math.max(0.005, offs[k] / hw * 0.5 + 0.5));
                        VV[j][k] = 1 - vb;
                        UU[j][k] = (g[11] + u0) * uscale / FLOW_PERIOD;
                    }
                } else if (layer == L_FLAT) {
                    for (int k = 0; k < n; ++k) {
                        UU[j][k] = VV[j][k] = 0.5;
                    }
                }
            }
            if (filled) {
                emitFill(P, N, tailP, tailT.mul(-1), headP, headT, alpha);
            }
            float r = rgb[0], gg = rgb[1], b = rgb[2];
            for (int j = 0; j + 1 < R; ++j) {
                for (int k = 0; k < n; ++k) {
                    int k1 = (k + 1) % n;
                    put(layer, P[j][k], r, gg, b, alpha, UU[j][k], VV[j][k]);
                    put(layer, P[j][k1], r, gg, b, alpha, UU[j][k1], VV[j][k1]);
                    put(layer, P[j + 1][k1], r, gg, b, alpha, UU[j + 1][k1], VV[j + 1][k1]);
                    put(layer, P[j + 1][k], r, gg, b, alpha, UU[j + 1][k], VV[j + 1][k]);
                }
            }
            // the point at the tail and the front
            double[] tuv = capUv(layer, tailT.mul(-1), tailL, uscale, u0), huv = capUv(layer, headT, headL, uscale, u0);
            for (int k = 0; k < n; ++k) {
                int k1 = (k + 1) % n;
                put(layer, tailP, r, gg, b, alpha, tuv[0], tuv[1]);
                put(layer, P[0][k1], r, gg, b, alpha, UU[0][k1], VV[0][k1]);
                put(layer, P[0][k], r, gg, b, alpha, UU[0][k], VV[0][k]);
                put(layer, P[0][k], r, gg, b, alpha, UU[0][k], VV[0][k]);
                put(layer, headP, r, gg, b, alpha, huv[0], huv[1]);
                put(layer, P[R - 1][k], r, gg, b, alpha, UU[R - 1][k], VV[R - 1][k]);
                put(layer, P[R - 1][k1], r, gg, b, alpha, UU[R - 1][k1], VV[R - 1][k1]);
                put(layer, P[R - 1][k1], r, gg, b, alpha, UU[R - 1][k1], VV[R - 1][k1]);
            }
        }

        /** The water under the lace of a tube (its rings' points and normals, as emitTube has them). */
        private void emitFill(V3[][] P, V3[][] N, V3 tailP, V3 tailN, V3 headP, V3 headN, float alpha) {
            int R = P.length, n = P[0].length;
            for (int j = 0; j + 1 < R; ++j) {
                for (int k = 0; k < n; ++k) {
                    int k1 = (k + 1) % n;
                    putFill(L_FILL, P[j][k], N[j][k], alpha);
                    putFill(L_FILL, P[j][k1], N[j][k1], alpha);
                    putFill(L_FILL, P[j + 1][k1], N[j + 1][k1], alpha);
                    putFill(L_FILL, P[j + 1][k], N[j + 1][k], alpha);
                }
            }
            for (int k = 0; k < n; ++k) {
                int k1 = (k + 1) % n;
                putFill(L_FILL, tailP, tailN, alpha);
                putFill(L_FILL, P[0][k1], N[0][k1], alpha);
                putFill(L_FILL, P[0][k], N[0][k], alpha);
                putFill(L_FILL, P[0][k], N[0][k], alpha);
                putFill(L_FILL, headP, headN, alpha);
                putFill(L_FILL, P[R - 1][k], N[R - 1][k], alpha);
                putFill(L_FILL, P[R - 1][k1], N[R - 1][k1], alpha);
                putFill(L_FILL, P[R - 1][k1], N[R - 1][k1], alpha);
            }
        }

        private double[] capUv(int layer, V3 normal, double l, double uscale, double u0) {
            if (layer == L_ROPE) {
                return new double[] { (l + u0) * uscale / FLOW_PERIOD, 0.5 };
            }
            if (layer == L_SPRAY) {
                return matcap(normal.norm());
            }
            return new double[] { 0.5, 0.5 };
        }

        /**
         * A current of the chosen water along pts, tail first (animatic.py current()): a flattened rope, its texture
         * anchored at the head and drifting back along it; a short current (coming out) is thinner. scale: thinner as
         * it pours into something.
         */
        public void rope(List<V3> pts, double t, int seed, double scale, Style st) {
            if (pts.size() < 2 || scale < 0.03) {
                return;
            }
            double[] Lr = new double[1];
            List<V3> rs = resample(pts, 48, Lr);
            double L = Lr[0];
            if (L < 0.04) {
                return;
            }
            double k = (0.55 + 0.45 * Math.min(1.0, L / 1.4)) * scale * (volume == 2 ? 1.15 : 1);
            double a = st.a, b = st.b;
            if (st.end0 >= 0) {
                a = Math.min(0.45, st.end0 / L);
                b = Math.max(0.82, 1 - st.end1 / L);
            }
            double body = st.body * k, tip = st.tip * k, tail = st.tail * k, fa = a, fb = b;
            DoubleUnaryOperator radius = u -> tail + (body - tail) * smooth(0.0, fa, u) + (tip - body) * smooth(fb, 1.0, u);
            Across across = st.up ? UP : ribbon(st.twist, seed, t);
            double flat = volume > 0 ? st.flat + (1 - st.flat) * 0.6 : st.flat;
            tube(rs, radius, L_ROPE, 12, flat, 0.08, seed, true, st.uscale, -L + st.flow * t, across, WHITE, 1);
            if (volume > 0) {
                streak(rs, radius, 0.022 * k);
            }
        }

        /** The light streak of a current (E06 5m04s, 7m06s): a band white at 65 % along its lit side, off the contour. */
        private void streak(List<V3> pts, DoubleUnaryOperator radius, double width) {
            int m = pts.size();
            double[] Ls = new double[m];
            for (int i = 1; i < m; ++i) {
                Ls[i] = Ls[i - 1] + pts.get(i).dist(pts.get(i - 1));
            }
            double L = Ls[m - 1];
            List<V3> line = new ArrayList<>(m);
            for (int i = 0; i < m; ++i) {
                double u = Ls[i] / L;
                if (u < 0.12 || u > 0.9) {
                    continue;
                }
                V3 T = pts.get(Math.min(i + 1, m - 1)).sub(pts.get(Math.max(i - 1, 0))).norm();
                V3 lit = sun.sub(T.mul(sun.dot(T)));
                lit = lit.len() < 1e-3 ? basis(T)[0] : lit.norm();
                line.add(pts.get(i).add(lit, radius.applyAsDouble(u) * 0.86));
            }
            if (line.size() > 1) {
                white(line, u -> width * Math.pow(Math.sin(Math.PI * u), 0.6), L_FLAT, 0.85f, 5, false);
            }
        }

        /** A thin white tube (the hit's ring and swirls, the needles' trails: L_SPRAY), or a streak (L_FLAT). */
        void white(List<V3> pts, DoubleUnaryOperator radius, int layer, float alpha, int n, boolean front) {
            tube(pts, radius, layer, n, 1.0, 0, 0, front, 1, 0, null, WHITE, alpha);
        }

        // ---------------------------------------------------------------- the rest

        /** A ball of foam facing the camera (the matcap as it is). */
        void ball(V3 c, double r) {
            if (r < 0.002) {
                return;
            }
            V3 R = right.mul(r), Up = up.mul(r);
            put(L_SPRAY, c.sub(R).sub(Up), 1, 1, 1, 1, 0, 1);
            put(L_SPRAY, c.add(R).sub(Up), 1, 1, 1, 1, 1, 1);
            put(L_SPRAY, c.add(R).add(Up), 1, 1, 1, 1, 1, 0);
            put(L_SPRAY, c.sub(R).add(Up), 1, 1, 1, 1, 0, 0);
        }

        /** A drop, stretched along its flight d. */
        void drop(V3 c, double r, V3 d, double stretch) {
            if (r < 0.002) {
                return;
            }
            V3 view = c.sub(eye).norm();
            V3 along = d.sub(view.mul(d.dot(view)));
            double la = along.len();
            if (la < 1e-4) {
                ball(c, r);
                return;
            }
            along = along.mul(1 / la);
            V3 side = along.cross(view).norm();
            double half = r + (r * stretch - r) * la;
            V3 A = along.mul(half), S = side.mul(r);
            // turned so that it faces the camera
            put(L_SPRAY, c.sub(A).sub(S), 1, 1, 1, 1, 0, 1);
            put(L_SPRAY, c.add(A).sub(S), 1, 1, 1, 1, 1, 1);
            put(L_SPRAY, c.add(A).add(S), 1, 1, 1, 1, 1, 0);
            put(L_SPRAY, c.sub(A).add(S), 1, 1, 1, 1, 0, 0);
        }

        /** Baba's pocket: its teal patches (on its sphere, the front half), its white rim facing the camera. */
        void pocket(V3 c, double R, float alpha) {
            if (R < 0.02) {
                return;
            }
            int nu = 24, nv = 12;
            for (int i = 0; i < nv; ++i) {
                double t0 = Math.PI * i / nv, t1 = Math.PI * (i + 1) / nv;
                for (int k = 0; k < nu; ++k) {
                    double p0 = TAU * k / nu, p1 = TAU * (k + 1) / nu;
                    V3 a = sph(c, R, t0, p0), b = sph(c, R, t1, p0), cc = sph(c, R, t1, p1), d = sph(c, R, t0, p1);
                    if (volume > 0) {        // the water inside, its near half (round, shaded)
                        putFill(L_FILL, a, a.sub(c).norm(), 0.8f * alpha);
                        putFill(L_FILL, b, b.sub(c).norm(), 0.8f * alpha);
                        putFill(L_FILL, cc, cc.sub(c).norm(), 0.8f * alpha);
                        putFill(L_FILL, d, d.sub(c).norm(), 0.8f * alpha);
                    }
                    double u0 = (double) k / nu, u1 = (double) (k + 1) / nu, v0 = (double) i / nv, v1 = (double) (i + 1) / nv;
                    put(L_PATCH, a, 1, 1, 1, alpha, u0, v0);
                    put(L_PATCH, b, 1, 1, 1, alpha, u0, v1);
                    put(L_PATCH, cc, 1, 1, 1, alpha, u1, v1);
                    put(L_PATCH, d, 1, 1, 1, alpha, u1, v0);
                }
            }
            V3 Rr = right.mul(R), Up = up.mul(R);
            put(L_POCKET, c.sub(Rr).sub(Up), 1, 1, 1, alpha, 0, 1);
            put(L_POCKET, c.add(Rr).sub(Up), 1, 1, 1, alpha, 1, 1);
            put(L_POCKET, c.add(Rr).add(Up), 1, 1, 1, alpha, 1, 0);
            put(L_POCKET, c.sub(Rr).add(Up), 1, 1, 1, alpha, 0, 0);
        }

        private static V3 sph(V3 c, double R, double th, double ph) {
            return c.add(Math.sin(th) * Math.cos(ph) * R, Math.sin(th) * Math.sin(ph) * R, Math.cos(th) * R);
        }

        /**
         * The skirt of a hit round c, opening against d (where the water came from), its rim ragged
         * (redesign.py crown()): see-through teal. Returns the rim.
         */
        List<V3> crown(V3 c, V3 d, double r0, double r1, double back, int n, int m, double rag, int seed, float alpha) {
            V3[] f = basis(d);
            Random rnd = new Random(seed);
            double[] jag = new double[n];
            for (int k = 0; k < n; ++k) {
                jag[k] = 1 + rag * (rnd.nextDouble() - 0.5) * 2;
            }
            double[] sm = new double[n];
            for (int k = 0; k < n; ++k) {
                sm[k] = (jag[(k + n - 1) % n] + 2 * jag[k] + jag[(k + 1) % n]) / 4;
            }
            V3[][] P = new V3[m + 1][n];
            for (int j = 0; j <= m; ++j) {
                double fj = (double) j / m;
                for (int k = 0; k < n; ++k) {
                    double a = TAU * k / n;
                    V3 radial = f[0].mul(Math.cos(a)).add(f[1], Math.sin(a));
                    double R = r0 + (r1 - r0) * fj * (1 + (sm[k] - 1) * fj);
                    P[j][k] = c.add(f[2], -back * Math.pow(fj, 0.7)).add(radial, R);
                }
            }
            V3[][] N = volume > 0 ? skirtNormals(P, n, m) : null;
            for (int j = 0; j < m; ++j) {
                for (int k = 0; k < n; ++k) {
                    int k1 = (k + 1) % n;
                    if (N != null) {         // shaded like the masses (both sides seen: the normal faces the eye)
                        putFill(L_FLAT, P[j][k], N[j][k], alpha, 0.32f);
                        putFill(L_FLAT, P[j][k1], N[j][k1], alpha, 0.32f);
                        putFill(L_FLAT, P[j + 1][k1], N[j + 1][k1], alpha, 0.32f);
                        putFill(L_FLAT, P[j + 1][k], N[j + 1][k], alpha, 0.32f);
                        continue;
                    }
                    put(L_FLAT, P[j][k], PATCH[0], PATCH[1], PATCH[2], 0.5f * alpha, 0.5, 0.5);
                    put(L_FLAT, P[j][k1], PATCH[0], PATCH[1], PATCH[2], 0.5f * alpha, 0.5, 0.5);
                    put(L_FLAT, P[j + 1][k1], PATCH[0], PATCH[1], PATCH[2], 0.5f * alpha, 0.5, 0.5);
                    put(L_FLAT, P[j + 1][k], PATCH[0], PATCH[1], PATCH[2], 0.5f * alpha, 0.5, 0.5);
                }
            }
            List<V3> rim = new ArrayList<>(n + 1);
            for (int k = 0; k < n; ++k) {
                rim.add(P[m][k]);
            }
            rim.add(P[m][0]);
            return rim;
        }

        /** The normals of a skirt's grid P[0..m][0..n) (round k), turned towards the eye. */
        private V3[][] skirtNormals(V3[][] P, int n, int m) {
            V3[][] N = new V3[m + 1][n];
            for (int j = 0; j <= m; ++j) {
                for (int k = 0; k < n; ++k) {
                    V3 a = P[j][(k + 1) % n].sub(P[j][(k + n - 1) % n]), b = P[Math.min(m, j + 1)][k].sub(P[Math.max(0, j - 1)][k]);
                    V3 nn = a.cross(b);
                    nn = nn.len() < 1e-9 ? fwd.mul(-1) : nn.norm();
                    N[j][k] = nn.dot(eye.sub(P[j][k])) < 0 ? nn.mul(-1) : nn;
                }
            }
            return N;
        }

        /** Spent water darkens the ground (E06 9m37s): round c (its height the ground's), r wide once grown. */
        void wet(V3 c, double r, double grow, int seed, float alpha) {
            if (grow <= 0.01 || alpha <= 0.01) {
                return;
            }
            int n = 30;
            V3[] ring = new V3[n], edge = new V3[n];
            V3 c0 = c.add(0, 0, 0.012);
            for (int k = 0; k < n; ++k) {
                double a = TAU * k / n, rr = r * grow * (1 + 0.2 * Math.sin(3 * a + seed) + 0.1 * Math.sin(7 * a + 2 * seed));
                ring[k] = c0.add(rr * Math.cos(a), rr * Math.sin(a), 0);
                edge[k] = c0.add((rr + 0.024) * Math.cos(a), (rr + 0.024) * Math.sin(a), 0.001);
            }
            for (int k = 0; k < n; ++k) {
                int k1 = (k + 1) % n;
                put(L_WET, c0, 0, 0, 0, 0.30f * alpha, 0.5, 0.5);
                put(L_WET, ring[k], 0, 0, 0, 0.30f * alpha, 0.5, 0.5);
                put(L_WET, ring[k1], 0, 0, 0, 0.30f * alpha, 0.5, 0.5);
                put(L_WET, ring[k1], 0, 0, 0, 0.30f * alpha, 0.5, 0.5);
                float ea = 0.55f * alpha;
                put(L_FLAT, ring[k], PUDDLE_EDGE[0], PUDDLE_EDGE[1], PUDDLE_EDGE[2], ea, 0.5, 0.5);
                put(L_FLAT, ring[k1], PUDDLE_EDGE[0], PUDDLE_EDGE[1], PUDDLE_EDGE[2], ea, 0.5, 0.5);
                put(L_FLAT, edge[k1], PUDDLE_EDGE[0], PUDDLE_EDGE[1], PUDDLE_EDGE[2], ea, 0.5, 0.5);
                put(L_FLAT, edge[k], PUDDLE_EDGE[0], PUDDLE_EDGE[1], PUDDLE_EDGE[2], ea, 0.5, 0.5);
            }
        }

        /** A flat polygon of one colour (a wet patch on a wall, a drip). */
        void polygon(List<V3> pts, float[] rgb, float a, int layer) {
            V3 c = pts.get(0);
            for (int k = 1; k + 1 < pts.size(); ++k) {
                put(layer, c, rgb[0], rgb[1], rgb[2], a, 0.5, 0.5);
                put(layer, pts.get(k), rgb[0], rgb[1], rgb[2], a, 0.5, 0.5);
                put(layer, pts.get(k + 1), rgb[0], rgb[1], rgb[2], a, 0.5, 0.5);
                put(layer, pts.get(k + 1), rgb[0], rgb[1], rgb[2], a, 0.5, 0.5);
            }
        }

        // ---------------------------------------------------------------- what the water does when it hits, falls

        /**
         * Drops thrown from c (directions round `spread`, a basis u, v, d: out of the plane facing -d; else round the
         * up axis), then falling; none under the ground (z floor).
         */
        void fallingDrops(V3 c, double age, int seed, int n, double speed, double up0, double up1, double s0, double s1,
                          V3[] spread, double life, double floor) {
            if (age < 0 || age > life) {
                return;
            }
            Random rnd = new Random(seed);
            for (int k = 0; k < n; ++k) {
                double a = TAU * (k + (rnd.nextDouble() * 0.8 - 0.4)) / n;
                V3 fly;
                if (spread != null) {
                    fly = spread[0].mul(Math.cos(a)).add(spread[1], Math.sin(a)).add(spread[2], -(0.2 + 0.4 * rnd.nextDouble())).norm();
                } else {
                    fly = v(Math.cos(a), Math.sin(a), up0 + (up1 - up0) * rnd.nextDouble()).norm();
                }
                V3 vel = fly.mul(speed * (0.7 + 0.5 * rnd.nextDouble()));
                double size = s0 + (s1 - s0) * rnd.nextDouble();
                V3 p = c.add(vel, age).add(0, 0, 0.5 * G * age * age);
                if (p.z < floor + 0.02) {
                    continue;
                }
                V3 now = vel.add(0, 0, G * age);
                drop(p, size, now.norm(), 1.2 + 0.08 * Math.min(8.0, now.len()));
            }
        }

        /** Drops thrown at known times, {t0, x, y, z, vx, vy, vz, r}: those alive at t, falling. */
        void particles(List<double[]> emits, double t, double life, double floor) {
            for (double[] e : emits) {
                double a = t - e[0];
                if (a < 0 || a > life) {
                    continue;
                }
                V3 v0 = v(e[4], e[5], e[6]);
                V3 p = v(e[1], e[2], e[3]).add(v0, a).add(0, 0, 0.5 * G * a * a);
                if (p.z < floor + 0.02) {
                    continue;
                }
                V3 now = v0.add(0, 0, G * a);
                drop(p, e[7], now.len() > 1e-6 ? now.norm() : V3.Z, 1.2 + 0.08 * Math.min(8.0, now.len()));
            }
        }

        /**
         * The chosen hit (2D) as it happens (animatic.py burst()): the see-through teal skirt opens in 0.08 s with its
         * white ring and closes back by `life`; the white swirls wind outwards and thin; the knot of foam shrinks; drops
         * fly out and fall.
         */
        public void burst(V3 c, V3 d, double scale, double age, int seed, int swirls, int drops, double life, double floor) {
            if (age < 0 || age > 1.3) {
                return;
            }
            V3[] f = basis(d);
            V3 u = f[0], vv = f[1], dd = f[2];
            double open = ease(age / 0.08) * (1 - ease((age - life * 0.55) / (life * 0.45)));
            if (open > 0.03) {
                double s = scale * (0.35 + 0.65 * open);
                List<V3> rim = crown(c, d, 0.06 * s, 0.44 * s * (1 + 0.3 * age), 0.10 * s, 44, 8, 0.35, seed, 1);
                double o = open;
                white(rim, t -> 0.022 * scale * o * (0.65 + 0.7 * (0.5 + 0.5 * Math.sin(t * 6 * Math.PI + seed))), L_SPRAY, 1, 8, false);
            }
            if (age < 0.22) {
                Random rnd = new Random(seed * 31L + 5);
                double k = 1 - age / 0.22;
                for (int i = 0; i < 5; ++i) {
                    V3 off = dd.mul(-(0.02 + 0.08 * rnd.nextDouble())).add(u, rnd.nextDouble() * 0.2 - 0.1)
                            .add(vv, rnd.nextDouble() * 0.2 - 0.1);
                    ball(c.add(off, scale), (0.04 + 0.03 * rnd.nextDouble()) * scale * k);
                }
            }
            if (age < life) {
                Random rnd = new Random(seed);
                double thin = 1 - age / life;
                for (int k = 0; k < swirls; ++k) {
                    double sg = k % 2 == 1 ? 1 : -1;
                    double a0 = TAU * (k + rnd.nextDouble() * 0.5 - 0.25) / swirls + age * 2.5 * sg;
                    double turn = (1.6 + 0.8 * rnd.nextDouble()) * sg, grow = 1 + 0.9 * age;
                    double r0 = (0.40 + 0.06 * rnd.nextDouble()) * scale * grow, r1 = (0.58 + 0.10 * rnd.nextDouble()) * scale * grow;
                    List<V3> pts = new ArrayList<>(25);
                    for (int i = 0; i <= 24; ++i) {
                        double t = i / 24.0, a = a0 + turn * t;
                        pts.add(c.add(u.mul(Math.cos(a)).add(vv, Math.sin(a)), r0 + (r1 - r0) * t)
                                .add(dd, -(0.05 + 0.06 * Math.sin(Math.PI * t)) * scale));
                    }
                    white(pts, t -> (0.040 * Math.pow(1 - t, 0.6) + 0.012) * scale * thin, L_SPRAY, 1, 8, true);
                }
            }
            fallingDrops(c.add(dd, -0.05), age, seed + 7, drops, 3.2 * scale, 0.3, 0.9, 0.009, 0.018, f, 1.3, floor);
        }

        /** Thin white lines along the last part of a fast current, just off it (E06 9m52s; redesign2.py speed_lines()). */
        void speedLines(List<V3> pts, int seed, V3 centre) {
            Random rnd = new Random(seed);
            int m = pts.size();
            for (int k = 0; k < 2; ++k) {
                int i0 = (int) (m * (0.25 + 0.2 * rnd.nextDouble())), i1 = (int) (m * (0.80 + 0.12 * rnd.nextDouble()));
                double off = (rnd.nextBoolean() ? 1 : -1) * (0.13 + 0.07 * rnd.nextDouble());
                List<V3> seg = new ArrayList<>();
                for (int i = i0; i < i1; ++i) {
                    V3 p = pts.get(i);
                    V3 radial = p.sub(centre).level().norm();
                    seg.add(p.add(0, 0, off).add(radial, 0.03 + 0.05 * rnd.nextDouble()));
                }
                if (seg.size() > 1) {
                    white(seg, t -> 0.009 * Math.sin(Math.PI * t) + 0.002, L_FLAT, 0.8f, 5, false);
                }
            }
        }
    }

    // ---------------------------------------------------------------- the width of a ribbon

    /** Which way a ribbon's width goes at t (0..1 along it), p, with the tangent T. */
    public interface Across {
        V3 at(double t, V3 p, V3 T);
    }

    /** Level, turned round the current by twist(t) degrees (redesign.py ribbon_across). */
    static Across ribbon(double amp, int seed, double time) {
        return (t, p, T) -> {
            V3 up = V3.Z.sub(T.mul(V3.Z.dot(T)));
            if (up.len() < 1e-3) {
                up = V3.X.sub(T.mul(V3.X.dot(T)));
            }
            up = up.norm();
            V3 side = T.cross(up);
            double a = Math.toRadians(amp * Math.sin(t * 4 + seed + time * 2.0));
            return up.mul(Math.cos(a)).add(side, Math.sin(a));
        };
    }

    /** The width up (redesign2.py up_across: the armour's coil, the spout's bands). */
    static final Across UP = (t, p, T) -> V3.Z;

}
