package cn.lambdalib2.mixin.client;

import cn.lambdalib2.input.MouseHelper;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft#mouseHelper of 1.12 ({@link MouseHelper#current}): when set, it receives the mouse movement that turns the
 * player, and the player turns by the helper's delta instead. Also posts Forge's MouseInputEvent.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {

    @Shadow
    private double cursorDeltaX;

    @Shadow
    private double cursorDeltaY;

    /** Forge's InputEvent.MouseInputEvent of 1.12 (see InputEvent). */
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void ll2$mouseInput(long window, int button, int action, int mods, CallbackInfo ci) {
        if (window == net.minecraft.client.MinecraftClient.getInstance().getWindow().getHandle()) {
            cn.lambdalib2.event.MinecraftForge.EVENT_BUS.post(
                    new cn.lambdalib2.event.forge.InputEvent.MouseInputEvent(button,
                            action == org.lwjgl.glfw.GLFW.GLFW_PRESS));
        }
    }

    /**
     * The wheel events of LWJGL2's Mouse (button -1, getEventDWheel 120 per notch), which Forge posted as
     * MouseInputEvent too. GLFW gives 1 per notch.
     */
    @Inject(method = "onMouseScroll", at = @At("HEAD"))
    private void ll2$mouseScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (window == net.minecraft.client.MinecraftClient.getInstance().getWindow().getHandle()) {
            int dwheel = (int) Math.round(vertical * 120);
            if (dwheel != 0) {
                cn.lambdalib2.event.MinecraftForge.EVENT_BUS.post(
                        new cn.lambdalib2.event.forge.InputEvent.MouseInputEvent(-1, false, dwheel));
            }
        }
    }

    @Inject(method = "updateMouse", at = @At("HEAD"))
    private void ll2$mouseHelper(double timeDelta, CallbackInfo ci) {
        MouseHelper helper = MouseHelper.current;
        if (helper != null) {
            // GLFW: Y down; LWJGL2: Y up
            helper.mouseXYChange((int) Math.round(cursorDeltaX), (int) Math.round(-cursorDeltaY));
            cursorDeltaX = helper.deltaX;
            cursorDeltaY = -helper.deltaY;
        }
    }

}
