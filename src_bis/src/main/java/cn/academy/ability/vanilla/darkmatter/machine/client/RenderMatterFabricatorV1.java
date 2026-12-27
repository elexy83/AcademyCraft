package cn.academy.ability.vanilla.darkmatter.machine.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.darkmatter.client.MatterDraw;
import cn.academy.ability.vanilla.darkmatter.machine.TileMatterFabricator;
import cn.lambdalib2.multiblock.RenderBlockMulti;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The matter fabricator (client only, 3x3x3): metal base and cap like the Exterior vat, a glass tank, and inside a
 * core of white crystals of unknown matter that grows and shines with the charge. Light strips: red when empty,
 * cyan while charging, white when ready. Pass 0: the opaque parts; pass 1: the glow and the glass.
 * (The first model, drawn by code, 2026-11-21; kept aside since the model made with Blender replaced it, 2026-12-16:
 * RenderMatterFabricator. To use it again, the tile must render in two passes again (IRenderPass, LegacyTileRender).)
 */
public class RenderMatterFabricatorV1 extends RenderBlockMulti<TileMatterFabricator> {

    public static final RenderMatterFabricatorV1 instance = new RenderMatterFabricatorV1();

    private static final Identifier METAL = Resources.getTexture("blocks/exterior_vat_metal");
    private static final Identifier GLASS = Resources.getTexture("blocks/exterior_vat_glass");

    private static final double BASE_TOP = 0.55, CAP_BOTTOM = 2.45, TOP = 3.0, FRAME_R = 1.46, TANK_R = 1.25;
    private static final int SEG = 24;

    private RenderMatterFabricatorV1() {}

    /** Only the origin draws the machine. */
    @Override
    public boolean isInRenderDistance(TileMatterFabricator te, net.minecraft.util.math.Vec3d pos) {
        return te.isOrigin() && Vec3d.ofCenter(te.getPos()).isInRange(pos, getRenderDistance());
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

    @Override
    public void drawAtOrigin(TileMatterFabricator te) {
        double time = GameTimer.getTime();
        int light = currentLight;
        float charge = (float) Math.min(1, te.getEnergy() / te.getMaxEnergy());
        GL11.glPushMatrix();
        if (currentPass == 0) {
            drawSolid(te, time, charge);
        } else {
            drawTranslucent(time, charge);
        }
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_BACK);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(light & 0xFFFF, (light >>> 16) & 0xFFFF);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

    private void drawSolid(TileMatterFabricator te, double time, float charge) {
        GL11.glDisable(GL11.GL_CULL_FACE);
        RenderUtils.loadTexture(METAL);
        GL11.glColor4f(1, 1, 1, 1);
        prism(0, BASE_TOP);
        disk(FRAME_R, 0, false); // the underside (it was open: seen from below, the machine was hollow)
        disk(FRAME_R, BASE_TOP, true);
        prism(CAP_BOTTOM, TOP);
        disk(FRAME_R, TOP, true);
        disk(FRAME_R, CAP_BOTTOM, false);

        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        float pulse = (float) (0.7 + 0.3 * Math.sin(time * (te.isCharged() ? 4 : 1.6)));
        if (te.isCharged()) {
            GL11.glColor4f(pulse, pulse, pulse, 1);
        } else if (te.getEnergy() > 0) {
            GL11.glColor4f(0.35f * pulse, 0.9f * pulse, pulse, 1);
        } else {
            GL11.glColor4f(0.75f * pulse, 0.18f * pulse, 0.2f * pulse, 1);
        }
        strip(0.3, 0.4);
        strip(2.6, 2.68);
        // The core of crystals, growing with the charge
        double size = 0.25 + 0.35 * charge;
        float shine = 0.75f + 0.25f * charge;
        GL11.glColor4f(shine, shine, shine, 1);
        crystal(new Vec3d(0, 1.5, 0), size, time * 0.6);
        for (int i = 0; i < 3; ++i) {
            double a = time * 0.9 + i * Math.PI * 2 / 3;
            crystal(new Vec3d(Math.cos(a) * 0.7, 1.5 + 0.2 * Math.sin(time * 1.3 + i), Math.sin(a) * 0.7), size * 0.4,
                    -time * 1.2 + i);
        }
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private void drawTranslucent(double time, float charge) {
        Vector3f cam = MatterDraw.camera();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.setLightmapTextureCoords(240f, 240f);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDepthMask(false);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        MatterDraw.billboard(MatterDraw.GLOW, cam, new Vec3d(0, 1.5, 0), 1.5 + 1.5 * charge, 0, 1, 1, 1,
                0.25f + 0.45f * charge);
        for (int i = 0; i < 6; ++i) {
            double f = (time * 0.4 + MatterDraw.hash(i)) % 1.0, a = MatterDraw.hash(i + 9) * Math.PI * 2 + time;
            MatterDraw.billboard(MatterDraw.SPARKLE, cam, new Vec3d(Math.cos(a) * 0.9, BASE_TOP + 0.2 + f * 1.7,
                    Math.sin(a) * 0.9), 0.2, time * 2 + i, 1, 1, 1, charge * (float) Math.sin(Math.PI * f));
        }
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        RenderUtils.loadTexture(GLASS);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_FRONT);
        cylinder();
        GL11.glCullFace(GL11.GL_BACK);
        cylinder();
    }

    /** An octahedron of glowing matter (flat color), turned by rot radians. */
    private static void crystal(Vec3d c, double s, double rot) {
        double h = s * 1.6;
        Vec3d top = c.add(0, h, 0), bottom = c.add(0, -h, 0);
        Vec3d[] mid = new Vec3d[4];
        for (int k = 0; k < 4; ++k) {
            double a = rot + k * Math.PI / 2;
            mid[k] = c.add(Math.cos(a) * s, 0, Math.sin(a) * s);
        }
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int k = 0; k < 4; ++k) {
            Vec3d a = mid[k], b = mid[(k + 1) % 4];
            vertex(top);
            vertex(a);
            vertex(b);
            vertex(bottom);
            vertex(b);
            vertex(a);
        }
        GL11.glEnd();
    }

