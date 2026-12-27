package cn.academy.ability.vanilla.mentalout.vat.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat;
import cn.lambdalib2.multiblock.RenderBlockMulti;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Exterior, the brain vat (client only, 5x5x8): a metal base and cap, a glass tank filled with a glowing amber
 * nutrient liquid, and the brain floating in it, growing with its development; bubbles rise, cables feed the brain
 * and light strips show the state (red: no power, blue: growing, cyan: charging, gold: ready).
 * Not part of the original mod. Kept aside (2026-12-22): the vat is now drawn by RenderExteriorVat, from a model made with
 * Blender (tools/mentalout/exterior.py).
 */
public class RenderExteriorVatV1 extends RenderBlockMulti<TileExteriorVat> {

    public static final RenderExteriorVatV1 instance = new RenderExteriorVatV1();

    private static final Identifier METAL = Resources.getTexture("blocks/exterior_vat_metal");
    private static final Identifier GLASS = Resources.getTexture("blocks/exterior_vat_glass");
    private static final Identifier LIQUID = Resources.getTexture("blocks/exterior_vat_liquid");
    private static final Identifier BRAIN = Resources.getTexture("blocks/exterior_brain");
    private static final Identifier BUBBLE = Resources.getTexture("effects/mo_particle");

    private static final double BASE_TOP = 1.1, CAP_BOTTOM = 6.85, TOP = 8.0;
    private static final double FRAME_R = 2.46, TANK_R = 2.2, LIQUID_R = 2.08;
    private static final double LIQUID_TOP = CAP_BOTTOM - 0.12;
    private static final double BRAIN_Y = 4.0;
    /** Brain scale: undeveloped, and the growth up to the developed brain. */
    private static final double BRAIN_MIN = 0.2, BRAIN_GROWTH = 1.35;
    private static final int SEG = 32, LAT = 32, LON = 64, BUBBLES = 40;

    /** The brain mesh (unit size): position, texture coordinates and shade of each vertex. */
    private final float[] bx, by, bz, bu, bv, bc;

    private RenderExteriorVatV1() {
        int n = (LAT + 1) * (LON + 1);
        bx = new float[n];
        by = new float[n];
        bz = new float[n];
        bu = new float[n];
        bv = new float[n];
        bc = new float[n];
        for (int i = 0; i <= LAT; ++i) {
            double lat = (i / (double) LAT - 0.5) * Math.PI;
            for (int j = 0; j <= LON; ++j) {
                double lon = j / (double) LON * Math.PI * 2;
                double nx = Math.cos(lat) * Math.cos(lon), ny = Math.sin(lat), nz = Math.cos(lat) * Math.sin(lon);
                // Gyri, the longitudinal fissure between the hemispheres, a flatter underside
                double b = 1 + 0.035 * Math.sin(9 * nx + 4 * ny) * Math.sin(7 * nz - 3 * ny)
                        + 0.025 * Math.sin(13 * nz + 5 * nx);
                if (ny > -0.35) {
                    b -= 0.13 * Math.exp(-(nx * nx) / 0.006) * Math.min(1, (ny + 0.35) * 3);
                }
                if (ny < -0.55) {
                    b -= 0.15 * (-0.55 - ny);
                }
                int k = i * (LON + 1) + j;
                bx[k] = (float) (nx * 1.0 * b);
                by[k] = (float) (ny * 0.78 * b);
                bz[k] = (float) (nz * 1.18 * b);
                bu[k] = (float) (j / (double) LON * 2);
                bv[k] = (float) (i / (double) LAT);
                // Shaded by hand (no world lighting in the glowing tank): light from above, grooves darker
                double shade = 0.62 + 0.4 * Math.max(0, 0.45 * nx + 0.75 * ny + 0.48 * nz) + 0.6 * (b - 1);
                bc[k] = (float) Math.max(0.35, Math.min(1.0, shade));
            }
        }
    }

