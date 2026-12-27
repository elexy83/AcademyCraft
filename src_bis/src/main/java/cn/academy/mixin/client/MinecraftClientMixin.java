package cn.academy.mixin.client;

import cn.academy.cyborg.client.CyborgFx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cyborg parts (not part of the original mod, see CYBORG.md): the outlines of those that an Echo Filter hears. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    @Inject(method = "hasOutline", at = @At("RETURN"), cancellable = true)
    private void ac$echo(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && CyborgFx.hears(entity)) {
            cir.setReturnValue(true);
        }
    }

}
