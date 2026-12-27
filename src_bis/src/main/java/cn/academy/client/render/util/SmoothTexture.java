package cn.academy.client.render.util;

import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.MipmapHelper;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;

/**
 * A texture that is always filtered, with its smaller versions: small writings and thin lines stay clean from afar (the textures
 * of the game, made of large pixels, aren't). Client only.
 */
public final class SmoothTexture extends AbstractTexture {

    private static final int LEVELS = 4;

    private final Identifier id;

    private SmoothTexture(Identifier id) {
        this.id = id;
    }

    /** Replaces the textures that the game would load for these files. To call again when the resources are loaded again. */
    public static void register(Identifier... ids) {
        TextureManager manager = MinecraftClient.getInstance().getTextureManager();
        if (manager == null) {   // (the previews of tools/offline, without the game: they read the .mcmeta)
            return;
        }
        for (Identifier id : ids) {
            manager.registerTexture(id, new SmoothTexture(id));
        }
    }

    @Override
    public void load(ResourceManager manager) throws IOException {
        NativeImage image;
        try (InputStream in = manager.getResourceOrThrow(id).getInputStream()) {
            image = NativeImage.read(in);
        }
        NativeImage[] levels = MipmapHelper.getMipmapLevelsImages(new NativeImage[] { image }, LEVELS);
        TextureUtil.prepareImage(getGlId(), LEVELS, image.getWidth(), image.getHeight());
        for (int i = 0; i < levels.length; ++i) {
            levels[i].upload(i, 0, 0, 0, 0, levels[i].getWidth(), levels[i].getHeight(), true, false, true, true);
        }
    }

    @Override
    public void setFilter(boolean blur, boolean mipmap) {
        super.setFilter(true, true);
    }

}
