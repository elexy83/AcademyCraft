package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.Resources;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Drawing of the water of Hydro Hand (client only), with the GL11 emulation: textured tubes (the serpents), blobs,
 * droplets and rings. The water is translucent, brighter and more opaque at its silhouette (a glassy look), and its
 * texture flows. Meant for render pass 1 (after the translucent terrain).
 */
public final class WaterDraw {

    private WaterDraw() {}

    public static final Identifier WATER = Resources.getTexture("effects/hydro_water");
    public static final Identifier RING = Resources.getTexture("effects/hydro_ring");
    public static final Identifier DROP = Resources.getTexture("effects/hydro_drop");

    /** The color of the water. */
    public static final float R = 0.42f, G = 0.74f, B = 1.0f;

    private static final int SIDES = 8;

    /** The camera position in the current local space (the stack's base space is centered on the camera). */
    public static Vector3f camera() {
        return new Matrix4f(GL11.getModelView()).invert().transformPosition(new Vector3f());
    }

    /** Translucent state: blending, no depth writing, no culling, no lighting, no alpha test. */
    public static void begin() {
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    public static void end() {
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void rimVertex(Vector3f cam, double px, double py, double pz, double nx, double ny, double nz,
                                  float alpha, double u, double v) {
        double vx = cam.x - px, vy = cam.y - py, vz = cam.z - pz;
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double facing = len < 1e-6 ? 1 : Math.abs((vx * nx + vy * ny + vz * nz) / len);
        double rim = 1 - facing;
        float light = (float) (0.55 + 0.65 * rim);
        GL11.glColor4f(Math.min(1, R * light + 0.1f * (float) rim), Math.min(1, G * light + 0.08f * (float) rim),
                Math.min(1, B * light), alpha * (float) (0.35 + 0.65 * rim));
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(px, py, pz);
    }

    /**
     * A tube of water through the points, pts[0] being the head (rounded); radii[i] is the radius at pts[i]. The
     * texture flows along the tube with vScroll.
     */
    public static void tube(Vec3d[] pts, double[] radii, Vector3f cam, float alpha, double vScroll) {
        int n = pts.length;
        if (n < 2 || alpha <= 0) {
            return;
        }
        RenderUtils.loadTexture(WATER);
        double[][] px = new double[n][SIDES + 1], py = new double[n][SIDES + 1], pz = new double[n][SIDES + 1];
        double[][] nx = new double[n][SIDES + 1], ny = new double[n][SIDES + 1], nz = new double[n][SIDES + 1];
        double[] v = new double[n];
        Vec3d prevNormal = null, firstTangent = null;
        for (int i = 0; i < n; ++i) {
            Vec3d t = pts[Math.min(n - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            t = t.lengthSquared() < 1e-12 ? (firstTangent != null ? firstTangent : new Vec3d(0, 1, 0)) : t.normalize();
            if (firstTangent == null) {
                firstTangent = t;
            }
            Vec3d normal;
            if (prevNormal == null) {
                normal = t.crossProduct(Math.abs(t.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
            } else { // parallel transport: no twist along the tube
                normal = prevNormal.subtract(t.multiply(prevNormal.dotProduct(t)));
                normal = normal.lengthSquared() < 1e-12 ? prevNormal : normal.normalize();
            }
            prevNormal = normal;
            Vec3d bin = t.crossProduct(normal);
            for (int k = 0; k <= SIDES; ++k) {
                double a = Math.PI * 2 * k / SIDES, c = Math.cos(a), s = Math.sin(a);
                double dx = normal.x * c + bin.x * s, dy = normal.y * c + bin.y * s, dz = normal.z * c + bin.z * s;
                nx[i][k] = dx;
                ny[i][k] = dy;
                nz[i][k] = dz;
                px[i][k] = pts[i].x + dx * radii[i];
                py[i][k] = pts[i].y + dy * radii[i];
                pz[i][k] = pts[i].z + dz * radii[i];
            }
            v[i] = i == 0 ? 0 : v[i - 1] + pts[i].distanceTo(pts[i - 1]) * 1.4;
        }
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < n - 1; ++i) {
            for (int k = 0; k < SIDES; ++k) {
                double u0 = k / (double) SIDES, u1 = (k + 1) / (double) SIDES;
                rimVertex(cam, px[i][k], py[i][k], pz[i][k], nx[i][k], ny[i][k], nz[i][k], alpha, u0, v[i] + vScroll);
                rimVertex(cam, px[i][k + 1], py[i][k + 1], pz[i][k + 1], nx[i][k + 1], ny[i][k + 1], nz[i][k + 1],
                        alpha, u1, v[i] + vScroll);
                rimVertex(cam, px[i + 1][k + 1], py[i + 1][k + 1], pz[i + 1][k + 1], nx[i + 1][k + 1], ny[i + 1][k + 1],
                        nz[i + 1][k + 1], alpha, u1, v[i + 1] + vScroll);
                rimVertex(cam, px[i + 1][k], py[i + 1][k], pz[i + 1][k], nx[i + 1][k], ny[i + 1][k], nz[i + 1][k],
                        alpha, u0, v[i + 1] + vScroll);
            }
        }
        GL11.glEnd();
        // The rounded head: a cone to a point ahead of the first ring
        Vec3d nose = pts[0].subtract(firstTangent.multiply(radii[0] * 1.3));
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int k = 0; k < SIDES; ++k) {
            rimVertex(cam, nose.x, nose.y, nose.z, -firstTangent.x, -firstTangent.y, -firstTangent.z, alpha, 0.5,
                    vScroll - 0.2);
            rimVertex(cam, px[0][k], py[0][k], pz[0][k], nx[0][k], ny[0][k], nz[0][k], alpha, k / (double) SIDES, vScroll);
            rimVertex(cam, px[0][k + 1], py[0][k + 1], pz[0][k + 1], nx[0][k + 1], ny[0][k + 1], nz[0][k + 1], alpha,
                    (k + 1) / (double) SIDES, vScroll);
        }
        GL11.glEnd();
    }

    /**
     * A blob of water (an ellipsoid whose surface ripples with wobble), centered at c. The texture flows with vScroll.
     */
    public static void blob(Vec3d c, double rx, double ry, double rz, Vector3f cam, float alpha, double vScroll,
                            double wobble, double time) {
        if (alpha <= 0 || rx <= 0) {
            return;
        }
        RenderUtils.loadTexture(WATER);
        int lat = 12, lon = 18;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < lat; ++i) {
            for (int j = 0; j < lon; ++j) {
                blobVertex(c, rx, ry, rz, cam, alpha, vScroll, wobble, time, i, j, lat, lon);
                blobVertex(c, rx, ry, rz, cam, alpha, vScroll, wobble, time, i, j + 1, lat, lon);
                blobVertex(c, rx, ry, rz, cam, alpha, vScroll, wobble, time, i + 1, j + 1, lat, lon);
                blobVertex(c, rx, ry, rz, cam, alpha, vScroll, wobble, time, i + 1, j, lat, lon);
            }
        }
        GL11.glEnd();
    }

    private static void blobVertex(Vec3d c, double rx, double ry, double rz, Vector3f cam, float alpha, double vScroll,
                                   double wobble, double time, int i, int j, int lat, int lon) {
        double th = Math.PI * i / lat, ph = Math.PI * 2 * j / lon;
        double sx = Math.sin(th) * Math.cos(ph), sy = Math.cos(th), sz = Math.sin(th) * Math.sin(ph);
        double w = 1 + wobble * Math.sin(3 * ph + time * 4.1) * Math.sin(2 * th + time * 3.3);
        rimVertex(cam, c.x + sx * rx * w, c.y + sy * ry * w, c.z + sz * rz * w, sx, sy, sz, alpha,
                j / (double) lon * 2, i / (double) lat + vScroll);
    }

    /** A soft droplet facing the camera. */
    public static void droplet(Vector3f cam, Vec3d p, double size, float alpha) {
        if (alpha <= 0) {
            return;
        }
        RenderUtils.loadTexture(DROP);
        GL11.glColor4f(0.8f, 0.92f, 1.0f, alpha);
        quadFacing(cam, p, p, size);
    }

    /** A streak between two points facing the camera (a falling drop, a speed line). */
    public static void streak(Vector3f cam, Vec3d a, Vec3d b, double width, float alpha) {
        if (alpha <= 0) {
            return;
        }
        RenderUtils.loadTexture(DROP);
        GL11.glColor4f(0.78f, 0.9f, 1.0f, alpha);
        quadFacing(cam, a, b, width);
    }

    /** A quad from a to b (a square of side size if a == b), turned to face the camera. */
    private static void quadFacing(Vector3f cam, Vec3d a, Vec3d b, double size) {
        Vec3d mid = a.add(b).multiply(0.5);
        Vec3d view = new Vec3d(cam.x - mid.x, cam.y - mid.y, cam.z - mid.z);
        if (view.lengthSquared() < 1e-9) {
            return;
        }
        view = view.normalize();
        Vec3d axis = b.subtract(a);
        Vec3d along, side;
        double s = size / 2;
        if (axis.lengthSquared() < 1e-9) {
            side = view.crossProduct(Math.abs(view.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
            along = view.crossProduct(side).normalize();
            a = mid.subtract(along.multiply(s));
            b = mid.add(along.multiply(s));
        } else {
            along = axis.normalize();
            side = along.crossProduct(view);
            side = side.lengthSquared() < 1e-9 ? new Vec3d(1, 0, 0) : side.normalize();
        }
        Vec3d o = side.multiply(s);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(a.x - o.x, a.y - o.y, a.z - o.z);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(a.x + o.x, a.y + o.y, a.z + o.z);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(b.x + o.x, b.y + o.y, b.z + o.z);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(b.x - o.x, b.y - o.y, b.z - o.z);
        GL11.glEnd();
    }

    /** A flat ring of foam on the horizontal plane at c (radius r), turned by rot degrees. */
    public static void ring(Vec3d c, double r, float alpha, double rot) {
        if (alpha <= 0 || r <= 0) {
            return;
        }
        RenderUtils.loadTexture(RING);
        GL11.glColor4f(0.82f, 0.94f, 1.0f, alpha);
        double a = Math.toRadians(rot), ca = Math.cos(a) * r, sa = Math.sin(a) * r;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(c.x - ca + sa, c.y, c.z - sa - ca);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(c.x + ca + sa, c.y, c.z + sa - ca);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(c.x + ca - sa, c.y, c.z + sa + ca);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(c.x - ca - sa, c.y, c.z - sa + ca);
        GL11.glEnd();
    }

    /** A cheap stable pseudo random in [0, 1). */
    public static double hash(int n) {
        double s = Math.sin(n * 12.9898 + 4.1414) * 43758.5453;
        return s - Math.floor(s);
    }

}
