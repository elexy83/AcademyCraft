package cn.academy.client.render.entity;

import cn.academy.Resources;
import cn.academy.entity.EntityMagHook;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.render.obj.ObjLegacyRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;

/* @SideOnly(Side.CLIENT) @RegEntityRender(EntityMagHook.class) */
public class RendererMagHook extends LegacyEntityRender<EntityMagHook> {

    final ObjLegacyRender model = Resources.getModel("maghook"),
            model_open = Resources.getModel("maghook_open");

    final Identifier texture = Resources.getTexture("models/maghook");

    public RendererMagHook(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityMagHook hook, double x, double y, double z, float a,
            float b) {
        ObjLegacyRender realModel = model;
        if (hook.isHit) {
            realModel = model_open;
            hook.preRender();
            x = hook.getX() - renderManager.viewerPosX;
            y = hook.getY() - renderManager.viewerPosY;
            z = hook.getZ() - renderManager.viewerPosZ;
        }

        GL11.glPushMatrix();
        RenderUtils.loadTexture(texture);
        GL11.glTranslated(x, y, z);
        GL11.glRotated(-hook.getYaw() + 90, 0, 1, 0);
        GL11.glRotated(hook.getPitch() - 90, 0, 0, 1);
        double scale = 0.0054;
        GL11.glScaled(scale, scale, scale);
        realModel.renderAll();
        GL11.glPopMatrix();
    }

}
