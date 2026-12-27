package cn.academy.robot.client;

import cn.lambdalib2.render.legacy.GL11;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Lit solids drawn with the GL11 emulation (client only): surfaces of revolution, spheres and parts of ellipsoids,
 * tubes, plates, decals, circles, cones, ribbons. Used by the nets of the security robots (RobotNetRender,
 * NetWrapRender), the Dark Matter beetle (BeetleRender), the shells of the HsPS-15 (SuitShellRender) and Baba
 * Yoshio's missiles (BabaClient); the robots themselves are Blender models now (SecurityRobotRender,
 * CleaningRobotRender). Colors are multiplied by a tint (the red flash when it is hurt).
 */
public final class RobotDraw {

    private RobotDraw() {}

    private static float tr = 1, tg = 1, tb = 1;

    public static void tint(float r, float g, float b) {
        tr = r;
        tg = g;
        tb = b;
    }

    private static void color(float[] c) {
        GL11.glColor4f(c[0] * tr, c[1] * tg, c[2] * tb, 1);
    }

    /** Texture coordinates projected from the model space, scale per block (0: none). */
    private static double uvScale;

    /**
     * Gives the next shapes texture coordinates projected from their model space positions (u from x + z, v from
     * y), for a tiled pattern such as a camouflage (the texture must be bound and enabled); 0 to stop.
     */
    public static void textured(double scale) {
        uvScale = scale;
    }

    private static void vertex(Vec3d p, Vec3d n) {
        GL11.glNormal3d(n.x, n.y, n.z);
        if (uvScale > 0) {
            GL11.glTexCoord2d((p.x + p.z * 0.83) * uvScale, -p.y * uvScale);
        }
        GL11.glVertex3d(p.x, p.y, p.z);
    }

    /** A surface of revolution from a (t = 0) to b (t = 1); profile: {t, radius}. */
    public static void latheAxis(Vec3d a, Vec3d b, double[][] profile, int seg, float[] c) {
        Vec3d d = b.subtract(a);
        double len = d.length();
        if (len < 1e-6) {
            return;
        }
        latheAlong(a, d.multiply(1 / len), len, profile, seg, c);
    }

    private static void latheAlong(Vec3d a, Vec3d w, double len, double[][] profile, int seg, float[] c) {
        Vec3d n1 = w.crossProduct(Math.abs(w.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
        Vec3d n2 = w.crossProduct(n1);
        int m = profile.length;
        // profile normals (in the plane radial / axis), from the neighbours
        double[] nr = new double[m], na = new double[m];
        for (int i = 0; i < m; ++i) {
            int i0 = Math.max(0, i - 1), i1 = Math.min(m - 1, i + 1);
            double ds = (profile[i1][0] - profile[i0][0]) * len, dr = profile[i1][1] - profile[i0][1];
            double l = Math.sqrt(ds * ds + dr * dr);
            nr[i] = l < 1e-9 ? 1 : ds / l;
            na[i] = l < 1e-9 ? 0 : -dr / l;
        }
        color(c);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < m - 1; ++i) {
            for (int k = 0; k < seg; ++k) {
                latheVertex(a, w, n1, n2, len, profile, nr, na, i, k, seg);
                latheVertex(a, w, n1, n2, len, profile, nr, na, i, k + 1, seg);
                latheVertex(a, w, n1, n2, len, profile, nr, na, i + 1, k + 1, seg);
                latheVertex(a, w, n1, n2, len, profile, nr, na, i + 1, k, seg);
            }
        }
        GL11.glEnd();
    }

    private static void latheVertex(Vec3d a, Vec3d w, Vec3d n1, Vec3d n2, double len, double[][] profile, double[] nr,
                                    double[] na, int i, int k, int seg) {
        double ang = Math.PI * 2 * k / seg;
        Vec3d radial = n1.multiply(Math.cos(ang)).add(n2.multiply(Math.sin(ang)));
        Vec3d p = a.add(w.multiply(profile[i][0] * len)).add(radial.multiply(profile[i][1]));
        vertex(p, radial.multiply(nr[i]).add(w.multiply(na[i])));
    }

    public static void sphere(Vec3d c, double r, float[] col) {
        ellipsoid(c, r, r, r, col);
    }

    public static void ellipsoid(Vec3d c, double rx, double ry, double rz, float[] col) {
        int lat = 8, lon = 14;
        color(col);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < lat; ++i) {
            for (int j = 0; j < lon; ++j) {
                ellipsoidVertex(c, rx, ry, rz, i, j, lat, lon);
                ellipsoidVertex(c, rx, ry, rz, i, j + 1, lat, lon);
                ellipsoidVertex(c, rx, ry, rz, i + 1, j + 1, lat, lon);
                ellipsoidVertex(c, rx, ry, rz, i + 1, j, lat, lon);
            }
        }
        GL11.glEnd();
    }

