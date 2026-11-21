package cn.lambdalib2.render.legacy;

/**
 * Emulation of the few 1.12 GlStateManager calls used by the original code (client only).
 */
public final class GlStateManager {

    private GlStateManager() {}

    public static void bindTexture(int texture) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
    }

    public static void enableLighting() {
        // no fixed function lighting in core profile
    }

    public static void disableLighting() {
    }

    public static void enableBlend() {
        GL11.glEnable(GL11.GL_BLEND);
    }

    public static void disableBlend() {
        GL11.glDisable(GL11.GL_BLEND);
    }
}
