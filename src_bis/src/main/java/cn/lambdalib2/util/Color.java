package cn.lambdalib2.util;

import java.util.Objects;

/**
 * Port of LWJGL2's org.lwjgl.util.Color (used throughout LambdaLib2 and AcademyCraft), which doesn't exist in LWJGL3.
 * Components are stored as bytes, accessed as 0-255 ints.
 */
public final class Color {

    private byte red, green, blue, alpha;

    public Color() {
        this(0, 0, 0, 255);
    }

    public Color(int r, int g, int b) {
        this(r, g, b, 255);
    }

    public Color(int r, int g, int b, int a) {
        set(r, g, b, a);
    }

    public Color(Color c) {
        setColor(c);
    }

    public void set(int r, int g, int b, int a) {
        red = (byte) r;
        green = (byte) g;
        blue = (byte) b;
        alpha = (byte) a;
    }

    public void set(int r, int g, int b) {
        set(r, g, b, 255);
    }

    public int getRed() {
        return red & 0xFF;
    }

    public int getGreen() {
        return green & 0xFF;
    }

    public int getBlue() {
        return blue & 0xFF;
    }

    public int getAlpha() {
        return alpha & 0xFF;
    }

    public void setRed(int red) {
        this.red = (byte) red;
    }

    public void setGreen(int green) {
        this.green = (byte) green;
    }

    public void setBlue(int blue) {
        this.blue = (byte) blue;
    }

    public void setAlpha(int alpha) {
        this.alpha = (byte) alpha;
    }

    public byte getRedByte() {
        return red;
    }

    public byte getGreenByte() {
        return green;
    }

    public byte getBlueByte() {
        return blue;
    }

    public byte getAlphaByte() {
        return alpha;
    }

    public void setColor(Color src) {
        red = src.getRedByte();
        green = src.getGreenByte();
        blue = src.getBlueByte();
        alpha = src.getAlphaByte();
    }

    // Float helpers for 1.21 rendering (RenderSystem.setShaderColor / vertex colors)
    public float redF() {
        return getRed() / 255f;
    }

    public float greenF() {
        return getGreen() / 255f;
    }

    public float blueF() {
        return getBlue() / 255f;
    }

    public float alphaF() {
        return getAlpha() / 255f;
    }

    /** @return ARGB packed color, as used by 1.21 DrawContext / vertex consumers. */
    public int toARGB() {
        return (getAlpha() << 24) | (getRed() << 16) | (getGreen() << 8) | getBlue();
    }

    public void fromHSB(float hue, float saturation, float brightness) {
        if (saturation == 0.0F) {
            red = green = blue = (byte) (brightness * 255F + 0.5F);
        } else {
            float f3 = (hue - (float) Math.floor(hue)) * 6F;
            float f4 = f3 - (float) Math.floor(f3);
            float f5 = brightness * (1.0F - saturation);
            float f6 = brightness * (1.0F - saturation * f4);
            float f7 = brightness * (1.0F - saturation * (1.0F - f4));
            switch ((int) f3) {
                case 0:
                    red = (byte) (brightness * 255F + 0.5F);
                    green = (byte) (f7 * 255F + 0.5F);
                    blue = (byte) (f5 * 255F + 0.5F);
                    break;
                case 1:
                    red = (byte) (f6 * 255F + 0.5F);
                    green = (byte) (brightness * 255F + 0.5F);
                    blue = (byte) (f5 * 255F + 0.5F);
                    break;
                case 2:
                    red = (byte) (f5 * 255F + 0.5F);
                    green = (byte) (brightness * 255F + 0.5F);
                    blue = (byte) (f7 * 255F + 0.5F);
                    break;
                case 3:
                    red = (byte) (f5 * 255F + 0.5F);
                    green = (byte) (f6 * 255F + 0.5F);
                    blue = (byte) (brightness * 255F + 0.5F);
                    break;
                case 4:
                    red = (byte) (f7 * 255F + 0.5F);
                    green = (byte) (f5 * 255F + 0.5F);
                    blue = (byte) (brightness * 255F + 0.5F);
                    break;
                case 5:
                    red = (byte) (brightness * 255F + 0.5F);
                    green = (byte) (f5 * 255F + 0.5F);
                    blue = (byte) (f6 * 255F + 0.5F);
                    break;
            }
        }
    }

    @Override
    public String toString() {
        return "Color [" + getRed() + ", " + getGreen() + ", " + getBlue() + ", " + getAlpha() + "]";
    }

    @Override
    public boolean equals(Object o) {
        return (o instanceof Color c)
                && c.getRed() == this.getRed()
                && c.getGreen() == this.getGreen()
                && c.getBlue() == this.getBlue()
                && c.getAlpha() == this.getAlpha();
    }

    @Override
    public int hashCode() {
        return Objects.hash(red, green, blue, alpha);
    }
}
