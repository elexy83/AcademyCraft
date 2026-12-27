package cn.academy.mixin;

import cn.academy.cyborg.CyborgEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cyborg parts (CYBORG.md): the cryogenic heart of a player about to die, after the totems. */
@Mixin(LivingEntity.class)
public abstract class CyborgHeartMixin {

    @Inject(method = "tryUseTotem", at = @At("RETURN"), cancellable = true)
    private void ac$cryogenicHeart(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && CyborgEffects.saveFromDeath((LivingEntity) (Object) this, source)) {
            cir.setReturnValue(true);
        }
    }

}