    private static void ellipsoidVertex(Vec3d c, double rx, double ry, double rz, int i, int j, int lat, int lon) {
        double th = Math.PI * i / lat, ph = Math.PI * 2 * j / lon;
        double sx = Math.sin(th) * Math.cos(ph), sy = Math.cos(th), sz = Math.sin(th) * Math.sin(ph);
        vertex(new Vec3d(c.x + sx * rx, c.y + sy * ry, c.z + sz * rz), new Vec3d(sx / rx, sy / ry, sz / rz).normalize());
    }

    /** A tube through the points (radii[i] at pts[i]). */
    public static void tube(Vec3d[] pts, double[] radii, float[] col) {
        int n = pts.length, sides = 8;
        Vec3d prev = null;
        Vec3d[][] ring = new Vec3d[n][sides + 1], norm = new Vec3d[n][sides + 1];
        for (int i = 0; i < n; ++i) {
            Vec3d t = pts[Math.min(n - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            t = t.lengthSquared() < 1e-12 ? new Vec3d(0, 1, 0) : t.normalize();
            Vec3d normal = prev == null ? t.crossProduct(Math.abs(t.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)) :
                    prev.subtract(t.multiply(prev.dotProduct(t)));
            normal = normal.lengthSquared() < 1e-12 ? new Vec3d(1, 0, 0) : normal.normalize();
            prev = normal;
            Vec3d bin = t.crossProduct(normal);
            for (int k = 0; k <= sides; ++k) {
                double a = Math.PI * 2 * k / sides;
                Vec3d d = normal.multiply(Math.cos(a)).add(bin.multiply(Math.sin(a)));
                norm[i][k] = d;
                ring[i][k] = pts[i].add(d.multiply(radii[i]));
            }
        }
        color(col);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < n - 1; ++i) {
            for (int k = 0; k < sides; ++k) {
                vertex(ring[i][k], norm[i][k]);
                vertex(ring[i][k + 1], norm[i][k + 1]);
                vertex(ring[i + 1][k + 1], norm[i + 1][k + 1]);
                vertex(ring[i + 1][k], norm[i + 1][k]);
            }
        }
        GL11.glEnd();
    }

    /** A part of an ellipsoid between two longitudes (around y; 0 = +x), closed by its flat cut faces. */
    public static void ellipsoidPart(Vec3d c, double rx, double ry, double rz, double ph0, double ph1, float[] col) {
        int lat = 10, lon = 12;
        color(col);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < lat; ++i) {
            for (int j = 0; j < lon; ++j) {
                partVertex(c, rx, ry, rz, i, ph0 + (ph1 - ph0) * j / lon, lat);
                partVertex(c, rx, ry, rz, i, ph0 + (ph1 - ph0) * (j + 1) / lon, lat);
                partVertex(c, rx, ry, rz, i + 1, ph0 + (ph1 - ph0) * (j + 1) / lon, lat);
                partVertex(c, rx, ry, rz, i + 1, ph0 + (ph1 - ph0) * j / lon, lat);
            }
        }
        GL11.glEnd();
        // the cut faces (half ellipses in the planes of ph0 and ph1)
        for (double ph : new double[] { ph0, ph1 }) {
            Vec3d n = new Vec3d(-Math.sin(ph), 0, Math.cos(ph)).multiply(ph == ph0 ? -1 : 1);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            vertex(c, n);
            for (int i = 0; i <= lat; ++i) {
                double th = Math.PI * i / lat;
                vertex(new Vec3d(c.x + Math.sin(th) * Math.cos(ph) * rx, c.y + Math.cos(th) * ry,
                        c.z + Math.sin(th) * Math.sin(ph) * rz), n);
            }
            GL11.glEnd();
        }
    }

    private static void partVertex(Vec3d c, double rx, double ry, double rz, int i, double ph, int lat) {
        double th = Math.PI * i / lat;
        double sx = Math.sin(th) * Math.cos(ph), sy = Math.cos(th), sz = Math.sin(th) * Math.sin(ph);
        vertex(new Vec3d(c.x + sx * rx, c.y + sy * ry, c.z + sz * rz), new Vec3d(sx / rx, sy / ry, sz / rz).normalize());
    }

