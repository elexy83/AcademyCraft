package cn.lambdalib2.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;

/**
 * Port of 1.12's net.minecraft.client.gui.ScaledResolution (client only).
 */
public class ScaledResolution {

    private final double scaledWidthD;
    private final double scaledHeightD;
    private final int scaledWidth;
    private final int scaledHeight;
    private final int scaleFactor;

    public ScaledResolution(MinecraftClient mc) {
        Window w = mc.getWindow();
        this.scaledWidth = w.getScaledWidth();
        this.scaledHeight = w.getScaledHeight();
        this.scaleFactor = (int) w.getScaleFactor();
        this.scaledWidthD = (double) w.getFramebufferWidth() / w.getScaleFactor();
        this.scaledHeightD = (double) w.getFramebufferHeight() / w.getScaleFactor();
    }

    public int getScaledWidth() {
        return this.scaledWidth;
    }

    public int getScaledHeight() {
        return this.scaledHeight;
    }

    public double getScaledWidth_double() {
        return this.scaledWidthD;
    }

    public double getScaledHeight_double() {
        return this.scaledHeightD;
    }

    public int getScaleFactor() {
        return this.scaleFactor;
    }
}
