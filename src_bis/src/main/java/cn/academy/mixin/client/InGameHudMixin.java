package cn.academy.mixin.client;

import cn.academy.ability.vanilla.mentalout.client.MOIncantationHUD;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mental Out (not part of the original mod): the star of an incantation drawn round the crosshair, under it (9B: the
 * crosshair's inverted colours stay over the star).
 */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Inject(method = "renderCrosshair", at = @At("HEAD"))
    private void ac$incantationStar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        MOIncantationHUD.draw(context, tickCounter.getTickDelta(true));
    }

}
