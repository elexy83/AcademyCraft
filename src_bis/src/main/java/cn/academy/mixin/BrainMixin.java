package cn.academy.mixin;

import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.Brain;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mental Out: the brain of a mind controlled mob (villager, piglin, axolotl...) is suspended, the control goals drive
 * it instead.
 */
@Mixin(Brain.class)
public abstract class BrainMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void ac$suspendControlled(ServerWorld world, LivingEntity entity, CallbackInfo ci) {
        if (MindControl.isBrainSuspended(entity)) {
            ci.cancel();
        }
    }

}
