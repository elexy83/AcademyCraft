package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.AcademyCraft;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A weapon of Liquid Shadow as modelled in Blender (client only): the finish B chosen on the sheets (POWER_DESIGN.md
 * § 7.6), exported by tools/liquidshadow/export_weapons.py to models/liquidshadow/&lt;name&gt;.lsm and read on first
 * use. Drawn as the sheets draw it: the normal of each vertex seen from the camera looks up ls_matcap.png
 * (LiquidMetal), multiplied by the vertex's own colour (the occlusion baked in Blender times its tone, satin or dark
 * metal); the outline is the model pushed out along the normals of its welded points, inside out, in black. Its
 * triangles are drawn as quads whose last two corners are the same.
 * <p>
 * Each model in its own frame, in blocks (export_weapons.py): the hammer's grip at the origin, its haft along +z, its
 * head along x; the blade, the pick and the javelin from the hand along +z (the blade's edge, the pick's points and the
 * javelin's width along x); the disc round the origin in the xy plane; the needle from its tip along +z.
 */
public final class LiquidModel {

    public static final String HAMMER = "hammer", BLADE = "blade", PICK = "pick", JAVELIN = "javelin", DISC = "disc",
            NEEDLE = "needle", HAMMER_HEAD = "hammer_head";

    public final int vertices, triangles;
    final float[] px, py, pz, nx, ny, nz, ox, oy, oz, cr, cg, cb;
    final int[] tri;
    /** The extent of the model along each axis. */
    public final float minX, maxX, minY, maxY, minZ, maxZ;

    private LiquidModel(int nv, int nt) {
        vertices = nv;
        triangles = nt;
        px = new float[nv];
        py = new float[nv];
        pz = new float[nv];
        nx = new float[nv];
        ny = new float[nv];
        nz = new float[nv];
        ox = new float[nv];
        oy = new float[nv];
        oz = new float[nv];
        cr = new float[nv];
        cg = new float[nv];
        cb = new float[nv];
        tri = new int[nt * 3];
        minX = minY = minZ = maxX = maxY = maxZ = 0;
    }

    private LiquidModel(LiquidModel m) {
        vertices = m.vertices;
        triangles = m.triangles;
        px = m.px;
        py = m.py;
        pz = m.pz;
        nx = m.nx;
        ny = m.ny;
        nz = m.nz;
        ox = m.ox;
        oy = m.oy;
        oz = m.oz;
        cr = m.cr;
        cg = m.cg;
        cb = m.cb;
        tri = m.tri;
        float x0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y0 = x0, y1 = x1, z0 = x0, z1 = x1;
        for (int k = 0; k < vertices; ++k) {
            x0 = Math.min(x0, px[k]);
            x1 = Math.max(x1, px[k]);
            y0 = Math.min(y0, py[k]);
            y1 = Math.max(y1, py[k]);
            z0 = Math.min(z0, pz[k]);
            z1 = Math.max(z1, pz[k]);
        }
        minX = x0;
        maxX = x1;
        minY = y0;
        maxY = y1;
        minZ = z0;
        maxZ = z1;
    }

    private static final Map<String, LiquidModel> cache = new HashMap<>();
    private static final Set<String> failed = new HashSet<>();

    /** The model models/liquidshadow/&lt;name&gt;.lsm, read on first use (null if it could not be read). */
    public static LiquidModel get(String name) {
        LiquidModel m = cache.get(name);
        if (m == null && !failed.contains(name)) {
            Identifier id = AcademyCraft.id("models/liquidshadow/" + name + ".lsm");
            try {
                m = read(id);
                cache.put(name, m);
            } catch (IOException | RuntimeException ex) {
                failed.add(name);
                AcademyCraft.log.error("Could not read the model " + id, ex);
            }
        }
        return m;
    }

    private static LiquidModel read(Identifier id) throws IOException {
        Optional<Resource> res = MinecraftClient.getInstance().getResourceManager().getResource(id);
        if (res.isEmpty()) {
            throw new IOException("missing resource");
        }
        byte[] data;
        try (InputStream raw = res.get().getInputStream(); DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
            data = in.readAllBytes();
        }
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        if (data.length < 12 || b.get() != 'L' || b.get() != 'S' || b.get() != 'M' || b.get() != '1') {
            throw new IOException("not a Liquid Shadow model");
        }
        int nv = b.getInt(), nt = b.getInt();
        if (nv <= 0 || nt <= 0 || nv > 65535 || data.length != 12 + nv * 21 + nt * 6) {
            throw new IOException("corrupt model (" + nv + " vertices, " + nt + " triangles)");
        }
        LiquidModel m = new LiquidModel(nv, nt);
        for (int k = 0; k < nv; ++k) {
            m.px[k] = b.getFloat();
            m.py[k] = b.getFloat();
            m.pz[k] = b.getFloat();
            float a = b.get(), c = b.get(), d = b.get();
            float ln = (float) Math.sqrt(a * a + c * c + d * d);
            ln = ln < 1e-6f ? 1 : ln;
            m.nx[k] = a / ln;
            m.ny[k] = c / ln;
            m.nz[k] = d / ln;
            a = b.get();
            c = b.get();
            d = b.get();
            ln = (float) Math.sqrt(a * a + c * c + d * d);
            ln = ln < 1e-6f ? 1 : ln;
            m.ox[k] = a / ln;
            m.oy[k] = c / ln;
            m.oz[k] = d / ln;
            m.cr[k] = (b.get() & 0xFF) / 255f;
            m.cg[k] = (b.get() & 0xFF) / 255f;
            m.cb[k] = (b.get() & 0xFF) / 255f;
        }
        for (int i = 0; i < nt * 3; ++i) {
            int k = b.getShort() & 0xFFFF;
            if (k >= nv) {
                throw new IOException("corrupt triangle " + i / 3);
            }
            m.tri[i] = k;
        }
        return new LiquidModel(m);
    }

    /**
     * Where a model is drawn: its point (x, y, z) at origin + scale (x X + y Y + z Z), X Y Z orthonormal and right
     * handed (in the space of the entry it is drawn with).
     */
    public static final class Pose {

        public final double[] o = new double[3], x = { 1, 0, 0 }, y = { 0, 1, 0 }, z = { 0, 0, 1 };
        public double scale = 1;

        /** Its z axis along zAxis, its x axis toward xHint (made perpendicular), at origin. */
        public Pose set(double[] origin, double[] zAxis, double[] xHint, double scale) {
            System.arraycopy(origin, 0, o, 0, 3);
            double[] zz = LiquidMath.unit(zAxis);
            double d = LiquidMath.dot(xHint, zz);
            double[] xx = LiquidMath.sub(xHint, LiquidMath.scale(zz, d));
            if (LiquidMath.dot(xx, xx) < 1e-12) {
                xx = LiquidShapes.perp(zz);
            }
            xx = LiquidMath.unit(xx);
            double[] yy = LiquidMath.cross(zz, xx);
            System.arraycopy(xx, 0, x, 0, 3);
            System.arraycopy(yy, 0, y, 0, 3);
            System.arraycopy(zz, 0, z, 0, 3);
            this.scale = scale;
            return this;
        }

        /** A point of the model in the entry's space. */
        public double[] at(double mx, double my, double mz) {
            return new double[] { o[0] + scale * (mx * x[0] + my * y[0] + mz * z[0]),
                    o[1] + scale * (mx * x[1] + my * y[1] + mz * z[1]), o[2] + scale * (mx * x[2] + my * y[2] + mz * z[2]) };
        }

    }

    /** Moves the points of the model before they are placed (its own frame): out[0..2] from (x, y, z). */
    public interface Deform {
        void apply(float x, float y, float z, float[] out);
    }

    // per vertex results of the model being drawn
    private static float[] wx = new float[0], wy = new float[0], wz = new float[0], lx = new float[0], ly = new float[0],
            lz = new float[0], us = new float[0], vs = new float[0];
    private static final float[] TMP = new float[3];
    private static final double[] NRM = new double[9];
    private static final float[] UV_U = new float[1], UV_V = new float[1];

    private static void ensure(int n) {
        if (wx.length < n) {
            wx = new float[n];
            wy = new float[n];
            wz = new float[n];
            lx = new float[n];
            ly = new float[n];
            lz = new float[n];
            us = new float[n];
            vs = new float[n];
        }
    }

    /**
     * Draws the model with a consumer of {@link LiquidMetal#LAYER} or {@link LiquidMetal#LAYER_CULL}, placed by the
     * pose in the space of the entry (pos, nrm). gui: drawn in the inventory (normals in its space, y down); else the
     * entry brings the model into the world's axes around the eye (LiquidMetal#refreshView done). outline: its width
     * in the entry's units (0: none; only with LAYER_CULL out of the inventory). deform: null, or what moves its points
     * first. tint multiplies its colours.
     */
    public void draw(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, int light, boolean gui, double outline, Pose p,
                     Deform deform, float tr, float tg, float tb) {
        int n = vertices;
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
        double s = p.scale;
        double[] o = p.o, X = p.x, Y = p.y, Z = p.z;
        boolean lined = outline > 0;
        double w = outline;
        for (int k = 0; k < n; ++k) {
            float x = px[k], y = py[k], z = pz[k];
            if (deform != null) {
                deform.apply(x, y, z, TMP);
                x = TMP[0];
                y = TMP[1];
                z = TMP[2];
            }
            double ex = o[0] + s * (x * X[0] + y * Y[0] + z * Z[0]);
            double ey = o[1] + s * (x * X[1] + y * Y[1] + z * Z[1]);
            double ez = o[2] + s * (x * X[2] + y * Y[2] + z * Z[2]);
            wx[k] = (float) ex;
            wy[k] = (float) ey;
            wz[k] = (float) ez;
            if (lined) {
                double ax = ox[k], ay = oy[k], az = oz[k];
                lx[k] = (float) (ex + w * (ax * X[0] + ay * Y[0] + az * Z[0]));
                ly[k] = (float) (ey + w * (ax * X[1] + ay * Y[1] + az * Z[1]));
                lz[k] = (float) (ez + w * (ax * X[2] + ay * Y[2] + az * Z[2]));
            }
            // the normal: model -> entry -> world axes -> view
            double mx = nx[k], my = ny[k], mz = nz[k];
            double qx = mx * X[0] + my * Y[0] + mz * Z[0], qy = mx * X[1] + my * Y[1] + mz * Z[1],
                    qz = mx * X[2] + my * Y[2] + mz * Z[2];
            double ax = NRM[0] * qx + NRM[1] * qy + NRM[2] * qz;
            double ay = NRM[3] * qx + NRM[4] * qy + NRM[5] * qz;
            double az = NRM[6] * qx + NRM[7] * qy + NRM[8] * qz;
            double vx, vy, vz;
            if (gui) {
                vx = ax;
                vy = -ay;
                vz = az;
            } else {
                double[] V = LiquidMetal.view();
                vx = V[0] * ax + V[1] * ay + V[2] * az;
                vy = V[3] * ax + V[4] * ay + V[5] * az;
                vz = V[6] * ax + V[7] * ay + V[8] * az;
            }
            double ln = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (ln > 1e-12) {
                vx /= ln;
                vy /= ln;
                vz /= ln;
            }
            LiquidMetal.viewUv(vx, vy, vz, UV_U, UV_V, 0);
            us[k] = UV_U[0];
            vs[k] = UV_V[0];
        }
        float r = LiquidMetal.TR * tr, g = LiquidMetal.TG * tg, b = LiquidMetal.TB * tb;
        int[] t = tri;
        for (int i = 0; i < t.length; i += 3) {
            int a = t[i], c = t[i + 1], d = t[i + 2];
            vertex(vc, pos, a, light, r, g, b);
            vertex(vc, pos, c, light, r, g, b);
            vertex(vc, pos, d, light, r, g, b);
            vertex(vc, pos, d, light, r, g, b);
            if (lined) { // pushed out, inside out
                line(vc, pos, a, light);
                line(vc, pos, d, light);
                line(vc, pos, c, light);
                line(vc, pos, c, light);
            }
        }
    }

    private void vertex(VertexConsumer vc, Matrix4f pos, int k, int light, float r, float g, float b) {
        vc.vertex(pos, wx[k], wy[k], wz[k])
                .color(Math.min(1, cr[k] * r), Math.min(1, cg[k] * g), Math.min(1, cb[k] * b), 1f)
                .texture(us[k], vs[k])
                .light(light);
    }

    private static void line(VertexConsumer vc, Matrix4f pos, int k, int light) {
        vc.vertex(pos, lx[k], ly[k], lz[k])
                .color(1f, 1f, 1f, 1f)
                .texture(LiquidMetal.BLACK_U, LiquidMetal.BLACK_V)
                .light(light);
    }

}
