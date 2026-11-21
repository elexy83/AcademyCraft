/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.cgui;

import cn.lambdalib2.render.legacy.GL11;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * A Screen that hosts a {@link CGui}. (Port of LambdaLib2 CGuiScreen on 1.21's Screen.)
 * <p>
 * Key input: 1.12 delivered (char, keyCode) in one keyTyped call; 1.21 splits them in keyPressed (GLFW key code,
 * char 0) and charTyped (char, key code 0). Both are forwarded to {@link CGui#keyTyped(char, int)}.
 */
public class CGuiScreen extends Screen {

    protected CGui gui;
    protected boolean drawBack = true;

    public CGuiScreen(CGui _gui) {
        super(Text.empty());
        gui = _gui;
    }

    public CGuiScreen() {
        this(new CGui());
    }

    public CGuiScreen setDrawBack(boolean flag) {
        drawBack = flag;
        return this;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float w) {
        gui.resize(width, height);
        if (drawBack)
            this.drawDefaultBackground(ctx);

        ctx.draw();
        GL11.pushContext(ctx.getMatrices());
        GL11.glPushMatrix();
        {
            // GL state of a 1.12 screen draw: texturing on
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            gui.draw(mx, my);
            GL11.glDisable(GL11.GL_BLEND);
        }
        GL11.glPopMatrix();
        GL11.popContext();
    }

    /** 1.12 GuiScreen#drawDefaultBackground: dark gradient in game, dirt background otherwise (no blur). */
    protected void drawDefaultBackground(DrawContext ctx) {
        if (this.client != null && this.client.world != null) {
            ctx.fillGradient(0, 0, this.width, this.height, -1072689136, -804253680);
        } else {
            this.renderPanoramaBackground(ctx, 0);
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Background is drawn by render() like the original (no 1.21 blur)
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        gui.mouseClicked((int) mx, (int) my, btn);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double deltaX, double deltaY) {
        gui.mouseClickMove((int) mx, (int) my, btn, 0);
        return true;
    }

    @Override
    public void removed() {
        gui.dispose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean ret = super.keyPressed(keyCode, scanCode, modifiers);
        gui.keyTyped((char) 0, keyCode);
        return ret;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        gui.keyTyped(chr, 0);
        return true;
    }

    @Override
    public boolean shouldPause() {
        // 1.12 GuiScreen#doesGuiPauseGame default
        return true;
    }

    public CGui getGui() {
        return gui;
    }

}
