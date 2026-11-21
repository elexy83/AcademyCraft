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
 * Forge event hooks of EntityPlayer: PlayerTickEvent (START/END of onUpdate), LivingAttackEvent (start of
 * attackEntityFrom) and LivingHurtEvent (start of damageEntity, which EntityPlayer overrides).
 */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void ll2$preTick(CallbackInfo ci) {
        ForgeHooks.onPlayerPreTick((PlayerEntity) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void ll2$postTick(CallbackInfo ci) {
        ForgeHooks.onPlayerPostTick((PlayerEntity) (Object) this);
    }

    @Inject(method = "wakeUp(ZZ)V", at = @At("HEAD"))
    private void ll2$wakeUp(boolean skipSleepTimer, boolean updateSleepingPlayers, CallbackInfo ci) {
        cn.lambdalib2.event.MinecraftForge.EVENT_BUS.post(new cn.lambdalib2.event.forge.PlayerWakeUpEvent(
                (PlayerEntity) (Object) this, skipSleepTimer, updateSleepingPlayers, true));
    }

    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void ll2$playerAttack(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!ForgeHooks.onLivingAttack((LivingEntity) (Object) this, source, amount)) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "applyDamage", at = @At("HEAD"), argsOnly = true)
    private float ll2$playerHurt(float amount, DamageSource source) {
        if (((PlayerEntity) (Object) this).isInvulnerableTo(source)) return amount;
        float ret = ForgeHooks.onLivingHurt((LivingEntity) (Object) this, source, amount);
        return ret <= 0 ? 0 : ret;
    }
}
