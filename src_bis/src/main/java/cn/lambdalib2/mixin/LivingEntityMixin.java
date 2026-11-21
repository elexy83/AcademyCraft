package cn.lambdalib2.mixin;

import cn.lambdalib2.event.forge.ForgeHooks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Forge event hooks of EntityLivingBase:
 * LivingUpdateEvent (start of onUpdate), LivingAttackEvent (start of attackEntityFrom),
 * LivingHurtEvent (start of damageEntity) and LivingDeathEvent (start of onDeath).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void ll2$livingUpdate(CallbackInfo ci) {
        if (ForgeHooks.onLivingUpdate((LivingEntity) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void ll2$livingAttack(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        // Players post the event in their own override (see PlayerEntityMixin), like Forge.
        if ((Object) this instanceof PlayerEntity) return;
        if (!ForgeHooks.onLivingAttack((LivingEntity) (Object) this, source, amount)) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "applyDamage", at = @At("HEAD"), argsOnly = true)
    private float ll2$livingHurt(float amount, DamageSource source) {
        if (((LivingEntity) (Object) this).isInvulnerableTo(source)) return amount;
        float ret = ForgeHooks.onLivingHurt((LivingEntity) (Object) this, source, amount);
        return ret <= 0 ? 0 : ret;
    }

    @Inject(method = "onDeath", at = @At("HEAD"), cancellable = true)
    private void ll2$livingDeath(DamageSource damageSource, CallbackInfo ci) {
        if (ForgeHooks.onLivingDeath((LivingEntity) (Object) this, damageSource)) {
            ci.cancel();
        }
    }
}
