package cn.lambdalib2.util;

import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.Tessellator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Port of LambdaLib2 RenderUtils (client only), on the {@link GL11} emulation.
 */
public class RenderUtils {

    private static Identifier textureState = null;
    private static boolean textureStatePushed = false;

    /**
     * Stores the current texture state. stack depth: 1
     */
    public static void pushTextureState() {
        if (textureStatePushed) {
            throw new RuntimeException("RenderUtils:Texture State Overflow");
        }
        textureStatePushed = true;
        textureState = GL11.getBoundTexture();
    }

    /**
     * Restores the stored texture state. stack depth: 1
     */
    public static void popTextureState() {
        if (!textureStatePushed) {
            throw new RuntimeException("RenderUtils:Texture State Underflow");
        }
        if (textureState != null) {
            GL11.bindTexture(textureState);
        }
        textureState = null;
        textureStatePushed = false;
    }

    public static void glVertexAndUV(Vec3d vertex, double u, double v) {
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(vertex.x, vertex.y, vertex.z);
    }

    public static void glVertexAndUV(double x, double y, double z, double u, double v) {
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(x, y, z);
    }

    public static void glVertex(Vec3d vertex) {
        GL11.glVertex3d(vertex.x, vertex.y, vertex.z);
    }

    public static void glTranslate(Vec3d v) {
        GL11.glTranslated(v.x, v.y, v.z);
    }

    public static void glScale(Vec3d v) {
        GL11.glScaled(v.x, v.y, v.z);
    }

    public static void glRotate(double angle, Vec3d axis) {
        GL11.glRotated(angle, axis.x, axis.y, axis.z);
    }

    public static void loadTexture(Identifier src) {
        GL11.bindTexture(src);
    }

    public static void drawEquippedItem(double width, Identifier texture) {
        drawEquippedItem(width, texture, texture);
    }

    public static void drawEquippedItemOverlay(double width, Identifier texture) {
        drawEquippedItem(width, texture, texture, 0, 0, 1, 1, true);
    }

    public static void drawEquippedItem(double width, Identifier front, Identifier back) {
        drawEquippedItem(width, front, back, 0, 0, 1, 1, false);
    }

    private static void drawEquippedItem(double w, Identifier front, Identifier back,
                                         double u1, double v1, double u2, double v2, boolean faceOnly) {
        Tessellator t = Tessellator.instance;
        Vec3d a1 = new Vec3d(0, 0, w),
            a2 = new Vec3d(1, 0, w),
            a3 = new Vec3d(1, 1, w),
            a4 = new Vec3d(0, 1, w),
            a5 = new Vec3d(0, 0, -w),
            a6 = new Vec3d(1, 0, -w),
            a7 = new Vec3d(1, 1, -w),
            a8 = new Vec3d(0, 1, -w);

        GL11.glPushMatrix();

        RenderUtils.loadTexture(back);
        t.startDrawingQuads();
        t.setNormal(0.0F, 0.0F, 1.0F);
        addVertex(a1, u2, v2);
        addVertex(a2, u1, v2);
        addVertex(a3, u1, v1);
        addVertex(a4, u2, v1);
        t.draw();

        RenderUtils.loadTexture(front);
        t.startDrawingQuads();
        t.setNormal(0.0F, 0.0F, -1.0F);
        addVertex(a8, u2, v1);
        addVertex(a7, u1, v1);
        addVertex(a6, u1, v2);
        addVertex(a5, u2, v2);
        t.draw();

        int var7;
        float var8;
        double var9;
        float var10;

        int tileSize = 32;
        float tx = 1.0f / (32 * tileSize);

        if (!faceOnly) {
            t.startDrawingQuads();
            t.setNormal(-1.0F, 0.0F, 0.0F);
            for (var7 = 0; var7 < tileSize; ++var7) {
                var8 = (float) var7 / tileSize;
                var9 = u2 - (u2 - u1) * var8 - tx;
                var10 = 1.0F * var8;
                t.addVertexWithUV(var10, 0.0D, -w, var9, v2);
                t.addVertexWithUV(var10, 0.0D, w, var9, v2);
                t.addVertexWithUV(var10, 1.0D, w, var9, v1);
                t.addVertexWithUV(var10, 1.0D, -w, var9, v1);

                t.addVertexWithUV(var10, 1.0D, w, var9, v1);
                t.addVertexWithUV(var10, 0.0D, w, var9, v2);
                t.addVertexWithUV(var10, 0.0D, -w, var9, v2);
                t.addVertexWithUV(var10, 1.0D, -w, var9, v1);
            }
            t.draw();
        }

        GL11.glPopMatrix();
    }

    private static void addVertex(Vec3d vec, double u, double v) {
        Tessellator t = Tessellator.instance;
        t.addVertexWithUV(vec.x, vec.y, vec.z, u, v);
    }

    public static void addVertexLegacy(Vec3d vertex, double u, double v) {
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(vertex.x, vertex.y, vertex.z);
    }

    /**
     * Shader mods aren't supported in the port: never in shadow pass.
     */
    public static boolean isInShadowPass() {
        return false;
    }

    /**
     * Draws a 70% black overlay over the whole screen.
     */
    public static void drawBlackout() {
        Matrix4f prevProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        com.mojang.blaze3d.systems.VertexSorter prevSorter = RenderSystem.getVertexSorting();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(1, 0, 1, 0, -1, 1),
                com.mojang.blaze3d.systems.VertexSorter.BY_Z);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        GL11.pushContext(new net.minecraft.client.util.math.MatrixStack());
        org.joml.Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity();
        RenderSystem.applyModelViewMatrix();

        GL11.glColor4d(0, 0, 0, 0.7);
        HudUtils.colorRect(0, 0, 1, 1);

        mv.popMatrix();
        RenderSystem.applyModelViewMatrix();
        GL11.popContext();

        RenderSystem.setProjectionMatrix(prevProj, prevSorter);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4d(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_CULL_FACE);
    }

}