    /** Only the origin draws the vat: the other 199 blocks are skipped before any render call. */
    @Override
    public boolean isInRenderDistance(TileExteriorVat te, Vec3d pos) {
        return te.isOrigin() && Vec3d.ofCenter(te.getPos()).isInRange(pos, getRenderDistance());
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

    /**
     * Pass 0: the opaque parts (metal, light strips, cables, brain). Pass 1, after the translucent terrain: the glass,
     * liquid and bubbles, so that everything behind the vat (the other tile entities included) is already drawn
     * when they are blended over it.
     */
    @Override
    public void drawAtOrigin(TileExteriorVat te) {
        double time = GameTimer.getTime();
        int light = currentLight;
        GL11.glPushMatrix();
        if (currentPass == 0) {
            drawSolid(te, time);
        } else {
            drawTranslucent(te, time);
        }
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_BACK);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(light & 0xFFFF, (light >>> 16) & 0xFFFF);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

    private void drawSolid(TileExteriorVat te, double time) {
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDepthMask(true);

        // Metal base and cap (world lit)
        RenderUtils.loadTexture(METAL);
        GL11.glColor4f(1, 1, 1, 1);
        prism(FRAME_R, 0, BASE_TOP);
        disk(FRAME_R, 0, 8, false); // the underside (it was open: seen from below, the vat was hollow)
        disk(FRAME_R, BASE_TOP, 8, true);
        prism(FRAME_R, CAP_BOTTOM, TOP);
        disk(FRAME_R, TOP, 8, true);
        disk(FRAME_R, CAP_BOTTOM, 8, false);

        // Everything else glows
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);

        // State light strips
        float[] col;
        double speed;
        if (te.isReady()) {
            col = new float[] { 1.0f, 0.78f, 0.25f };
            speed = 5;
        } else if (te.isDeveloped()) {
            col = new float[] { 0.35f, 0.9f, 1.0f };
            speed = 2.5;
        } else if (te.getEnergy() < TileExteriorVat.DEVELOP_COST) {
            col = new float[] { 0.75f, 0.18f, 0.2f };
            speed = 0.8;
        } else {
            col = new float[] { 0.3f, 0.5f, 1.0f };
            speed = 1.6;
        }
        float pulse = (float) (0.7 + 0.3 * Math.sin(time * speed));
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(col[0] * pulse, col[1] * pulse, col[2] * pulse, 1);
        strip(FRAME_R + 0.012, 0.78, 0.92);
        strip(FRAME_R + 0.012, 7.12, 7.24);
        GL11.glEnable(GL11.GL_TEXTURE_2D);

        // The brain, and the cables holding it
        double grow = BRAIN_MIN + BRAIN_GROWTH * Math.min(1, te.development);
        double scale = grow * (1 + 0.012 * Math.sin(time * 2.2));
        double brainY = BRAIN_Y + 0.06 * Math.sin(time * 0.7);
        double brainTop = brainY + 0.66 * scale;
        RenderUtils.loadTexture(METAL);
        GL11.glColor4f(0.32f, 0.35f, 0.42f, 1);
        for (int k = 0; k < 4; ++k) {
            double a = Math.PI / 4 + k * Math.PI / 2, ca = Math.cos(a), sa = Math.sin(a);
            tube(ca * 0.3 * scale, brainTop, sa * 0.3 * scale, ca * 0.9, CAP_BOTTOM, sa * 0.9, 0.09);
        }

        GL11.glPushMatrix();
        GL11.glTranslated(0, brainY, 0);
        GL11.glRotated(8 * Math.sin(time * 0.3), 0, 1, 0);
        GL11.glScaled(scale, scale, scale);
        RenderUtils.loadTexture(BRAIN);
        brain();
        GL11.glPopMatrix();
    }

    private void drawTranslucent(TileExteriorVat te, double time) {
        // The camera in the space of the vat (the stack's base space is centered on the camera), for the bubbles
        Vector3f cam = new Matrix4f(GL11.getModelView()).invert().transformPosition(new Vector3f());
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);

