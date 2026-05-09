package cn.academy.client.screen;

import cn.academy.block.screen.ImagFusorScreenHandler;
import cn.academy.block.tileentity.TileImagFusor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

/**
 * Client screen for the Imaginary Fusor.
 * Drawn without a texture atlas — uses solid-color primitives.
 * Layout (176×166):
 *   Top row : IMAG_INPUT (13,10) ─── [liquid bar] ─── IMAG_OUTPUT (143,10)
 *   Mid row : INPUT (13,49) ─── [progress] ─── OUTPUT (143,49)
 *   Low row : ENERGY_INPUT (42,80)
 *   Player inv: standard 3-row + hotbar
 */
@Environment(EnvType.CLIENT)
public class ImagFusorScreen extends HandledScreen<ImagFusorScreenHandler> {

    private static final int BG_COLOR     = 0xFFC6C6C6;
    private static final int BORDER_COLOR = 0xFF555555;
    private static final int SLOT_BG      = 0xFF8B8B8B;
    private static final int ARROW_BG     = 0xFF888888;
    private static final int ARROW_FILL   = 0xFF00CCFF;
    private static final int LIQUID_BG    = 0xFF444444;
    private static final int LIQUID_FILL  = 0xFF4040FF;
    private static final int ENERGY_BG    = 0xFF333333;
    private static final int ENERGY_FILL  = 0xFF00AAFF;
    private static final int TEXT_COLOR   = 0xFF333333;

    // Progress arrow (mid row)
    private static final int ARROW_X = 60, ARROW_Y = 48, ARROW_W = 58, ARROW_H = 14;

    // Liquid bar (between imag slots, top row)
    private static final int LIQ_X = 40, LIQ_Y = 10, LIQ_W = 90, LIQ_H = 10;

    // Energy bar (right side)
    private static final int EN_X = 158, EN_Y = 10, EN_W = 8, EN_H = 50;

    public ImagFusorScreen(ImagFusorScreenHandler handler, PlayerInventory inv, Text title) {
        super(handler, inv, title);
        backgroundWidth  = 176;
        backgroundHeight = 166;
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

        // Slot backgrounds
        drawSlotBg(context, bx + 13  - 1, by + 49 - 1);  // INPUT
        drawSlotBg(context, bx + 143 - 1, by + 49 - 1);  // OUTPUT
        drawSlotBg(context, bx + 13  - 1, by + 10 - 1);  // IMAG_INPUT
        drawSlotBg(context, bx + 143 - 1, by + 10 - 1);  // IMAG_OUTPUT
        drawSlotBg(context, bx + 42  - 1, by + 80 - 1);  // ENERGY_INPUT

        // Player inventory separator
        context.fill(bx + 7, by + 82, bx + bw - 7, by + 83, BORDER_COLOR);

        // Liquid bar
        context.fill(bx + LIQ_X, by + LIQ_Y, bx + LIQ_X + LIQ_W, by + LIQ_Y + LIQ_H, LIQUID_BG);
        int liqFill = (int)((double) handler.getLiquidAmount() / TileImagFusor.TANK_SIZE * LIQ_W);
        if (liqFill > 0)
            context.fill(bx + LIQ_X, by + LIQ_Y, bx + LIQ_X + liqFill, by + LIQ_Y + LIQ_H, LIQUID_FILL);

        // Progress arrow
        context.fill(bx + ARROW_X, by + ARROW_Y, bx + ARROW_X + ARROW_W, by + ARROW_Y + ARROW_H, ARROW_BG);
        int fillW = (int)(handler.getWorkProgress() * ARROW_W);
        if (fillW > 0)
            context.fill(bx + ARROW_X, by + ARROW_Y, bx + ARROW_X + fillW, by + ARROW_Y + ARROW_H, ARROW_FILL);

        // Energy bar
        context.fill(bx + EN_X, by + EN_Y, bx + EN_X + EN_W, by + EN_Y + EN_H, ENERGY_BG);
        int engFill = (int)(Math.min(1.0, handler.getEnergyStored() / TileImagFusor.MAX_ENERGY) * EN_H);
        if (engFill > 0)
            context.fill(bx + EN_X, by + EN_Y + EN_H - engFill, bx + EN_X + EN_W, by + EN_Y + EN_H, ENERGY_FILL);

        // Liquid label
        context.drawText(textRenderer,
                handler.getLiquidAmount() + "/" + TileImagFusor.TANK_SIZE + " IF",
                bx + LIQ_X, by + LIQ_Y + LIQ_H + 2, TEXT_COLOR, false);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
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
