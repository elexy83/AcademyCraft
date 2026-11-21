package cn.academy.mixin.client;

import cn.academy.client.render.util.VanillaHandRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the hand's base matrix of GameRenderer#renderHand (the inverse camera rotation) for VanillaHandRenderer.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "renderHand", at = @At("HEAD"))
    private void ac$handBase(Camera camera, float tickDelta, Matrix4f matrix4f, CallbackInfo ci) {
        VanillaHandRenderer.handBase = matrix4f.invert(new Matrix4f());
    }

}
