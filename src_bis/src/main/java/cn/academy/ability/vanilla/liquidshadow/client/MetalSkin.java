package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.AcademyCraft;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * A player's skin turned into liquid metal (client only), for the clones of Shadow Clone (copies of their creator):
 * the skin read back from its texture, each pixel made a grey of its brightness (raised: no black, the clothes and the
 * face still show), a little cool, its transparency kept (the hat, the jacket layers). Made once per skin.
 */
final class MetalSkin {

    private MetalSkin() {}

    private static final Map<Identifier, Identifier> CACHE = new HashMap<>();

    /** The metal version of a skin texture (the skin itself while it can't be read yet). Render thread. */
    static Identifier of(Identifier skin) {
        Identifier id = CACHE.get(skin);
        if (id != null) {
            return id;
        }
        TextureManager tm = MinecraftClient.getInstance().getTextureManager();
        AbstractTexture tex = tm.getTexture(skin);
        RenderSystem.bindTexture(tex.getGlId());
        int w = GlStateManager._getTexLevelParameter(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_WIDTH);
        int h = GlStateManager._getTexLevelParameter(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_HEIGHT);
        if (w <= 0 || h <= 0 || w > 1024 || h > 1024) {
            return skin;
        }
        NativeImage img = new NativeImage(w, h, false);
        img.loadFromTextureImage(0, false);
        for (int y = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) {
                int c = img.getColor(x, y); // little-endian RGBA: red in the lowest bits
                int a = c >>> 24, r = c & 255, g = (c >> 8) & 255, b = (c >> 16) & 255;
                double lum = (0.3 * r + 0.59 * g + 0.11 * b) / 255.0;
                double m = 0.3 + 0.62 * Math.pow(lum, 0.85);
                int R = (int) Math.min(255, m * 0.96 * 255), G = (int) Math.min(255, m * 0.98 * 255),
                        B = (int) Math.min(255, m * 1.04 * 255);
                img.setColor(x, y, a << 24 | B << 16 | G << 8 | R);
            }
        }
        id = AcademyCraft.id("liquid_clone_skin/" + Integer.toHexString(skin.toString().hashCode()));
        tm.registerTexture(id, new NativeImageBackedTexture(img));
        CACHE.put(skin, id);
        return id;
    }

}
