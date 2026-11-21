/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.cgui;

import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.render.legacy.GL11;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * A container (HandledScreen) screen that hosts a {@link CGui}. Port of LambdaLib2 CGuiScreenContainer.
 */
public class CGuiScreenContainer<T extends ScreenHandler> extends HandledScreen<T> {

    protected CGui gui;

    public CGuiScreenContainer(T c, PlayerInventory inv) {
        this(c, inv, new CGui());
    }

    public CGuiScreenContainer(T c, PlayerInventory inv, CGui _gui) {
        super(c, inv, Text.empty());
        gui = _gui;
    }

    public CGui getGui() {
        return gui;
    }

    @Override
    protected void drawBackground(DrawContext ctx, float var1, int var2, int var3) {
        ctx.draw();
        GL11.pushContext(ctx.getMatrices());
        // GL state of a 1.12 screen draw: texturing on
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        gui.resize(width, height);
        gui.draw(var2, var3);
        GL11.popContext();
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        // The original GuiContainer drew no title / inventory label for CGUI containers
    }

    @Override
    public void render(DrawContext ctx, int a, int b, float c) {
        if (isSlotActive()) {
            this.drawDefaultBackground(ctx);
            super.render(ctx, a, b, c);
            drawMouseoverTooltip(ctx, a, b);
        } else {
            gui.resize(width, height);
            this.drawDefaultBackground(ctx);
            ctx.draw();
            GL11.pushContext(ctx.getMatrices());
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            gui.draw(a, b);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.popContext();
        }
    }

    /** 1.12 GuiScreen#drawDefaultBackground (no 1.21 blur). */
    protected void drawDefaultBackground(DrawContext ctx) {
        if (this.client != null && this.client.world != null) {
            ctx.fillGradient(0, 0, this.width, this.height, -1072689136, -804253680);
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // HandledScreen#render calls renderBackground -> we draw the CGUI there, without the vanilla dim/blur
        this.drawBackground(context, delta, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double par1, double par2, int par3) {
        boolean ret = false;
        if (isSlotActive()) ret = super.mouseClicked(par1, par2, par3);
        ret |= gui.mouseClicked((int) par1, (int) par2, par3);
        return ret;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double deltaX, double deltaY) {
        boolean ret = false;
        if (isSlotActive()) ret = super.mouseDragged(mx, my, btn, deltaX, deltaY);
        ret |= gui.mouseClickMove((int) mx, (int) my, btn, 0);
        return ret;
    }

    @Override
    public void removed() {
        super.removed();
        gui.dispose();
    }

    @Override
    public boolean mouseReleased(double a, double b, int c) {
        if (isSlotActive()) {
            return super.mouseReleased(a, b, c);
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        gui.keyTyped((char) 0, key);
        if (containerAcceptsKey(key) || key == GLFW.GLFW_KEY_ESCAPE)
            return super.keyPressed(key, scanCode, modifiers);
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        gui.keyTyped(chr, 0);
        return true;
    }

    protected boolean containerAcceptsKey(int key) {
        // Don't delegate key event if current editing TextBox. Surely dirty hack, find a better route later
        TextBox temp;
        return (gui.focus == null ||
                (temp = gui.focus.getComponent(TextBox.class)) == null ||
                !temp.canEdit);
    }

    public boolean isSlotActive() {
        return true;
    }

}
