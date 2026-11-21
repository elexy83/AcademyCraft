package cn.lambdalib2.mixin.client;

import cn.lambdalib2.util.ControlOverrider;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Implements {@link ControlOverrider}: overridden keys don't reach the vanilla key bindings.
 */
@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {

    @Inject(method = "onKeyPressed", at = @At("HEAD"), cancellable = true)
    private static void ll2$onKeyPressed(InputUtil.Key key, CallbackInfo ci) {
        if (ControlOverrider.isBlocked(key)) {
            ci.cancel();
        }
    }

    @Inject(method = "setKeyPressed", at = @At("HEAD"), cancellable = true)
    private static void ll2$setKeyPressed(InputUtil.Key key, boolean pressed, CallbackInfo ci) {
        // Releasing is always allowed so no binding stays stuck
        if (pressed && ControlOverrider.isBlocked(key)) {
            ci.cancel();
        }
    }
}
