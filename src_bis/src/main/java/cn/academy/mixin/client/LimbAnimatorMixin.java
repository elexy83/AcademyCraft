package cn.academy.mixin.client;

import cn.academy.ability.vanilla.mentalout.client.FrozenPose;
import net.minecraft.entity.LimbAnimator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mental Out (not part of the original mod): the walk of a frozen mind held in the middle of its step (FrozenPose; the
 * client's entities only, it is never held on the server).
 */
@Mixin(LimbAnimator.class)
public abstract class LimbAnimatorMixin implements FrozenPose.Limbs {

    @Shadow private float speed;
    @Shadow private float pos;

    @Unique private boolean ac$held;
    @Unique private float ac$speed, ac$pos;

    @Override
    public void ac$hold(boolean hold) {
        if (hold && !ac$held) {
            ac$speed = speed;
            ac$pos = pos;
        }
        ac$held = hold;
    }

    @Inject(method = "updateLimbs", at = @At("HEAD"), cancellable = true)
    private void ac$heldStep(float limbSpeed, float multiplier, CallbackInfo ci) {
        if (ac$held) {
            ci.cancel();
        }
    }

    @Inject(method = "getSpeed(F)F", at = @At("HEAD"), cancellable = true)
    private void ac$heldSpeed(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (ac$held) {
            cir.setReturnValue(ac$speed);
        }
    }

    @Inject(method = "getPos(F)F", at = @At("HEAD"), cancellable = true)
    private void ac$heldPos(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (ac$held) {
            cir.setReturnValue(ac$pos);
        }
    }

}
