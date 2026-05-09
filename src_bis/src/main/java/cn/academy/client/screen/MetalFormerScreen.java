package cn.academy.client.screen;

import cn.academy.block.screen.MetalFormerScreenHandler;
import cn.academy.block.tileentity.TileMetalFormer;
import cn.academy.crafting.MetalFormerRecipes.Mode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

/**
 * Client screen for the Metal Former.
 * Drawn without a texture atlas — uses solid-color primitives.
 * Layout (176×166):
 *   Top bar   : mode name (centred) with < > buttons
 *   Slot IN   : (13,49)   Slot OUT : (143,49)   Slot BATTERY : (42,80)
 *   Arrow     : progress bar from (60,49) to (125,59)
 *   Player inv: standard 3-row + hotbar
 */
@Environment(EnvType.CLIENT)
public class MetalFormerScreen extends HandledScreen<MetalFormerScreenHandler> {

    // Background colours
    private static final int BG_COLOR      = 0xFFC6C6C6;
    private static final int BORDER_COLOR  = 0xFF555555;
    private static final int SLOT_BG       = 0xFF8B8B8B;
    private static final int ARROW_BG      = 0xFF888888;
    private static final int ARROW_FILL    = 0xFFFF8C00;
    private static final int ENERGY_BG     = 0xFF444444;
    private static final int ENERGY_FILL   = 0xFF00AAFF;
    private static final int TEXT_COLOR    = 0xFF333333;

    // Arrow area (relative to background origin)
    private static final int ARROW_X  = 60;
    private static final int ARROW_Y  = 48;
    private static final int ARROW_W  = 58;
    private static final int ARROW_H  = 14;

    // Energy bar (relative to background origin)
    private static final int EN_X = 158;
    private static final int EN_Y = 10;
    private static final int EN_W = 8;
    private static final int EN_H = 50;

    public MetalFormerScreen(MetalFormerScreenHandler handler, PlayerInventory inv, Text title) {
        super(handler, inv, title);
        backgroundWidth  = 176;
        backgroundHeight = 166;
    }

    @Override
    protected void init() {
        super.init();

        int bx = this.x;
        int by = this.y;

        // Mode < > buttons (top-left and top-right of the title area)
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), btn ->
                client.interactionManager.clickButton(handler.syncId, 1))
                .dimensions(bx + 5, by + 5, 14, 14).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(">"), btn ->
                client.interactionManager.clickButton(handler.syncId, 0))
                .dimensions(bx + 156, by + 5, 14, 14).build());
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        int bx = this.x, by = this.y;
        int bw = backgroundWidth, bh = backgroundHeight;

        // Background panel
        context.fill(bx, by, bx + bw, by + bh, BG_COLOR);
        context.fill(bx, by, bx + bw, by + 1, BORDER_COLOR);
        context.fill(bx, by + bh - 1, bx + bw, by + bh, BORDER_COLOR);
        context.fill(bx, by, bx + 1, by + bh, BORDER_COLOR);
        context.fill(bx + bw - 1, by, bx + bw, by + bh, BORDER_COLOR);

        // Slot backgrounds (18×18)
        drawSlotBg(context, bx + 13 - 1, by + 49 - 1);   // IN
        drawSlotBg(context, bx + 143 - 1, by + 49 - 1);  // OUT
        drawSlotBg(context, bx + 42 - 1, by + 80 - 1);   // BATTERY

        // Player inventory separator line
        context.fill(bx + 7, by + 82, bx + bw - 7, by + 83, BORDER_COLOR);

        // Progress arrow track
        context.fill(bx + ARROW_X, by + ARROW_Y, bx + ARROW_X + ARROW_W, by + ARROW_Y + ARROW_H, ARROW_BG);
        // Progress fill
        double prog = handler.getWorkProgress();
        int fillW = (int)(prog * ARROW_W);
        if (fillW > 0)
            context.fill(bx + ARROW_X, by + ARROW_Y, bx + ARROW_X + fillW, by + ARROW_Y + ARROW_H, ARROW_FILL);
        // Arrow tip (simple triangle approximation with 2 extra fills)
        context.fill(bx + ARROW_X + ARROW_W, by + ARROW_Y + 3, bx + ARROW_X + ARROW_W + 5, by + ARROW_Y + 7, ARROW_BG);

        // Energy bar
        context.fill(bx + EN_X, by + EN_Y, bx + EN_X + EN_W, by + EN_Y + EN_H, ENERGY_BG);
        int engFill = (int)(Math.min(1.0, handler.getEnergyStored() / TileMetalFormer.MAX_ENERGY) * EN_H);
        if (engFill > 0)
            context.fill(bx + EN_X, by + EN_Y + EN_H - engFill, bx + EN_X + EN_W, by + EN_Y + EN_H, ENERGY_FILL);

        // Mode label centred in top bar
        Mode mode = handler.getMode();
        String modeStr = mode.name();
        int textW = textRenderer.getWidth(modeStr);
        context.drawText(textRenderer, modeStr, bx + (bw - textW) / 2, by + 10, TEXT_COLOR, false);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        // Title drawn manually in drawBackground; suppress default rendering.
        context.drawText(textRenderer, title, 6, 6, TEXT_COLOR, false);
    }

    private void drawSlotBg(DrawContext context, int x, int y) {
        context.fill(x, y, x + 18, y + 18, SLOT_BG);
        context.fill(x, y, x + 18, y + 1, BORDER_COLOR);
        context.fill(x, y + 17, x + 18, y + 18, BORDER_COLOR);
        context.fill(x, y, x + 1, y + 18, BORDER_COLOR);
        context.fill(x + 17, y, x + 18, y + 18, BORDER_COLOR);
    }
}
