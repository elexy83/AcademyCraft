package cn.academy.mixin.client;

import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.client.CyborgFx;
import cn.academy.cyborg.client.CyborgHands;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cyborg parts (not part of the original mod, see CYBORG.md): those on the arms of the first person; a player hidden by his
 * chameleon skin isn't drawn at all, his armor and what he holds included. Liquid Shadow (not part of the original mod
 * either): the body thrown up round the hands by the blow of Liquid Hammer; the hat layer hidden under the helmet of
 * Liquid Armor, which fits the head (LiquidArmorRender#hidesHat).
 */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {

    @Inject(method = "setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V",
            at = @At("TAIL"))
    private void ac$hammerLift(AbstractClientPlayerEntity player, MatrixStack matrices, float animationProgress, float bodyYaw,
                               float tickDelta, float scale, CallbackInfo ci) {
        cn.academy.ability.vanilla.liquidshadow.client.LSClient.hammerLift(player, matrices);
    }

    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void ac$liquidHelmet(AbstractClientPlayerEntity player, CallbackInfo ci) {
        if (cn.academy.ability.vanilla.liquidshadow.client.LiquidArmorRender.hidesHat(player.getEquippedStack(EquipmentSlot.HEAD))) {
            ((PlayerEntityRenderer) (Object) this).getModel().hat.visible = false;
        }
    }

    @Inject(method = "renderArm", at = @At("HEAD"))
    private void ac$beforeArm(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player,
                              ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        CyborgHands.beforeArm();
    }

    @Inject(method = "renderArm", at = @At("TAIL"))
    private void ac$afterArm(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player,
                             ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        CyborgHands.afterArm(matrices, vertexConsumers, light, player, ((PlayerEntityRenderer) (Object) this).getModel(), arm);
    }

    @Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at = @At("HEAD"), cancellable = true)
    private void ac$hidden(AbstractClientPlayerEntity player, float yaw, float tickDelta, MatrixStack matrices,
                           VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        CyborgData data = CyborgData.find(player);
        if (data != null && data.hidden && player != MinecraftClient.getInstance().player && !CyborgFx.hears(player)) {
            ci.cancel();
        }
    }

}
