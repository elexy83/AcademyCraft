package cn.academy.mixin.client;

import cn.academy.ability.vanilla.mentalout.client.FrozenPose;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mental Out (not part of the original mod): the idle movements of a frozen mind stopped (FrozenPose). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @Inject(method = "getAnimationProgress", at = @At("HEAD"), cancellable = true)
    private void ac$frozenProgress(LivingEntity entity, float tickDelta, CallbackInfoReturnable<Float> cir) {
        Float held = FrozenPose.animationProgress(entity);
        if (held != null) {
            cir.setReturnValue(held);
        }
    }

}
