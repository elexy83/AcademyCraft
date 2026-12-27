package cn.academy.mixin.client;

import cn.academy.client.render.util.VanillaHandRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the hand's base matrix of GameRenderer#renderHand (the inverse camera rotation) for VanillaHandRenderer. Liquid
 * Shadow (not part of the original mod): the view shaken by the blow of the player's own Liquid Hammer. Mental Out (not
 * part of the original mod): Exterior's negative over the hand too (ExteriorNegative).
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "tiltViewWhenHurt", at = @At("TAIL"))
    private void ac$hammerShake(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        cn.academy.ability.vanilla.liquidshadow.client.LSClient.applyShake(matrices);
    }

    @Inject(method = "renderHand", at = @At("HEAD"))
    private void ac$handBase(Camera camera, float tickDelta, Matrix4f matrix4f, CallbackInfo ci) {
        VanillaHandRenderer.handBase = matrix4f.invert(new Matrix4f());
    }

    @Inject(method = "renderWorld", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/render/GameRenderer;renderHand(Lnet/minecraft/client/render/Camera;FLorg/joml/Matrix4f;)V"))
    private void ac$exteriorHand(RenderTickCounter tickCounter, CallbackInfo ci) {
        cn.academy.ability.vanilla.mentalout.client.ExteriorNegative.hand();
    }

}
