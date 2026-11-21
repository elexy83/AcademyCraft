package cn.lambdalib2.template.client.render;

import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.Tessellator;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.ViewOptimize;
import cn.lambdalib2.util.ViewOptimize.IAssociatePlayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * Port of LambdaLib2 RenderIcon (client only): renders a billboard icon at the entity.
 * The (x, y, z) translation of 1.12 is already in the MatrixStack.
 */
public class RenderIcon<T extends Entity> extends EntityRenderer<T> {

    protected Identifier icon;
    protected float size = 0.5F;
    protected boolean hasLight = false;
    public final Color color = Colors.white();
    protected float minTolerateAlpha = 0.0F; //The minium filter value of alpha test.

    public RenderIcon(EntityRendererFactory.Context manager, Identifier ic) {
        super(manager);
        icon = ic;
    }

    public RenderIcon setSize(float s) {
        size = s;
        return this;
    }

    public RenderIcon setHasLight(boolean b) {
        hasLight = b;
        return this;
    }

    @Override
    public void render(T par1Entity, float yaw, float par9, MatrixStack matrices, VertexConsumerProvider vcp, int light) {
        GL11.pushContext(matrices);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glPushMatrix();
        {
            GL11.glScalef(size, size, size);
            postTranslate(par1Entity);
            if (icon != null) RenderUtils.loadTexture(icon);

            Tessellator t = Tessellator.instance;
            this.func_77026_a(par1Entity, t);

        }
        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.popContext();
    }

    protected void postTranslate(Entity ent) {}

    protected void firstTranslate(Entity ent) {}

    private void func_77026_a(Entity e, Tessellator tessllator) {
        float f4 = 1.0F;
        float f5 = 0.5F;
        float f6 = 0.25F;
        GL11.glRotatef(180F - this.dispatcher.camera.getYaw(), 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(-this.dispatcher.camera.getPitch(), 1.0F, 0.0F, 0.0F);
        firstTranslate(e);
        Colors.bindToGL(color);
        tessllator.startDrawingQuads();
        if (e instanceof IAssociatePlayer) {
            ViewOptimize.fix((IAssociatePlayer) e);
        }
        tessllator.addVertexWithUV(0.0F - f5, 0.0F - f6, 0.0D, 0, 1);
        tessllator.addVertexWithUV(f4 - f5, 0.0F - f6, 0.0D, 1, 1);
        tessllator.addVertexWithUV(f4 - f5, f4 - f6, 0.0D, 1, 0);
        tessllator.addVertexWithUV(0.0F - f5, f4 - f6, 0.0D, 0, 0);
        tessllator.draw();
    }

    @Override
    public Identifier getTexture(Entity entity) {
        return icon;
    }
}
