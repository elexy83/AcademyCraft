package cn.academy.misc.media;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.client.texture.TextureManager;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The client parts of MediaManagerInit (@SideOnly(CLIENT) in the original), client only.
 */
public final class MediaManagerClient {

    private MediaManagerClient() {}

    /**
     * The texture overrides of MediaManagerInit#loadClient for the external medias: their cover file, or the missing
     * cover. (1.21: called once the client has started, the texture manager doesn't exist at init.)
     */
    public static void loadCovers() {
        TextureManager textureManager = MinecraftClient.getInstance().getTextureManager();
        for (int i = 0; i < MediaManagerInit.externalMedias.size(); ++i) {
            Media media = MediaManagerInit.externalMedias.get(i);
            File coverFile = MediaManagerInit.externalCoverFiles.get(i);
            try {
                if (coverFile.isFile()) {
                    try (InputStream in = new FileInputStream(coverFile)) {
                        textureManager.registerTexture(media.cover, new NativeImageBackedTexture(NativeImage.read(in)));
                    }
                } else {
                    textureManager.registerTexture(media.cover, new ResourceTexture(MediaManagerInit.missingCover));
                }
            } catch (IOException e) {
                // Ignore
            }
        }
    }

    /**
     * new VorbisFile(path).time_total(-1) of JOrbis: the length of an ogg file in seconds (stb_vorbis reads it from the
     * file in memory, whatever characters its path has).
     */
    static float oggLength(URL url) throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get(url.toURI()));
        ByteBuffer data = MemoryUtil.memAlloc(bytes.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            data.put(bytes).flip();
            IntBuffer error = stack.mallocInt(1);
            long handle = STBVorbis.stb_vorbis_open_memory(data, error, null);
            if (handle == MemoryUtil.NULL) {
                throw new IOException("Not an ogg vorbis file: " + url + " (error " + error.get(0) + ")");
            }
            float ret = STBVorbis.stb_vorbis_stream_length_in_seconds(handle);
            STBVorbis.stb_vorbis_close(handle);
            return ret;
        } finally {
            MemoryUtil.memFree(data);
        }
    }

}
