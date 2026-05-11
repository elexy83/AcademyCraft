package cn.academy.screen;

import cn.academy.AcademyCraft;
import cn.academy.block.screen.MetalFormerScreenHandler;
import cn.academy.crafting.MetalFormerRecipes.Mode;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class MetalFormerScreen extends HandledScreen<MetalFormerScreenHandler> {

    private static final Identifier TEX_BACK = AcademyCraft.id("textures/guis/parent/parent_background.png");
    private static final Identifier TEX_INV  = AcademyCraft.id("textures/guis/ui/ui_inventory.png");
    private static final Identifier TEX_UI   = AcademyCraft.id("textures/guis/ui/ui_metalformer.png");

    public MetalFormerScreen(MetalFormerScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = 176;
        this.backgroundHeight = 187;
    }

    @Override
    protected void init() {
        super.init();
        titleX = (backgroundWidth - textRenderer.getWidth(title)) / 2;
        titleY = 10;
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        context.drawText(textRenderer, title, titleX, titleY, 0x00D6E8, false);
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        
        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        context.drawTexture(TEX_BACK, x, y, 0, 0, 176, 187, 176, 187);
        context.drawTexture(TEX_INV,  x, y, 0, 0, 176, 187, 176, 187);
        context.drawTexture(TEX_UI,   x, y, 0, 0, 176, 187, 176, 187);

        // Draw progress bar
        int progress = (int) (handler.getWorkProgress() * 24);
        if (progress > 0) {
            context.fill(x + 79, y + 34, x + 79 + progress, y + 50, 0xFF00D6E8);
        }

        // Draw energy bar
        int energy = handler.getEnergyStored();
        int maxEnergy = 20000;
        float energyFactor = (float) energy / maxEnergy;
        context.fill(x + 12, y + 20, x + 12 + (int)(52 * energyFactor), y + 30, 0xFF00AAFF);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
