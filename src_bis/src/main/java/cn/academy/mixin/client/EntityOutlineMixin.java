package cn.academy.mixin.client;

import cn.academy.cyborg.client.CyborgFx;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cyborg parts (not part of the original mod, see CYBORG.md): the color of the outlines of an Echo Filter. */
@Mixin(Entity.class)
public abstract class EntityOutlineMixin {

    @Inject(method = "getTeamColorValue", at = @At("RETURN"), cancellable = true)
    private void ac$echoColor(CallbackInfoReturnable<Integer> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity.getWorld().isClient && !entity.isGlowing() && CyborgFx.hears(entity)) {
            cir.setReturnValue(CyborgFx.outlineColor());
        }
    }

}
