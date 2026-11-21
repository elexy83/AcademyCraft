package cn.academy.mixin.client;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * EntityRenderer#applyBobbing of 1.12 (used by VanillaHandRenderer).
 */
@Mixin(GameRenderer.class)
public interface GameRendererInvoker {

    @Invoker("bobView")
    void ac$bobView(MatrixStack matrices, float tickDelta);

}
