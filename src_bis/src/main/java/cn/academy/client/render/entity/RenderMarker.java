package cn.academy.client.render.entity;

import cn.academy.entity.EntityMarker;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.GL20;
import cn.lambdalib2.render.legacy.ShaderNotex;
import cn.lambdalib2.render.legacy.Tessellator;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;

/**
 * @author WeathFolD
 * <p>
 * @RegEntityRender(EntityMarker.class) (client only)
 */
public class RenderMarker extends LegacyEntityRender<EntityMarker> {

    static final Tessellator t = Tessellator.instance;

    final double[][] mulArray = { { 0, 0, 0 }, { 1, 0, 0 }, { 1, 0, 1 }, { 0, 0, 1 }, { 0, 1, 0 }, { 1, 1, 0 },
            { 1, 1, 1 }, { 0, 1, 1 }, };
    final double[] rotArray = { 0, -90, -180, -270, 0, -90, -180, -270 };

    public RenderMarker(EntityRendererFactory.Context renderManager) {
        super(renderManager);
    }

    @Override
    public void doRender(EntityMarker marker, double x, double y, double z, float a, float b) {
        if (!marker.firstUpdated())
            return;
        Entity targ = marker.target;
        float width, height;
        if (targ != null) {
            width = targ.getWidth();
            height = targ.getHeight();
        } else {
            width = marker.width;
            height = marker.height;
        }
        ShaderNotex.instance().useProgram();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        if (marker.ignoreDepth)
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glPushMatrix();

        GL11.glTranslated(x - width / 2, y + 0.05 * Math.sin(GameTimer.getAbsTime() / 400.0), z - width / 2);
        Colors.bindToGL(marker.color);
        renderMark(width, height);

        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL20.glUseProgram(0);
    }

    protected void renderMark(float width, float height) {
        for (int i = 0; i < 8; ++i) {
            GL11.glPushMatrix();

            boolean rev = i < 4;
            double sx = width * mulArray[i][0], sy = height * mulArray[i][1], sz = width * mulArray[i][2];
            final double len = 0.2 * width;
            GL11.glTranslated(sx, sy, sz);
            GL11.glRotated(rotArray[i], 0, 1, 0);
            GL11.glLineWidth(3f);
            GL11.setLightmapTextureCoords(240f, 240f);
            t.startDrawing(GL11.GL_LINES);
            t.addVertex(0, 0, 0);
            t.addVertex(0, rev ? len : -len, 0);
            t.addVertex(0, 0, 0);
            t.addVertex(len, 0, 0);
            t.addVertex(0, 0, 0);
            t.addVertex(0, 0, len);
            t.draw();

            GL11.glPopMatrix();
        }
    }

}
