package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.Resources;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.LegacyMesh;
import cn.lambdalib2.render.legacy.LegacyMeshUtils;
import cn.lambdalib2.render.legacy.RenderStage;
import cn.lambdalib2.render.legacy.SimpleMaterial;
import cn.lambdalib2.render.legacy.Tessellator;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;

/** Client only. */
public class HandlerRender extends LegacyEntityRender<HandlerEntity> {

    final Identifier texture = Resources.getTexture("effects/mineview");
    final LegacyMesh mesh = LegacyMeshUtils.createBoxWithUV(null, .05, .05, .05, .9, .9, .9);
    final SimpleMaterial material = new SimpleMaterial(texture).setIgnoreLight();

    final Color[] colors = { //alpha will be reset each time rendering
        new Color(115, 200, 227, 0), //default color
        new Color(161, 181, 188, 0), //harvest level 0-3
        new Color(87, 231, 248, 0),
        new Color(97, 204, 94, 0),
        new Color(235, 109, 84, 0)
    };

    public HandlerRender(EntityRendererFactory.Context m) {
        super(m);
    }

    @Override
    public void doRender(HandlerEntity entity, double var2, double var3, double var4, float var5, float var6) {

        Tessellator t = Tessellator.instance;
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);

        RenderUtils.loadTexture(texture);

        material.onRenderStage(RenderStage.BEFORE_TESSELLATE);

        t.startDrawing(GL11.GL_TRIANGLES);
        for (MineElem me : entity.aliveSims) {
            t.setTranslation(
                me.x - renderManager.viewerPosX,
                me.y - renderManager.viewerPosY,
                me.z - renderManager.viewerPosZ
            );
            drawSingle(me, calcAlpha(entity.getX() - me.x, entity.getY() - me.y, entity.getZ() - me.z, entity.range));
        }
        t.draw();

        GL11.glEnable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_LIGHTING);
    }

    private int calcAlpha(double x, double y, double z, double range) {
        double jdg = 1 - MathUtils.length(x, y, z) / range * 2.2;
        return Colors.f2i(0.3f + (float) (jdg * 0.7));
    }

    private void drawSingle(MineElem me, int alpha) {
        Color color = colors[Math.min(colors.length - 1, me.level)];
        color.setAlpha(alpha);
        Colors.bindToGL(color);
        mesh.redrawWithinBatch(material);
    }

    @Override
    protected Identifier getEntityTexture(HandlerEntity ent) {
        return null;
    }
}
