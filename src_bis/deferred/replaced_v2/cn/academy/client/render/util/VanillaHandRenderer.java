package cn.academy.client.render.util;

import cn.academy.datapart.HandRenderOverrideData;
import cn.lambdalib2.util.ReflectionUtils;
import cn.lambdalib2.vis.CompTransform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraftforge.client.event.RenderHandEvent;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.render.legacy.GL11;
import org.lwjgl.util.glu.Project;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class VanillaHandRenderer {
    private static Field _fFarPlaneDistance = ReflectionUtils.getObfField(EntityRenderer.class, "farPlaneDistance", "field_78530_s");
    private static Method _mGetFOVModifier = ReflectionUtils.getObfMethod(EntityRenderer.class, "getFOVModifier", "func_78481_a",
        java.lang.Float.TYPE, java.lang.Boolean.TYPE);
    private static Method _mViewBobbing = ReflectionUtils.getObfMethod(EntityRenderer.class, "applyBobbing", "func_78475_f",
        java.lang.Float.TYPE);

    public static void renderHand(float partialTicks) {
        renderHand(partialTicks, CompTransform.identity);
    }

    public static void renderHand(float partialTicks, CompTransform transform) {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            EntityRenderer renderer = mc.entityRenderer;

            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glLoadIdentity();

            GL11.glEnable(GL11.GL_BLEND);

            Project.gluPerspective(
                (float) _mGetFOVModifier.invoke(renderer, partialTicks, false),
                (float) mc.displayWidth / mc.displayHeight, 0.05F,
                (float) _fFarPlaneDistance.get(renderer) * 2.0F);

            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glLoadIdentity();

            transform.doTransform();

            if (mc.gameSettings.viewBobbing) {
                _mViewBobbing.invoke(renderer, partialTicks); // setupViewBobbing(partialTicks)
            }

            renderer.itemRenderer.renderItemInFirstPerson(partialTicks);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    public enum EventHandler {
        /* @RegEventHandler */
        instance;

                @SubscribeEvent
        public void onRenderHand(RenderHandEvent ev) {
            PlayerEntity player = MinecraftClient.getInstance().player;
            HandRenderOverrideData data = HandRenderOverrideData.get(player);
            MinecraftClient mc = MinecraftClient.getInstance();

            if (data.isRendererPresent()) {
                ev.setCanceled(true);

                if (mc.gameSettings.thirdPersonView == 0 &&
                    !mc.player.isPlayerSleeping() &&
                    !mc.gameSettings.hideGUI) {
                    mc.entityRenderer.enableLightmap();
                    data.getRenderer().renderHand(ev.getPartialTicks());
                    mc.entityRenderer.disableLightmap();
                }
            }
        }
    }

}