    private static void vertex(Vec3d p) {
        GL11.glVertex3d(p.x, p.y, p.z);
    }

    private static void prism(double y0, double y1) {
        double face = 2 * FRAME_R * Math.sin(Math.PI / 8);
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < 8; ++k) {
            double a0 = Math.PI * (2 * k + 1) / 8, a1 = Math.PI * (2 * k + 3) / 8, am = (a0 + a1) / 2;
            GL11.glNormal3d(Math.cos(am), 0, Math.sin(am));
            double u0 = k * face * 0.5, u1 = (k + 1) * face * 0.5, v = (y1 - y0) * 0.5;
            GL11.glTexCoord2d(u0, 0);
            GL11.glVertex3d(Math.cos(a0) * FRAME_R, y1, Math.sin(a0) * FRAME_R);
            GL11.glTexCoord2d(u1, 0);
            GL11.glVertex3d(Math.cos(a1) * FRAME_R, y1, Math.sin(a1) * FRAME_R);
            GL11.glTexCoord2d(u1, v);
            GL11.glVertex3d(Math.cos(a1) * FRAME_R, y0, Math.sin(a1) * FRAME_R);
            GL11.glTexCoord2d(u0, v);
            GL11.glVertex3d(Math.cos(a0) * FRAME_R, y0, Math.sin(a0) * FRAME_R);
        }
        GL11.glEnd();
    }

    private static void strip(double y0, double y1) {
        double r = FRAME_R + 0.012;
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

    private static void cylinder() {
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < SEG; ++k) {
            double a0 = Math.PI * 2 * k / SEG, a1 = Math.PI * 2 * (k + 1) / SEG;
            double u0 = 6.0 * k / SEG, u1 = 6.0 * (k + 1) / SEG;
            GL11.glTexCoord2d(u0, 0);
            GL11.glVertex3d(Math.cos(a0) * TANK_R, CAP_BOTTOM, Math.sin(a0) * TANK_R);
            GL11.glTexCoord2d(u1, 0);
            GL11.glVertex3d(Math.cos(a1) * TANK_R, CAP_BOTTOM, Math.sin(a1) * TANK_R);
            GL11.glTexCoord2d(u1, 1);
            GL11.glVertex3d(Math.cos(a1) * TANK_R, BASE_TOP, Math.sin(a1) * TANK_R);
            GL11.glTexCoord2d(u0, 1);
            GL11.glVertex3d(Math.cos(a0) * TANK_R, BASE_TOP, Math.sin(a0) * TANK_R);
        }
        GL11.glEnd();
    }

    private static void disk(double r, double y, boolean up) {
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glNormal3d(0, up ? 1 : -1, 0);
        GL11.glTexCoord2d(0, 0);
        GL11.glVertex3d(0, y, 0);
        for (int k = 0; k <= 8; ++k) {
            double a = Math.PI * (2 * k + 1) / 8, x = Math.cos(a) * r, z = Math.sin(a) * r;
            GL11.glTexCoord2d(x * 0.5, z * 0.5);
            GL11.glVertex3d(x, y, z);
        }
        GL11.glEnd();
    }

}