    /**
     * A convex polygon (2D points along u and v from o) extruded by its thickness along u x v: its two faces and its
     * sides.
     */
    public static void plate(Vec3d o, Vec3d u, Vec3d v, double[][] poly, double thick, float[] col) {
        Vec3d w = u.crossProduct(v).normalize();
        int n = poly.length;
        Vec3d[] p = new Vec3d[n];
        Vec3d cen = Vec3d.ZERO;
        for (int i = 0; i < n; ++i) {
            p[i] = o.add(u.multiply(poly[i][0])).add(v.multiply(poly[i][1]));
            cen = cen.add(p[i]);
        }
        cen = cen.multiply(1.0 / n);
        Vec3d h = w.multiply(thick / 2);
        color(col);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d off = h.multiply(s), nn = w.multiply(s);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            vertex(cen.add(off), nn);
            for (int i = 0; i <= n; ++i) {
                vertex(p[i % n].add(off), nn);
            }
            GL11.glEnd();
        }
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < n; ++i) {
            Vec3d a = p[i], b = p[(i + 1) % n];
            Vec3d sn = b.subtract(a).crossProduct(w);
            sn = sn.lengthSquared() < 1e-12 ? w : sn.normalize();
            if (sn.dotProduct(a.subtract(cen)) < 0) {
                sn = sn.negate();
            }
            vertex(a.subtract(h), sn);
            vertex(b.subtract(h), sn);
            vertex(b.add(h), sn);
            vertex(a.add(h), sn);
        }
        GL11.glEnd();
    }

    /** A flat convex polygon laid on both faces of a plate (o, u, v as for the plate, at a distance off). */
    public static void decal(Vec3d o, Vec3d u, Vec3d v, double[][] poly, double off, float[] col) {
        decal(o, u, v, poly, off, col, 0);
    }

    /**
     * A flat convex polygon laid on a face of a plate (o, u, v as for the plate, at a distance off): side +1 on the
     * side of u x v, -1 on the other, 0 on both.
     */
    public static void decal(Vec3d o, Vec3d u, Vec3d v, double[][] poly, double off, float[] col, int side) {
        Vec3d w = u.crossProduct(v).normalize();
        int n = poly.length;
        Vec3d cen = Vec3d.ZERO;
        Vec3d[] p = new Vec3d[n];
        for (int i = 0; i < n; ++i) {
            p[i] = o.add(u.multiply(poly[i][0])).add(v.multiply(poly[i][1]));
            cen = cen.add(p[i]);
        }
        cen = cen.multiply(1.0 / n);
        color(col);
        for (int s = -1; s <= 1; s += 2) {
            if (side != 0 && s != side) {
                continue;
            }
            Vec3d d = w.multiply(off * s), nn = w.multiply(s);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            vertex(cen.add(d), nn);
            for (int i = 0; i <= n; ++i) {
                vertex(p[i % n].add(d), nn);
            }
            GL11.glEnd();
        }
    }

    /** A regular polygon of n points (a circle) around (cx, cy), for plates and decals. */
    public static double[][] circle(double cx, double cy, double r, int n) {
        double[][] pts = new double[n][2];
        for (int k = 0; k < n; ++k) {
            pts[k][0] = cx + r * Math.cos(Math.PI * 2 * k / n);
            pts[k][1] = cy + r * Math.sin(Math.PI * 2 * k / n);
        }
        return pts;
    }

    /** A cone from its base (radius r) to its tip. */
    public static void cone(Vec3d base, Vec3d tip, double r, float[] col) {
        latheAxis(base, tip, new double[][] { { 0, r }, { 1, 0 } }, 7, col);
    }

    /** A single lit triangle (a spike of a crest, a tooth). */
    public static void triangle(Vec3d a, Vec3d b, Vec3d c, float[] col) {
        Vec3d n = b.subtract(a).crossProduct(c.subtract(a));
        n = n.lengthSquared() < 1e-12 ? new Vec3d(0, 1, 0) : n.normalize();
        color(col);
        GL11.glBegin(GL11.GL_TRIANGLES);
        vertex(a, n);
        vertex(b, n);
        vertex(c, n);
        GL11.glEnd();
    }

    /** A ribbon facing the camera through the points (a rope of the nets). */
    public static void ribbon(Vec3d[] pts, double width, Vector3f cam, float[] col) {
        color(col);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < pts.length - 1; ++i) {
            Vec3d p = pts[i], q = pts[i + 1];
            Vec3d toCam = new Vec3d(cam.x - p.x, cam.y - p.y, cam.z - p.z);
            Vec3d side = q.subtract(p).crossProduct(toCam);
            if (side.lengthSquared() < 1e-12) {
                continue;
            }
            side = side.normalize().multiply(width / 2);
            Vec3d n = toCam.normalize();
            vertex(p.add(side), n);
            vertex(q.add(side), n);
            vertex(q.subtract(side), n);
            vertex(p.subtract(side), n);
        }
        GL11.glEnd();
    }

}
