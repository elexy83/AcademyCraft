package cn.academy.cyborg.client;

import cn.academy.client.render.util.SmoothTexture;
import cn.academy.cyborg.CyborgData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;

/** The cyborg parts on the bodies of the players (client only, see CyborgPartsRender). */
public class CyborgPartsFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {

    /** (Made again each time the resources are loaded.) */
    public CyborgPartsFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
        SmoothTexture.register(CyborgPartsRender.TEXTURE, CyborgArmRender.TEXTURE);
    }

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p, float limbAngle,
                       float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        CyborgData d = CyborgData.find(p);
        if (d == null || !d.any() && d.frozen == 0 || p.isInvisible() || p.isSpectator()) {
            return;
        }
        boolean near = MinecraftClient.getInstance().getEntityRenderDispatcher().getSquaredDistanceToCamera(p) < 24 * 24;
        CyborgPartsRender.onBody(ms, vcp, light, getContextModel(), p, d, tickDelta, CyborgPartsRender.slim(p), near);
    }

}
