package cn.academy.client;

import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class ACHud {

    private static final Identifier TEX_CP_BACK = Identifier.of("academy", "textures/guis/cpbar/back_normal.png");
    private static final Identifier TEX_CP_FILL = Identifier.of("academy", "textures/guis/cpbar/cp.png");

    public static void register() {
        HudRenderCallback.EVENT.register((context, tickDelta) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.options.hudHidden) return;

            AbilityData aData = AbilityData.get(client.player);
            CPData cpData = CPData.get(client.player);

            if (!aData.hasCategory() || !cpData.isActivated()) return;

            renderCPBar(context, client, cpData, aData);
        });
    }

    private static void renderCPBar(DrawContext context, MinecraftClient client, CPData cpData, AbilityData aData) {
        int width = context.getScaledWindowWidth();
        int x = width - 200;
        int y = 10;

        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();

        // Draw CP Bar background
        context.drawTexture(TEX_CP_BACK, x, y, 0, 0, 180, 30, 256, 256);

        // Draw CP Fill
        float ratio = cpData.getCP() / cpData.getMaxCP();
        int fillWidth = (int) (160 * ratio);
        context.drawTexture(TEX_CP_FILL, x + 10, y + 5, 0, 0, fillWidth, 20, 256, 256);

        // Draw text
        String cpText = String.format("%.0f / %.0f", cpData.getCP(), cpData.getMaxCP());
        context.drawText(client.textRenderer, cpText, x + 20, y + 35, 0x00D6E8, false);
        context.drawText(client.textRenderer, aData.getCategory().getName().toUpperCase(), x + 20, y + 45, 0xFFFFFF, false);
    }
}
