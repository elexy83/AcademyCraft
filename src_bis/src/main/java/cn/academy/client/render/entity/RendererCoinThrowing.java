package cn.academy.client.render.entity;

import cn.academy.Resources;
import cn.academy.entity.EntityCoinThrowing;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

/**
 *
 * @author KSkun
 */
public class RendererCoinThrowing extends LegacyEntityRender<EntityCoinThrowing> {

    public RendererCoinThrowing(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityCoinThrowing var1, double x, double y, double z,
            float var8, float var9) {
        EntityCoinThrowing etc = var1;
        PlayerEntity player = etc.player;
        boolean fp = player == MinecraftClient.getInstance().player
                && MinecraftClient.getInstance().options.getPerspective() == Perspective.FIRST_PERSON;

        double dt = (GameTimer.getTime() * 1000) % 150;

        if(etc.player == null)
            return;
        //If syncedSingle and in client computer, do not render
        if(etc.isSync && player == MinecraftClient.getInstance().player)
            return;
        if(etc.getY() < player.getY())
            return;
        GL11.glPushMatrix(); {
            //x = player.posX - RenderManager.renderPosX;
            //y = etc.posY - RenderManager.renderPosY;
            //z = player.posZ - RenderManager.renderPosZ;
            if(player == MinecraftClient.getInstance().player) {
                x = z = 0;
            }

            GL11.glTranslated(x, y, z);
            if(fp) {
                GL11.glRotated(player.getYaw(), 0, -1, 0);
            } else GL11.glRotated(player.bodyYaw, 0, -1, 0);
            GL11.glTranslated(-0.63, 1, 0.30);
            float scale = 0.3F;
            GL11.glScalef(scale, scale, scale);
            GL11.glTranslated(0.5, 0.5, 0);
            GL11.glRotated((dt * 360.0 / 300.0), etc.axis.x, etc.axis.y, etc.axis.z);
            GL11.glTranslated(-0.5, -0.5, 0);
            RenderUtils.drawEquippedItem(0.0625, Resources.TEX_COIN_FRONT, Resources.TEX_COIN_BACK);
        } GL11.glPopMatrix();
    }

    @Override
    protected Identifier getEntityTexture(EntityCoinThrowing var1) {
        return null;
    }

}
