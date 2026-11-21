package cn.academy.mixin;

import cn.academy.ability.vanilla.mentalout.ai.IMindControlled;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import cn.academy.ability.vanilla.mentalout.ai.MindState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mental Out hooks on every mob (not part of the original mod): its mind state, the target filter (memory wipe,
 * forced targets, controlled mobs), the frozen AI, and the saving of the mind control.
 */
@Mixin(MobEntity.class)
public abstract class MobEntityMixin implements IMindControlled {

    @Unique
    private MindState ac$mindState;

    @Override
    public MindState ac$getMindState() {
        return ac$mindState;
    }

    @Override
    public MindState ac$getOrCreateMindState() {
        if (ac$mindState == null) {
            ac$mindState = new MindState();
        }
        return ac$mindState;
    }

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void ac$filterTarget(@Nullable LivingEntity target, CallbackInfo ci) {
        if (ac$mindState != null) {
            MobEntity self = (MobEntity) (Object) this;
            if (!MindControl.allowTarget(self, target)) {
                ci.cancel();
            } else {
                MindControl.afterTargetAllowed(self, target);
            }
        }
    }

    @Inject(method = "tickNewAi", at = @At("HEAD"), cancellable = true)
    private void ac$frozenAi(CallbackInfo ci) {
        if (ac$mindState != null) {
            MobEntity self = (MobEntity) (Object) this;
            if (ac$mindState.isFrozen(self.getWorld().getTime())) {
                MindControl.holdFrozen(self);
                ci.cancel();
            }
        }
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void ac$writeMind(NbtCompound nbt, CallbackInfo ci) {
        if (ac$mindState != null) {
            MindControl.writeNbt((MobEntity) (Object) this, nbt);
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void ac$readMind(NbtCompound nbt, CallbackInfo ci) {
        MindControl.readNbt((MobEntity) (Object) this, nbt);
    }

}
