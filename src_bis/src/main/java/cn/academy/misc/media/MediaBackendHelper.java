package cn.academy.misc.media;

import cn.academy.AcademyCraft;
import cn.academy.mixin.client.MusicTrackerAccessor;
import cn.lambdalib2.config.Property;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;

/**
 * object MediaBackendHelper of MediaBackend.scala (client only). The original reached paulscode's SoundSystem and
 * Library through 1.12's SoundManager by reflection; 1.21 has no such library: see {@link MediaSoundSystem}.
 */
final class MediaBackendHelper {

    private static boolean init = false;
    private static Property volumeProperty_ = null;

    private MediaBackendHelper() {}

    static void checkInit() {
        if (!init) {
            volumeProperty_ = AcademyCraft.config.get("media_player", "volume", 1.0, "Media Player's volume");
            init = true;
        }
    }

    static Property volumeProperty() {
        checkInit();
        return volumeProperty_;
    }

    static MediaSoundSystem sndLibrary() {
        checkInit();
        return MediaSoundSystem.INSTANCE;
    }

    static MediaSoundSystem sndSystem() {
        checkInit();
        return MediaSoundSystem.INSTANCE;
    }

    /** Stops the background music (MusicTicker#currentMusic of 1.12), as the original. */
    static void stopVanillaSound() {
        MinecraftClient mc = MinecraftClient.getInstance();
        SoundInstance playing = ((MusicTrackerAccessor) mc.getMusicTracker()).getCurrent();
        if (playing != null) {
            mc.getSoundManager().stop(playing);
        }
    }

}
