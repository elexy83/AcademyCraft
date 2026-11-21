package cn.academy.mixin.client;

import cn.academy.client.render.util.VanillaHandRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * RenderHandEvent of 1.12 for VanillaHandRenderer: a hand renderer override replaces the first person render.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {

    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
        at = @At("HEAD"), cancellable = true)
    private void ac$renderHand(float tickDelta, MatrixStack matrices, VertexConsumerProvider.Immediate vertexConsumers,
                               ClientPlayerEntity player, int light, CallbackInfo ci) {
        if (VanillaHandRenderer.onRenderHand(tickDelta, vertexConsumers, player, light)) {
            ci.cancel();
        }
    }

}
