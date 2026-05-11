package cn.academy.screen;

import cn.academy.AcademyCraft;
import cn.academy.terminal.App;
import cn.academy.terminal.TerminalData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Modern implementation of the AcademyCraft Terminal UI (Smartphone).
 * Ported from LambdaLib2 CGui TerminalUI.
 */
@Environment(EnvType.CLIENT)
public class TerminalScreen extends Screen {

    private static final Identifier BACKGROUND = AcademyCraft.id("textures/guis/data_terminal/app_back.png");
    private static final Identifier BACKGROUND_HIGHLIGHT = AcademyCraft.id("textures/guis/data_terminal/app_back_highlight.png");

    private TerminalData data;
    private List<App> apps;

    private int scroll = 0;
    private int selectedIndex = -1;

    public TerminalScreen() {
        super(Text.translatable("ac.terminal.name"));
        if (MinecraftClient.getInstance().player != null) {
            this.data = TerminalData.get(MinecraftClient.getInstance().player);
            this.apps = data.getInstalledApps();
        }
    }

    @Override
    protected void init() {
        super.init();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        if (data == null || apps == null) return;

        // Draw Apps (Grid of 3x3 per page)
        int cols = 3;
        int rows = 3;
        int appWidth = 50;
        int appHeight = 60;
        int spacing = 20;

        int startX = (width - (cols * appWidth + (cols - 1) * spacing)) / 2;
        int startY = (height - (rows * appHeight + (rows - 1) * spacing)) / 2;

        int startIndex = scroll * cols;
        selectedIndex = -1;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);

        for (int i = 0; i < cols * rows; i++) {
            int appIndex = startIndex + i;
            if (appIndex >= apps.size()) break;

            App app = apps.get(appIndex);

            int col = i % cols;
            int row = i / cols;

            int x = startX + col * (appWidth + spacing);
            int y = startY + row * (appHeight + spacing);

            boolean isHovered = mouseX >= x && mouseX <= x + appWidth && mouseY >= y && mouseY <= y + appHeight;
            if (isHovered) {
                selectedIndex = appIndex;
            }

            Identifier bgTex = isHovered ? BACKGROUND_HIGHLIGHT : BACKGROUND;
            
            RenderSystem.setShaderColor(1f, 1f, 1f, isHovered ? 1f : 0.7f);
            // In a real port we'd use a 9-slice or proper drawing for the background.
            // For now just draw the icon and text to prove the vertical slice works.
            
            // Draw App Icon
            RenderSystem.setShaderTexture(0, app.getIcon());
            context.drawTexture(app.getIcon(), x + 9, y + 5, 0, 0, 32, 32, 32, 32);

            // Draw App Name
            String name = app.getDisplayName().getString();
            int textWidth = textRenderer.getWidth(name);
            context.drawTextWithShadow(textRenderer, name, x + (appWidth - textWidth) / 2, y + 45, 0xFFFFFF);
        }

        // Draw HUD info (Time, battery, etc.)
        String appCountText = Text.translatable("ac.gui.terminal.appcount", apps.size()).getString();
        context.drawTextWithShadow(textRenderer, appCountText, 10, 10, 0xAAAAAA);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_1 && selectedIndex != -1 && selectedIndex < apps.size()) {
            App app = apps.get(selectedIndex);
            Screen appScreen = app.createScreen(this);
            if (appScreen != null) {
                client.setScreen(appScreen);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount > 0) {
            if (scroll > 0) scroll--;
        } else if (verticalAmount < 0) {
            int maxScroll = Math.max(0, (apps.size() - 1) / 3 - 2);
            if (scroll < maxScroll) scroll++;
        }
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
