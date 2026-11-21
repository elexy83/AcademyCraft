package cn.lambdalib2.mixin.client;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.InputEvent;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge's InputEvent.KeyInputEvent of 1.12 (see {@link InputEvent}).
 */
@Mixin(Keyboard.class)
public abstract class KeyboardMixin {

    @Inject(method = "onKey", at = @At("HEAD"))
    private void ll2$keyInput(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (window == MinecraftClient.getInstance().getWindow().getHandle()) {
            MinecraftForge.EVENT_BUS.post(new InputEvent.KeyInputEvent(key, (char) 0, action != GLFW.GLFW_RELEASE));
        }
    }

    @Inject(method = "onChar", at = @At("HEAD"))
    private void ll2$charInput(long window, int codePoint, int modifiers, CallbackInfo ci) {
        if (window == MinecraftClient.getInstance().getWindow().getHandle() && Character.isBmpCodePoint(codePoint)) {
            MinecraftForge.EVENT_BUS.post(new InputEvent.KeyInputEvent(0, (char) codePoint, true));
        }
    }

}
