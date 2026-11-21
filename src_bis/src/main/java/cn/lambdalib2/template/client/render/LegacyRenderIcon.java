package cn.lambdalib2.template.client.render;

import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.Tessellator;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.ViewOptimize;
import cn.lambdalib2.util.ViewOptimize.IAssociatePlayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * LambdaLib2's RenderIcon as it was (doRender(entity, x, y, z, ...) drawing a camera facing icon), on
 * {@link LegacyEntityRender}, for the renderers that extended it and called its doRender (client only).
 */
public class LegacyRenderIcon<T extends Entity> extends LegacyEntityRender<T> {

    protected Identifier icon;
    protected float size = 0.5F;
    protected boolean hasLight = false;
    public final Color color = Colors.white();
    protected float minTolerateAlpha = 0.0F; //The minium filter value of alpha test. Used in transparent texture adjustments.

    public LegacyRenderIcon(EntityRendererFactory.Context manager, Identifier ic) {
        super(manager);
        icon = ic;
    }

    public LegacyRenderIcon<T> setSize(float s) {
        size = s;
        return this;
    }

    public LegacyRenderIcon<T> setHasLight(boolean b) {
        hasLight = b;
        return this;
    }

    @Override
    public void doRender(T par1Entity, double par2, double par4, double par6, float par8, float par9) {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_RESCALE_NORMAL);
        GL11.glDisable(GL11.GL_CULL_FACE);
        if(!hasLight)
            GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glAlphaFunc(GL11.GL_GREATER, minTolerateAlpha);
        GL11.glPushMatrix(); {
            GL11.glTranslatef((float) par2, (float) par4, (float) par6);
            GL11.glScalef(size, size, size);
            postTranslate(par1Entity);
            if(icon != null) RenderUtils.loadTexture(icon);

            Tessellator t = Tessellator.instance;
            this.func_77026_a(par1Entity, t);

        } GL11.glPopMatrix();
        GL11.glDisable(GL11.GL_RESCALE_NORMAL);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_CULL_FACE);
    }

    protected void postTranslate(Entity ent) {}

    protected void firstTranslate(Entity ent) {}

    private void func_77026_a(Entity e, Tessellator tessllator) {
        float f4 = 1.0F;
        float f5 = 0.5F;
        float f6 = 0.25F;
        GL11.glRotatef(180F - renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(-renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        if(!hasLight)
            GL11.setLightmapTextureCoords(240f, 240f);
        firstTranslate(e);
        Colors.bindToGL(color);
        tessllator.startDrawingQuads();

        if(e instanceof IAssociatePlayer) {
            ViewOptimize.fix((IAssociatePlayer) e);
        }
        tessllator.addVertexWithUV(0.0F - f5, 0.0F - f6, 0.0D, 0, 1);
        tessllator.addVertexWithUV(f4 - f5, 0.0F - f6, 0.0D, 1, 1);
        tessllator.addVertexWithUV(f4 - f5, f4 - f6, 0.0D, 1, 0);
        tessllator.addVertexWithUV(0.0F - f5, f4 - f6, 0.0D, 0, 0);

        tessllator.draw();
    }

    @Override
    protected Identifier getEntityTexture(T entity) {
        return icon;
    }

}
