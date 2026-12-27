package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.Resources;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Drawing of the unknown matter of Dark Matter (client only), with the GL11 emulation: feathers, glows, sparkles,
 * light bands, and lit solid shapes (the beetle).
 */
public final class MatterDraw {

    private MatterDraw() {}

    /** A feather, its quill at v = 0 and its tip at v = 1 (filtered, see its .mcmeta). */
    public static final Identifier FEATHER = Resources.getTexture("effects/dm_feather");
    /** The halo of a feather, drawn additively 1.7 times wider and a little longer than it. */
    public static final Identifier FEATHER_GLOW = Resources.getTexture("effects/dm_feather_glow");
    /** The cover of a wing's leading edge, along the bones (u from the shoulder to the hand's tip, v downward). */
    public static final Identifier WING_EDGE = Resources.getTexture("effects/dm_wing_edge");
    /** The feather of the first version of the wings (WingsRenderV1). */
    public static final Identifier FEATHER_V1 = Resources.getTexture("effects/dm_feather_v1");
    public static final Identifier GLOW = Resources.getTexture("effects/dm_glow");
    public static final Identifier SPARKLE = Resources.getTexture("effects/dm_sparkle");
    public static final Identifier BEAM = Resources.getTexture("effects/dm_beam");
    /** A ray of light fading along its length (v). */
    public static final Identifier RAY = Resources.getTexture("effects/dm_ray");
    public static final Identifier RING = Resources.getTexture("effects/hydro_ring");

    /** The camera position in the current local space (the stack's base space is centered on the camera). */
    public static Vector3f camera() {
        return new Matrix4f(GL11.getModelView()).invert().transformPosition(new Vector3f());
    }

