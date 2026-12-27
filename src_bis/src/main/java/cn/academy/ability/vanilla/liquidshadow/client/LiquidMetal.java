package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.Resources;
import cn.lambdalib2.render.legacy.GL11;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The liquid metal of Liquid Shadow (client only), as in the anime (Kouzaku Mitori's puppet): a satin grey, darker
 * than chrome, lit from above with soft gradients and a soft sheen, outlined in black. Each vertex looks up
 * ls_matcap.png (a lit sphere) by its normal in view space; the world's light dims it. The outline: the shape again,
 * pushed out along its normals, its faces turned inside out, in black; with back faces culled only its far side shows,
 * around the silhouette.
 * <p>
 * Shapes are {@link MetalGrid}s drawn with vertex consumers: {@link #LAYER_CULL} for the entities (faces wound
 * outward, quad by quad, and the outline in the same buffer), {@link #LAYER} for the items and the armor (both faces,
 * no outline: the inventory mirrors the y axis). The math of tools/liquidshadow/liquid.py (matcap_uv).
 */
public final class LiquidMetal {

    private LiquidMetal() {}

    public static final net.minecraft.util.Identifier MATCAP = Resources.getTexture("effects/ls_matcap");

    /** The tint of the metal. */
    static final float TR = 1.0f, TG = 1.0f, TB = 1.0f;
    /** The black corner of ls_matcap.png. */
    static final float BLACK_U = 0.97f, BLACK_V = 0.03f;
    /** The radius of the lit sphere in the texture (matcap_texture.py RADIUS), a little inside. */
    private static final float MATCAP_K = 0.48f * 0.985f;

    private static RenderLayer layer(String name, boolean cull) {
        return RenderLayer.of(name, VertexFormats.POSITION_COLOR_TEXTURE_LIGHT, VertexFormat.DrawMode.QUADS, 262144,
                false, false, RenderLayer.MultiPhaseParameters.builder()
                        .program(RenderPhase.TEXT_PROGRAM)
                        .texture(new RenderPhase.Texture(MATCAP, true, false))
                        .transparency(RenderPhase.NO_TRANSPARENCY)
                        .cull(cull ? RenderPhase.ENABLE_CULLING : RenderPhase.DISABLE_CULLING)
                        .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                        .build(false));
    }

    /** Both faces (items, armor). */
    public static final RenderLayer LAYER = layer("academy_liquid_metal", false);
    /** Back faces culled (entities: the metal wound outward and its outline). */
    public static final RenderLayer LAYER_CULL = layer("academy_liquid_metal_outlined", true);

    public static final net.minecraft.util.Identifier SHEEN_TEXTURE = Resources.getTexture("effects/ls_sheen");
    /**
     * The sheen of the metal alone (ls_sheen.png, black elsewhere), added over something already drawn with the same
     * vertices (the liquid clone's metal skin, the plates of the liquid armor): additive, only where the depth is the
     * same (like the glint: not over the transparent parts), not written, both faces.
     */
    public static final RenderLayer SHEEN = RenderLayer.of("academy_liquid_sheen", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT,
            VertexFormat.DrawMode.QUADS, 262144, false, true, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.TEXT_PROGRAM)
                    .texture(new RenderPhase.Texture(SHEEN_TEXTURE, true, false))
                    .transparency(RenderPhase.LIGHTNING_TRANSPARENCY)
                    .writeMaskState(RenderPhase.COLOR_MASK)
                    .depthTest(RenderPhase.EQUAL_DEPTH_TEST)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .build(false));

    // per vertex results of the grid being drawn
    private static float[] us = new float[0], vs = new float[0], cr = new float[0], cg = new float[0], cb = new float[0];
    /** The world's axes to the view's (the camera's rotation, inverted), rows. */
    private static final double[] VIEW = new double[9];

    private static void ensure(int n) {
        if (us.length < n) {
            int cap = Math.max(n, us.length * 2);
            us = new float[cap];
            vs = new float[cap];
            cr = new float[cap];
            cg = new float[cap];
            cb = new float[cap];
        }
    }

    /** Reads the camera's rotation (world to view), once per frame is enough. */
    public static void refreshView() {
        Quaternionf q = MinecraftClient.getInstance().gameRenderer.getCamera().getRotation().conjugate(new Quaternionf());
        Matrix3f m = new Matrix3f().set(q);
        VIEW[0] = m.m00();
        VIEW[1] = m.m10();
        VIEW[2] = m.m20();
        VIEW[3] = m.m01();
        VIEW[4] = m.m11();
        VIEW[5] = m.m21();
        VIEW[6] = m.m02();
        VIEW[7] = m.m12();
        VIEW[8] = m.m22();
    }

    /** The world's axes to the view's (rows), as refreshView() last read them. */
    static double[] view() {
        return VIEW;
    }

    /** The texture coordinates of the matcap for a normal in view space (unit); facing away: the rim. Into u/v[k]. */
    static void viewUv(double x, double y, double z, float[] u, float[] v, int k) {
        if (z < 0) {
            double ln = Math.sqrt(x * x + y * y);
            if (ln > 1e-9) {
                x /= ln;
                y /= ln;
            }
        }
        u[k] = (float) (0.5 + MATCAP_K * x);
        v[k] = (float) (0.5 - MATCAP_K * y);
    }

    private static final double[] NRM = new double[9];

    /** The colors and texture coordinates of the grid's vertices (its normals computed). */
    private static void shade(MetalGrid g, Matrix3f nrm, boolean gui) {
        g.computeNormals();
        int n = g.size();
        ensure(n);
        NRM[0] = nrm.m00();
        NRM[1] = nrm.m10();
        NRM[2] = nrm.m20();
        NRM[3] = nrm.m01();
        NRM[4] = nrm.m11();
        NRM[5] = nrm.m21();
        NRM[6] = nrm.m02();
        NRM[7] = nrm.m12();
        NRM[8] = nrm.m22();
        for (int k = 0; k < n; ++k) {
            if (g.flat == MetalGrid.BLACK) {
                us[k] = BLACK_U;
                vs[k] = BLACK_V;
                cr[k] = cg[k] = cb[k] = 1;
                continue;
            }
            double nx = g.nx[k], ny = g.ny[k], nz = g.nz[k];
            double wx = NRM[0] * nx + NRM[1] * ny + NRM[2] * nz;
            double wy = NRM[3] * nx + NRM[4] * ny + NRM[5] * nz;
            double wz = NRM[6] * nx + NRM[7] * ny + NRM[8] * nz;
            double vx, vy, vz;
            if (gui) { // the inventory: x right, y down, z toward the eye
                vx = wx;
                vy = -wy;
                vz = wz;
            } else {
                vx = VIEW[0] * wx + VIEW[1] * wy + VIEW[2] * wz;
                vy = VIEW[3] * wx + VIEW[4] * wy + VIEW[5] * wz;
                vz = VIEW[6] * wx + VIEW[7] * wy + VIEW[8] * wz;
            }
            double ln = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (ln > 1e-12) {
                vx /= ln;
                vy /= ln;
                vz /= ln;
            }
            viewUv(vx, vy, vz, us, vs, k);
            float s = g.useShade ? g.sh[k] : 1;
            cr[k] = TR * g.r * s;
            cg[k] = TG * g.g * s;
            cb[k] = TB * g.b * s;
        }
    }

    /**
     * Draws the grid (its points in the space of the entry) with a consumer of {@link #LAYER} or {@link #LAYER_CULL}.
     * gui: drawn in the inventory (normals in its space, the y axis down); else the entry brings the model into the
     * world's axes around the eye (entities, the hand). outline: its width (model units), 0: none (only with
     * LAYER_CULL, out of the inventory).
     */
    public static void draw(MetalGrid g, VertexConsumer vc, Matrix4f pos, Matrix3f nrm, int light, boolean gui,
                            double outline) {
        if (g.rows < 2 || g.cols < 2) {
            return;
        }
        shade(g, nrm, gui);
        int R = g.rows, C = g.cols;
        int rows = g.closedRows ? R : R - 1, cols = g.closedCols ? C : C - 1;
        boolean lined = outline > 0 && g.outline && g.flat != MetalGrid.BLACK;
        for (int i = 0; i < rows; ++i) {
            int i2 = (i + 1) % R;
            for (int j = 0; j < cols; ++j) {
                int j2 = (j + 1) % C;
                int a = i * C + j, b = i * C + j2, c = i2 * C + j2, d = i2 * C + j;
                // wound outward: (c - a) x (d - b) along the normals
                double ex = g.x[c] - g.x[a], ey = g.y[c] - g.y[a], ez = g.z[c] - g.z[a];
                double fx = g.x[d] - g.x[b], fy = g.y[d] - g.y[b], fz = g.z[d] - g.z[b];
                double qx = ey * fz - ez * fy, qy = ez * fx - ex * fz, qz = ex * fy - ey * fx;
                double sx = g.nx[a] + g.nx[b] + g.nx[c] + g.nx[d], sy = g.ny[a] + g.ny[b] + g.ny[c] + g.ny[d],
                        sz = g.nz[a] + g.nz[b] + g.nz[c] + g.nz[d];
                boolean outward = qx * sx + qy * sy + qz * sz >= 0;
                if (outward) {
                    vertex(vc, pos, g, a, light);
                    vertex(vc, pos, g, b, light);
                    vertex(vc, pos, g, c, light);
                    vertex(vc, pos, g, d, light);
                } else {
                    vertex(vc, pos, g, a, light);
                    vertex(vc, pos, g, d, light);
                    vertex(vc, pos, g, c, light);
                    vertex(vc, pos, g, b, light);
                }
                if (lined) { // pushed out, inside out
                    if (outward) {
                        line(vc, pos, g, a, outline, light);
                        line(vc, pos, g, d, outline, light);
                        line(vc, pos, g, c, outline, light);
                        line(vc, pos, g, b, outline, light);
                    } else {
                        line(vc, pos, g, a, outline, light);
                        line(vc, pos, g, b, outline, light);
                        line(vc, pos, g, c, outline, light);
                        line(vc, pos, g, d, outline, light);
                    }
                }
            }
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f pos, MetalGrid g, int k, int light) {
        vc.vertex(pos, (float) g.x[k], (float) g.y[k], (float) g.z[k])
                .color(Math.min(1, cr[k]), Math.min(1, cg[k]), Math.min(1, cb[k]), 1f)
                .texture(us[k], vs[k])
                .light(light);
    }

    private static void line(VertexConsumer vc, Matrix4f pos, MetalGrid g, int k, double w, int light) {
        vc.vertex(pos, (float) (g.x[k] + g.nx[k] * w), (float) (g.y[k] + g.ny[k] * w), (float) (g.z[k] + g.nz[k] * w))
                .color(1f, 1f, 1f, 1f)
                .texture(BLACK_U, BLACK_V)
                .light(light);
    }

    /**
     * For the renders of entities (LegacyEntityRender, in pass 0): a sink drawing into the consumers of the frame with
     * the emulated stack as it is now (its points in its space), outlined; the modelled weapons too (LiquidModel).
     */
    public static LiquidShapes.Sink sink(VertexConsumerProvider vcp, int light, double outline) {
        refreshView();
        VertexConsumer vc = vcp.getBuffer(LAYER_CULL);
        MatrixStack.Entry en = GL11.getMatrices().peek();
        return sink(vc, new Matrix4f(en.getPositionMatrix()), new Matrix3f(en.getNormalMatrix()), light, outline);
    }

    /** A sink drawing into a consumer of LAYER_CULL with that entry (refreshView() done), outlined. */
    public static LiquidShapes.Sink sink(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, int light, double outline) {
        return new LiquidShapes.Sink() {
            @Override
            public void accept(MetalGrid g) {
                draw(g, vc, pos, nrm, light, false, outline);
            }

            @Override
            public void model(LiquidModel m, LiquidModel.Pose p, LiquidModel.Deform d) {
                if (m != null) {
                    m.draw(vc, pos, nrm, light, false, outline, p, d, 1, 1, 1);
                }
            }
        };
    }

    /** The width of the outline of something at that distance from the eye (blocks): about a pixel and a half. */
    public static double outlineWidth(double dist) {
        return Math.max(0.005, Math.min(0.035, 0.0035 + 0.0016 * dist));
    }

    /** The eye in the frame of the emulated stack. */
    public static Vector3f camera() {
        return new Matrix4f(GL11.getModelView()).invert().transformPosition(new Vector3f());
    }

    /**
     * The texture coordinates of the matcap for an already transformed normal (world axes): for the armor
     * (LiquidArmorRender). Into out[0], out[1].
     */
    public static void viewUvAt(float nx, float ny, float nz, float[] out) {
        double vx = VIEW[0] * nx + VIEW[1] * ny + VIEW[2] * nz;
        double vy = VIEW[3] * nx + VIEW[4] * ny + VIEW[5] * nz;
        double vz = VIEW[6] * nx + VIEW[7] * ny + VIEW[8] * nz;
        double ln = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (ln < 1e-9) {
            out[0] = 0.5f;
            out[1] = 0.5f;
            return;
        }
        viewUv(vx / ln, vy / ln, vz / ln, OUT_U, OUT_V, 0);
        out[0] = OUT_U[0];
        out[1] = OUT_V[0];
    }

    private static final float[] OUT_U = new float[1], OUT_V = new float[1];

    /**
     * Gives each vertex of a model (positions and normals already in the world's axes around the eye: ModelPart) the
     * texture coordinates of the sheen for its normal, a white of the sheen's intensity, and passes it on to a consumer
     * of {@link #SHEEN} (refreshView() done).
     */
    public static final class SheenConsumer implements VertexConsumer {

        private final VertexConsumer out;
        private final int color;
        private final float[] uv = new float[2];

        public SheenConsumer(VertexConsumer out, float intensity) {
            this.out = out;
            this.color = (int) (intensity * 255) << 24 | 0xFFFFFF;
        }

        @Override
        public void vertex(float x, float y, float z, int c, float u, float v, int overlay, int light, float nx, float ny,
                           float nz) {
            viewUvAt(nx, ny, nz, uv);
            out.vertex(x, y, z, color, uv[0], uv[1], overlay, light, nx, ny, nz);
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            out.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            out.color(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            out.texture(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            out.overlay(u, v);
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            out.light(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            out.normal(x, y, z);
            return this;
        }

    }

}