        // Blended without depth writing, back to front (far halves first)
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDepthMask(false);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        float charge = (float) Math.min(1, te.getEnergy() / te.getMaxEnergy());
        double flow = (time * 0.05) % 1.0;

        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_FRONT);
        glass();
        liquid(charge, flow);
        GL11.glDisable(GL11.GL_CULL_FACE);
        disk(LIQUID_R, LIQUID_TOP, SEG, true);

        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        RenderUtils.loadTexture(BUBBLE);
        bubbles(cam, time);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_BACK);
        liquid(charge, flow);
        glass();
    }

    private static void glass() {
        RenderUtils.loadTexture(GLASS);
        GL11.glColor4f(1, 1, 1, 1);
        cylinder(TANK_R, BASE_TOP, CAP_BOTTOM, 10, 0, 1);
    }

    /** The amber liquid, brighter as the vat charges. */
    private static void liquid(float charge, double flow) {
        RenderUtils.loadTexture(LIQUID);
        GL11.glColor4f(0.85f + 0.15f * charge, 0.8f + 0.2f * charge, 0.72f + 0.28f * charge, 0.4f + 0.14f * charge);
        cylinder(LIQUID_R, BASE_TOP + 0.03, LIQUID_TOP, 5, flow, flow + 2.15);
    }

    private static void bubbles(Vector3f cam, double time) {
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < BUBBLES; ++i) {
            double h1 = hash(i * 3 + 1), h2 = hash(i * 3 + 2), h3 = hash(i * 3 + 3);
            double phase = (time * (0.07 + 0.09 * h1) + h2) % 1.0;
            double r = 0.25 + 1.6 * h3, a = h2 * Math.PI * 2 + time * 0.15 + phase * 1.5;
            double y = BASE_TOP + 0.15 + phase * (LIQUID_TOP - BASE_TOP - 0.35);
            GL11.glColor4f(1, 0.95f, 0.75f, (float) (0.6 * Math.sin(Math.PI * phase)));
            billboard(cam, Math.cos(a) * r, y, Math.sin(a) * r, 0.08 + 0.1 * h1);
        }
        GL11.glEnd();
    }

    private static double hash(int n) {
        double s = Math.sin(n * 12.9898) * 43758.5453;
        return s - Math.floor(s);
    }

    // ---- geometry

    private void brain() {
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < LAT; ++i) {
            for (int j = 0; j < LON; ++j) {
                int k = i * (LON + 1) + j;
                brainVertex(k);
                brainVertex(k + 1);
                brainVertex(k + LON + 2);
                brainVertex(k + LON + 1);
            }
        }
        GL11.glEnd();
    }

    private void brainVertex(int k) {
        GL11.glColor4f(bc[k], bc[k], bc[k], 1);
        GL11.glTexCoord2f(bu[k], bv[k]);
        GL11.glVertex3f(bx[k], by[k], bz[k]);
    }

    /** Octagonal prism (flat faces along the axes), lit; the texture keeps the same scale on all sizes. */
    private static void prism(double r, double y0, double y1) {
        double face = 2 * r * Math.sin(Math.PI / 8);
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < 8; ++k) {
            double a0 = Math.PI * (2 * k + 1) / 8, a1 = Math.PI * (2 * k + 3) / 8, am = (a0 + a1) / 2;
            GL11.glNormal3d(Math.cos(am), 0, Math.sin(am));
            double u0 = k * face * 0.5, u1 = (k + 1) * face * 0.5, v = (y1 - y0) * 0.5;
            GL11.glTexCoord2d(u0, 0);
            GL11.glVertex3d(Math.cos(a0) * r, y1, Math.sin(a0) * r);
            GL11.glTexCoord2d(u1, 0);
            GL11.glVertex3d(Math.cos(a1) * r, y1, Math.sin(a1) * r);
            GL11.glTexCoord2d(u1, v);
            GL11.glVertex3d(Math.cos(a1) * r, y0, Math.sin(a1) * r);
            GL11.glTexCoord2d(u0, v);
            GL11.glVertex3d(Math.cos(a0) * r, y0, Math.sin(a0) * r);
        }
        GL11.glEnd();
    }

    /** A band around the octagonal prism, untextured. */
    private static void strip(double r, double y0, double y1) {
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < 8; ++k) {
            double a0 = Math.PI * (2 * k + 1) / 8, a1 = Math.PI * (2 * k + 3) / 8;
            GL11.glVertex3d(Math.cos(a0) * r, y1, Math.sin(a0) * r);
            GL11.glVertex3d(Math.cos(a1) * r, y1, Math.sin(a1) * r);
            GL11.glVertex3d(Math.cos(a1) * r, y0, Math.sin(a1) * r);
            GL11.glVertex3d(Math.cos(a0) * r, y0, Math.sin(a0) * r);
        }
        GL11.glEnd();
    }

    /** Cylinder (faces outwards), the texture repeated uRepeat times around, v from vTop to vBottom. */
    private static void cylinder(double r, double y0, double y1, double uRepeat, double vTop, double vBottom) {
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < SEG; ++k) {
            double a0 = Math.PI * 2 * k / SEG, a1 = Math.PI * 2 * (k + 1) / SEG;
            double u0 = uRepeat * k / SEG, u1 = uRepeat * (k + 1) / SEG;
            GL11.glTexCoord2d(u0, vTop);
            GL11.glVertex3d(Math.cos(a0) * r, y1, Math.sin(a0) * r);
            GL11.glTexCoord2d(u1, vTop);
            GL11.glVertex3d(Math.cos(a1) * r, y1, Math.sin(a1) * r);
            GL11.glTexCoord2d(u1, vBottom);
            GL11.glVertex3d(Math.cos(a1) * r, y0, Math.sin(a1) * r);
            GL11.glTexCoord2d(u0, vBottom);
            GL11.glVertex3d(Math.cos(a0) * r, y0, Math.sin(a0) * r);
        }
        GL11.glEnd();
    }

    /** A disk (a polygon of seg sides), the texture at the same scale as the prisms. */
    private static void disk(double r, double y, int seg, boolean up) {
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glNormal3d(0, up ? 1 : -1, 0);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(0, y, 0);
        for (int k = 0; k <= seg; ++k) {
            double a = Math.PI * (2 * k + 1) / seg, x = Math.cos(a) * r, z = Math.sin(a) * r;
            GL11.glTexCoord2d(x * 0.5, z * 0.5);
            GL11.glVertex3d(x, y, z);
        }
        GL11.glEnd();
    }

    /** A thin square tube from (x0, y0, z0) to (x1, y1, z1). */
    private static void tube(double x0, double y0, double z0, double x1, double y1, double z1, double w) {
        double[][] offs = { { -w, -w }, { w, -w }, { w, w }, { -w, w } };
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < 4; ++k) {
            double[] p = offs[k], q = offs[(k + 1) % 4];
            GL11.glTexCoord2d(0, 0);
            GL11.glVertex3d(x0 + p[0], y0, z0 + p[1]);
            GL11.glTexCoord2d(0.25, 0);
            GL11.glVertex3d(x0 + q[0], y0, z0 + q[1]);
            GL11.glTexCoord2d(0.25, 1);
            GL11.glVertex3d(x1 + q[0], y1, z1 + q[1]);
            GL11.glTexCoord2d(0, 1);
            GL11.glVertex3d(x1 + p[0], y1, z1 + p[1]);
        }
        GL11.glEnd();
    }

    /** The four corners of a square facing the camera, inside a GL_QUADS block. */
    private static void billboard(Vector3f cam, double x, double y, double z, double size) {
        double dx = cam.x - x, dy = cam.y - y, dz = cam.z - z;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4) {
            return;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        // right = up x dir, up' = dir x right
        double rx = dz, rz = -dx, rl = Math.sqrt(rx * rx + rz * rz);
        if (rl < 1e-4) {
            rx = 1;
            rz = 0;
        } else {
            rx /= rl;
            rz /= rl;
        }
        double ux = dy * rz, uy = dz * rx - dx * rz, uz = -dy * rx;
        double s = size / 2;
        GL11.glTexCoord2d(0, 1);
        GL11.glVertex3d(x + (-rx - ux) * s, y - uy * s, z + (-rz - uz) * s);
        GL11.glTexCoord2d(1, 1);
        GL11.glVertex3d(x + (rx - ux) * s, y - uy * s, z + (rz - uz) * s);
        GL11.glTexCoord2d(1, 0);
        GL11.glVertex3d(x + (rx + ux) * s, y + uy * s, z + (rz + uz) * s);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(x + (-rx + ux) * s, y + uy * s, z + (-rz + uz) * s);
    }

}