    /** Translucent state (alpha blending), glowing (full bright, no lighting), no depth writing nor culling. */
    public static void beginSoft() {
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);
    }

    /** Additive blending (light), from beginSoft. */
    public static void additive(boolean on) {
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, on ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    public static void end() {
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
        GL11.glColor4f(1, 1, 1, 1);
    }

    /** Rotation of v around the unit axis k by the angle (radians). */
    public static Vec3d rotate(Vec3d v, Vec3d k, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return v.multiply(c).add(k.crossProduct(v).multiply(s)).add(k.multiply(k.dotProduct(v) * (1 - c)));
    }

    /** A cheap stable pseudo random in [0, 1). */
    public static double hash(int n) {
        double s = Math.sin(n * 12.9898 + 7.233) * 43758.5453;
        return s - Math.floor(s);
    }

    // ---- textured quads

    /** A feather from its base to its tip, its width across side (unit); the texture's v goes from base to tip. */
    public static void feather(Vec3d base, Vec3d tip, Vec3d side, double width, float r, float g, float b, float alpha) {
        Vec3d w0 = side.multiply(width / 2), w1 = side.multiply(width * 0.3);
        GL11.glColor4f(r, g, b, alpha);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(base.x - w0.x, base.y - w0.y, base.z - w0.z);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(base.x + w0.x, base.y + w0.y, base.z + w0.z);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(tip.x + w1.x, tip.y + w1.y, tip.z + w1.z);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(tip.x - w1.x, tip.y - w1.y, tip.z - w1.z);
        GL11.glEnd();
    }

    /**
     * The 4 vertices of a feather quad (inside a GL_QUADS block opened by the caller: many feathers in one draw).
     */
    public static void featherQuad(Vec3d base, Vec3d tip, Vec3d side, double width, float r, float g, float b, float a) {
        Vec3d w0 = side.multiply(width / 2), w1 = side.multiply(width * 0.3);
        GL11.glColor4f(r, g, b, a);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(base.x - w0.x, base.y - w0.y, base.z - w0.z);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(base.x + w0.x, base.y + w0.y, base.z + w0.z);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(tip.x + w1.x, tip.y + w1.y, tip.z + w1.z);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(tip.x - w1.x, tip.y - w1.y, tip.z - w1.z);
    }

    /**
     * The 4 vertices of a band from a to b facing the camera, width w0 at a and w1 at b, the texture's v going from 0
     * at a to 1 at b (inside a GL_QUADS block opened by the caller).
     */
    public static void bandQuad(Vector3f cam, Vec3d a, Vec3d b, double w0, double w1, float r, float g, float bl,
                                float alpha) {
        Vec3d mid = a.add(b).multiply(0.5);
        Vec3d side = b.subtract(a).crossProduct(new Vec3d(cam.x - mid.x, cam.y - mid.y, cam.z - mid.z));
        if (side.lengthSquared() < 1e-12) {
            return;
        }
        side = side.normalize();
        Vec3d s0 = side.multiply(w0 / 2), s1 = side.multiply(w1 / 2);
        GL11.glColor4f(r, g, bl, alpha);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(a.x - s0.x, a.y - s0.y, a.z - s0.z);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(a.x + s0.x, a.y + s0.y, a.z + s0.z);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(b.x + s1.x, b.y + s1.y, b.z + s1.z);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(b.x - s1.x, b.y - s1.y, b.z - s1.z);
    }

    /** A square of the given texture facing the camera, turned by rot radians. */
    public static void billboard(Identifier tex, Vector3f cam, Vec3d p, double size, double rot,
                                 float r, float g, float b, float a) {
        if (a <= 0 || size <= 0) {
            return;
        }
        Vec3d view = new Vec3d(cam.x - p.x, cam.y - p.y, cam.z - p.z);
        if (view.lengthSquared() < 1e-9) {
            return;
        }
        view = view.normalize();
        Vec3d right = view.crossProduct(Math.abs(view.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
        Vec3d up = right.crossProduct(view).normalize();
        double c = Math.cos(rot), s = Math.sin(rot);
        Vec3d u = right.multiply(c).add(up.multiply(s)).multiply(size / 2);
        Vec3d v = up.multiply(c).subtract(right.multiply(s)).multiply(size / 2);
        RenderUtils.loadTexture(tex);
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(p.x - u.x - v.x, p.y - u.y - v.y, p.z - u.z - v.z);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(p.x + u.x - v.x, p.y + u.y - v.y, p.z + u.z - v.z);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(p.x + u.x + v.x, p.y + u.y + v.y, p.z + u.z + v.z);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(p.x - u.x + v.x, p.y - u.y + v.y, p.z - u.z + v.z);
        GL11.glEnd();
    }

    /** A band through the points facing the camera (widths[i] at pts[i]); the texture's v runs along it. */
    public static void ribbon(Identifier tex, Vector3f cam, Vec3d[] pts, double[] widths, float r, float g, float b,
                              float a) {
        int n = pts.length;
        if (n < 2 || a <= 0) {
            return;
        }
        RenderUtils.loadTexture(tex);
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_QUADS);
        Vec3d prevL = null, prevR = null;
        for (int i = 0; i < n; ++i) {
            Vec3d t = pts[Math.min(n - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            Vec3d view = new Vec3d(cam.x - pts[i].x, cam.y - pts[i].y, cam.z - pts[i].z);
            Vec3d side = t.crossProduct(view);
            side = side.lengthSquared() < 1e-12 ? new Vec3d(0, 1, 0) : side.normalize();
            Vec3d l = pts[i].subtract(side.multiply(widths[i] / 2)), rr = pts[i].add(side.multiply(widths[i] / 2));
            if (prevL != null) {
                double v0 = (i - 1) / (double) (n - 1), v1 = i / (double) (n - 1);
                GL11.glTexCoord2d(0, v0);
                GL11.glVertex3d(prevL.x, prevL.y, prevL.z);
                GL11.glTexCoord2d(1, v0);
                GL11.glVertex3d(prevR.x, prevR.y, prevR.z);
                GL11.glTexCoord2d(1, v1);
                GL11.glVertex3d(rr.x, rr.y, rr.z);
                GL11.glTexCoord2d(0, v1);
                GL11.glVertex3d(l.x, l.y, l.z);
            }
            prevL = l;
            prevR = rr;
        }
        GL11.glEnd();
    }

    /** A flat ring texture on the plane through c spanned by the unit vectors u, v (radius r). */
    public static void flat(Identifier tex, Vec3d c, Vec3d u, Vec3d v, double r, float red, float g, float b, float a) {
        if (a <= 0 || r <= 0) {
            return;
        }
        RenderUtils.loadTexture(tex);
        GL11.glColor4f(red, g, b, a);
        Vec3d du = u.multiply(r), dv = v.multiply(r);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(c.x - du.x - dv.x, c.y - du.y - dv.y, c.z - du.z - dv.z);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(c.x + du.x - dv.x, c.y + du.y - dv.y, c.z + du.z - dv.z);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(c.x + du.x + dv.x, c.y + du.y + dv.y, c.z + du.z + dv.z);
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(c.x - du.x + dv.x, c.y - du.y + dv.y, c.z - du.z + dv.z);
        GL11.glEnd();
    }

    /** A glowing shell (sphere) whose silhouette is brighter, additive: an explosion front, an energy ball. */
    public static void shell(Vec3d c, double radius, Vector3f cam, float r, float g, float b, float alpha) {
        if (alpha <= 0 || radius <= 0) {
            return;
        }
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        int lat = 10, lon = 16;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < lat; ++i) {
            for (int j = 0; j < lon; ++j) {
                shellVertex(c, radius, cam, r, g, b, alpha, i, j, lat, lon);
                shellVertex(c, radius, cam, r, g, b, alpha, i, j + 1, lat, lon);
                shellVertex(c, radius, cam, r, g, b, alpha, i + 1, j + 1, lat, lon);
                shellVertex(c, radius, cam, r, g, b, alpha, i + 1, j, lat, lon);
            }
        }
        GL11.glEnd();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void shellVertex(Vec3d c, double radius, Vector3f cam, float r, float g, float b, float alpha,
                                    int i, int j, int lat, int lon) {
        double th = Math.PI * i / lat, ph = Math.PI * 2 * j / lon;
        double nx = Math.sin(th) * Math.cos(ph), ny = Math.cos(th), nz = Math.sin(th) * Math.sin(ph);
        double px = c.x + nx * radius, py = c.y + ny * radius, pz = c.z + nz * radius;
        double vx = cam.x - px, vy = cam.y - py, vz = cam.z - pz, len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double rim = 1 - (len < 1e-6 ? 1 : Math.abs((vx * nx + vy * ny + vz * nz) / len));
        GL11.glColor4f(r, g, b, alpha * (float) (0.15 + 0.85 * rim * rim));
        GL11.glVertex3d(px, py, pz);
    }

    // ---- lit solids (texture disabled by the caller, world lighting on)

    /** A lit ellipsoid of a flat color. */
    public static void solidEllipsoid(Vec3d c, double rx, double ry, double rz, float r, float g, float b) {
        int lat = 10, lon = 16;
        GL11.glColor4f(r, g, b, 1);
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
        Vec3d n = new Vec3d(sx / rx, sy / ry, sz / rz).normalize();
        GL11.glNormal3d(n.x, n.y, n.z);
        GL11.glVertex3d(c.x + sx * rx, c.y + sy * ry, c.z + sz * rz);
    }

    /** A lit tube of a flat color through the points (radii[i] at pts[i]), closed at its ends by its radii. */
    public static void solidTube(Vec3d[] pts, double[] radii, float r, float g, float b) {
        int n = pts.length, sides = 8;
        GL11.glColor4f(r, g, b, 1);
        Vec3d prevNormal = null;
        Vec3d[][] ring = new Vec3d[n][sides + 1], norm = new Vec3d[n][sides + 1];
        for (int i = 0; i < n; ++i) {
            Vec3d t = pts[Math.min(n - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            t = t.lengthSquared() < 1e-12 ? new Vec3d(0, 1, 0) : t.normalize();
            Vec3d normal = prevNormal == null ?
                    t.crossProduct(Math.abs(t.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize() :
                    prevNormal.subtract(t.multiply(prevNormal.dotProduct(t)));
            normal = normal.lengthSquared() < 1e-12 ? (prevNormal != null ? prevNormal : new Vec3d(1, 0, 0)) : normal.normalize();
            prevNormal = normal;
            Vec3d bin = t.crossProduct(normal);
            for (int k = 0; k <= sides; ++k) {
                double a = Math.PI * 2 * k / sides;
                Vec3d d = normal.multiply(Math.cos(a)).add(bin.multiply(Math.sin(a)));
                norm[i][k] = d;
                ring[i][k] = pts[i].add(d.multiply(radii[i]));
            }
        }
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < n - 1; ++i) {
            for (int k = 0; k < sides; ++k) {
                solidVertex(ring[i][k], norm[i][k]);
                solidVertex(ring[i][k + 1], norm[i][k + 1]);
                solidVertex(ring[i + 1][k + 1], norm[i + 1][k + 1]);
                solidVertex(ring[i + 1][k], norm[i + 1][k]);
            }
        }
        GL11.glEnd();
    }

    private static void solidVertex(Vec3d p, Vec3d n) {
        GL11.glNormal3d(n.x, n.y, n.z);
        GL11.glVertex3d(p.x, p.y, p.z);
    }

}
