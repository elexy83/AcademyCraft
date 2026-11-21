package cn.academy.misc.media;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.TickScheduler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

import static cn.academy.misc.media.MediaBackendHelper.*;

/**
 * object MediaBackend and class MediaBackend of MediaBackend.scala (client only). Options are nullable values.
 * <p>
 * Kept from the original: the play state is synchronized every 5 ticks with {@code playing(MEDIA_ID)}, which is false
 * for a paused source, so a pause is forgotten a quarter of a second later (the media player then shows nothing and
 * its play button starts the last media again).
 */
@RegDataPart(value = PlayerEntity.class, side = Side.CLIENT)
public class MediaBackend extends DataPart<PlayerEntity> {

    // object MediaBackend

    public static String getDisplayTime(float secs) {
        int totalSecs = (int) secs;
        int minutes = totalSecs / 60;
        int seconds = totalSecs % 60;
        return wrapTime(minutes) + ":" + wrapTime(seconds);
    }

    private static String wrapTime(int x) {
        return x < 10 ? "0" + x : String.valueOf(x);
    }

    public record PlayInfo(Media media, boolean paused, float time) {

        public String displayTime() {
            return getDisplayTime(time);
        }

    }

    public static MediaBackend get(PlayerEntity player) {
        return EntityData.get(player).getPart(MediaBackend.class);
    }

    public static MediaBackend get() {
        return get(MinecraftClient.getInstance().player);
    }

    // class MediaBackend

    public final String MEDIA_ID = "AC_MediaPlayer";

    private PlayState playState = null;
    private Media lastPlay_ = null;

    private final TickScheduler scheduler = new TickScheduler();

    public MediaBackend() {
        setTick(true);

        scheduler.every(5).run(() -> {
            PlayInfo current = currentPlaying();
            if (current != null && !current.paused()) {
                stopVanillaSound();
            }
        });

        scheduler.every(5).run(() -> {
            // Synchronize play state
            if (playState != null) {
                if (!sndSystem().playing(MEDIA_ID)) {
                    playState = null;
                }
            }
        });
    }

    public void play(Media media) {
        sndSystem().removeSource(MEDIA_ID);

        // newStreamingSource(true, MEDIA_ID, media.source, MEDIA_ID + ".ogg", false, 0, 0, 0,
        //   SoundSystemConfig.ATTENUATION_NONE, SoundSystemConfig.getDefaultAttenuation)
        sndSystem().newStreamingSource(MEDIA_ID, media.source);

        sndSystem().setVolume(MEDIA_ID, (float) volumeProperty().getDouble());
        sndSystem().play(MEDIA_ID);

        playState = new PlayState(media);
        lastPlay_ = media;
    }

    public void pauseCurrent() {
        if (playState != null) {
            sndSystem().pause(MEDIA_ID);
        }
    }

    public void continueCurrent() {
        if (playState != null) {
            sndSystem().play(MEDIA_ID);
        }
    }

    public void stopCurrent() {
        if (playState != null) {
            sndSystem().stop(MEDIA_ID);
            playState = null;
        }
    }

    /** @return the current play, null if none */
    public PlayInfo currentPlaying() {
        if (playState == null) {
            return null;
        }
        MediaSoundSystem.Source src = sndLibrary().getSource(MEDIA_ID);
        if (src == null) {
            return null;
        }
        return new PlayInfo(playState.media(), src.paused(), src.millisecondsPlayed() / 1000.0f);
    }

    /** @return the last played media, null if none */
    public Media lastPlayed() {
        return lastPlay_;
    }

    public float getVolume() {
        return (float) volumeProperty().getDouble();
    }

    public void setVolume(float value) {
        volumeProperty().set((double) value);
        sndSystem().setVolume(MEDIA_ID, value);
    }

    @Override
    public void tick() {
        scheduler.runTick();
    }

    private record PlayState(Media media) {}

}
