package cn.lambdalib2.render.legacy;

/**
 * Emulation of the GL13 multi-texture calls used by the original code (client only).
 * The active unit is tracked by {@link GL11}, which binds textures per unit.
 */
public final class GL13 {

    private GL13() {}

    public static final int GL_TEXTURE0 = 0x84C0, GL_TEXTURE1 = 0x84C1;

    public static void glActiveTexture(int texture) {
        GL11.setActiveTextureUnit(texture - GL_TEXTURE0);
    }
}
