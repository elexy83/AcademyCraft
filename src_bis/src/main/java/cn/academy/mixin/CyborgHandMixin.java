package cn.academy.mixin;

import cn.academy.cyborg.Micromanipulator;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cyborg parts (CYBORG.md): the bare hand of a Micromanipulator digs like an iron tool. */
@Mixin(PlayerEntity.class)
public abstract class CyborgHandMixin {

    @ModifyVariable(method = "getBlockBreakingSpeed", at = @At(value = "STORE", ordinal = 0), ordinal = 0)
    private float ac$micromanipulatorSpeed(float speed, BlockState state) {
        return Micromanipulator.speed((PlayerEntity) (Object) this, state, speed);
    }

    @Inject(method = "canHarvest", at = @At("RETURN"), cancellable = true)
    private void ac$micromanipulatorHarvest(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && Micromanipulator.digs((PlayerEntity) (Object) this, state)) {
            cir.setReturnValue(true);
        }
    }

}
