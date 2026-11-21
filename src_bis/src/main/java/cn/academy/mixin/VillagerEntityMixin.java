package cn.academy.mixin;

import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mental Out: the discount of Affection Implant, applied with the vanilla ones when a player starts trading. */
@Mixin(VillagerEntity.class)
public abstract class VillagerEntityMixin {

    @Inject(method = "prepareOffersFor", at = @At("TAIL"))
    private void ac$mentalOutDiscount(PlayerEntity player, CallbackInfo ci) {
        MindControl.applyDiscount((VillagerEntity) (Object) this, player);
    }

}
