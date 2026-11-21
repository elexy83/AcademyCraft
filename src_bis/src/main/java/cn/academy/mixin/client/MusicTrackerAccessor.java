package cn.academy.mixin.client;

import net.minecraft.client.sound.MusicTracker;
import net.minecraft.client.sound.SoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * MusicTicker#currentMusic of 1.12, which the media player read by reflection to stop the background music.
 */
@Mixin(MusicTracker.class)
public interface MusicTrackerAccessor {

    @Accessor("current")
    SoundInstance getCurrent();

}
