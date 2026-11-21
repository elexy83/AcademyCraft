package cn.academy.client.render.util;

import cn.academy.datapart.HandRenderOverrideData;
import cn.academy.mixin.client.GameRendererInvoker;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.vis.CompTransform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

/**
 * Port of VanillaHandRenderer (client only).
 * <p>
 * 1.12's RenderHandEvent is HeldItemRendererMixin, at the start of HeldItemRenderer#renderItem (called by
 * GameRenderer#renderHand once it has checked the first person view, sleeping, hidden HUD and spectator mode, and
 * enabled the lightmap). When a renderer is present, it replaces the call: renderHand starts again from the hand's
 * base matrix (glLoadIdentity: GameRenderer#renderHand's inverse camera rotation, without the hurt tilt and the
 * bobbing it applied), applies the transform, then the view bobbing, and makes the vanilla call. The projection is
 * the hand's perspective that GameRenderer#renderHand loaded (the one the original rebuilt).
 */
public class VanillaHandRenderer {

    /** GameRenderer#renderHand's base matrix of the hand (set by GameRendererMixin). */
    public static Matrix4f handBase = new Matrix4f();

    // The vanilla render call being replaced
    private static VertexConsumerProvider.Immediate curConsumers;
    private static ClientPlayerEntity curPlayer;
    private static int curLight;
    private static boolean rendering;

    public static void renderHand(float partialTicks) {
        renderHand(partialTicks, CompTransform.identity);
    }

    public static void renderHand(float partialTicks, CompTransform transform) {
        if (curConsumers == null) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();

        GL11.glEnable(GL11.GL_BLEND);

        MatrixStack matrices = new MatrixStack();
        matrices.peek().getPositionMatrix().set(handBase);

        GL11.pushContext(matrices);
        try {
            transform.doTransform();
        } finally {
            GL11.popContext();
        }

        if (mc.options.getBobView().getValue()) {
            ((GameRendererInvoker) mc.gameRenderer).ac$bobView(matrices, partialTicks); // setupViewBobbing(partialTicks)
        }

        rendering = true;
        try {
            mc.getEntityRenderDispatcher().getHeldItemRenderer()
                .renderItem(partialTicks, matrices, curConsumers, curPlayer, curLight);
        } finally {
            rendering = false;
        }
    }

    /**
     * EventHandler#onRenderHand of the original.
     * @return whether the vanilla hand render is replaced
     */
    public static boolean onRenderHand(float partialTicks, VertexConsumerProvider.Immediate vertexConsumers,
                                       ClientPlayerEntity player, int light) {
        if (rendering) {
            return false;
        }
        HandRenderOverrideData data = HandRenderOverrideData.get(player);

        if (data.isRendererPresent()) {
            curConsumers = vertexConsumers;
            curPlayer = player;
            curLight = light;
            try {
                data.getRenderer().renderHand(partialTicks);
            } finally {
                curConsumers = null;
                curPlayer = null;
            }
            return true;
        }
        return false;
    }

}
