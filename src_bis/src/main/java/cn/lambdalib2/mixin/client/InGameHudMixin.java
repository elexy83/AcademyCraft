package cn.lambdalib2.mixin.client;

import cn.lambdalib2.event.forge.RenderGameOverlayEvent;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge's RenderGameOverlayEvent.Pre / Post(CROSSHAIRS) of 1.12 (GuiIngameForge#renderCrosshairs).
 */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void ll2$crosshairsPre(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (RenderGameOverlayEvent.post(context, tickCounter, RenderGameOverlayEvent.ElementType.CROSSHAIRS, true)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderCrosshair", at = @At("RETURN"))
    private void ll2$crosshairsPost(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        RenderGameOverlayEvent.post(context, tickCounter, RenderGameOverlayEvent.ElementType.CROSSHAIRS, false);
    }

}
