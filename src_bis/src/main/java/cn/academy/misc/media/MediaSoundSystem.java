package cn.academy.misc.media;

import cn.academy.AcademyCraft;
import net.minecraft.client.sound.OggAudioStream;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;

import javax.sound.sampled.AudioFormat;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The part of paulscode's SoundSystem (1.12's sound library) that the media player reached by reflection: named
 * streaming sources playing an ogg file, relative to the listener and unattenuated. 1.21 has no such library: the
 * sources are OpenAL sources of the context of 1.21's sound engine, but outside of 1.21's SoundSystem, as the
 * original's source was outside of 1.12's SoundManager (not paused with the game, not stopped when leaving a world).
 * As with paulscode, the commands run in order on a thread of their own, which also streams the sources.
 * <p>
 * A resource reload restarts 1.21's sound engine, and its OpenAL context goes with the sources: the sources of a former
 * context are dropped. (The original kept the paulscode system it found at first use, so after a reload the media
 * player stayed silent until the game restarted.)
 * <p>
 * Client only.
 */
public final class MediaSoundSystem {

    static final MediaSoundSystem INSTANCE = new MediaSoundSystem();

    /** paulscode's SoundSystemConfig defaults: 3 streaming buffers of 128 KiB */
    private static final int STREAMING_BUFFERS = 3, STREAMING_BUFFER_SIZE = 131072;

    private final ScheduledExecutorService thread = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "AcademyCraft media player");
        t.setDaemon(true);
        return t;
    });

    private final Map<String, Source> sources = new ConcurrentHashMap<>();

    private MediaSoundSystem() {
        // paulscode's streaming thread
        thread.scheduleWithFixedDelay(() -> run(this::stream), 50, 50, TimeUnit.MILLISECONDS);
    }

    private static void run(Runnable task) {
        try {
            task.run();
        } catch (Throwable e) {
            AcademyCraft.log.error("Media player sound error", e);
        }
    }

    private void command(Runnable task) {
        thread.execute(() -> run(task));
    }

    private void command(String sourcename, Consumer<Source> task) {
        command(() -> {
            Source src = sources.get(sourcename);
            if (src != null && src.isValid()) {
                task.accept(src);
            }
        });
    }

    public void removeSource(String sourcename) {
        command(() -> {
            Source src = sources.remove(sourcename);
            if (src != null) {
                src.cleanup();
            }
        });
    }

    /**
     * newStreamingSource(priority, sourcename, url, identifier, toLoop = false, 0, 0, 0, ATTENUATION_NONE, distOrRoll):
     * the source as the media player created it.
     */
    public void newStreamingSource(String sourcename, URL url) {
        command(() -> {
            Source old = sources.remove(sourcename);
            if (old != null) {
                old.cleanup();
            }
            Source src;
            try {
                src = Source.open(url);
            } catch (IOException e) {
                AcademyCraft.log.error("Can't open media " + url, e);
                src = null;
            }
            if (src != null) {
                sources.put(sourcename, src);
            }
        });
    }

    public void setVolume(String sourcename, float value) {
        command(sourcename, src -> src.setVolume(value));
    }

    public void play(String sourcename) {
        command(sourcename, Source::play);
    }

    public void pause(String sourcename) {
        command(sourcename, Source::pause);
    }

    public void stop(String sourcename) {
        command(sourcename, Source::stop);
    }

    /** False for a paused or stopped source, as in paulscode. */
    public boolean playing(String sourcename) {
        Source src = sources.get(sourcename);
        return src != null && src.playing();
    }

    /** Library#getSource of paulscode */
    public Source getSource(String sourcename) {
        return sources.get(sourcename);
    }

    private void stream() {
        sources.forEach((name, src) -> {
            if (!src.isValid()) {
                sources.remove(name, src);
                src.closeStream();
            } else {
                src.stream();
            }
        });
    }

    /** A streaming source (the Source of paulscode's library, as far as the media player used it). */
    public static final class Source {

        private final long context;
        private final int source;
        private final OggAudioStream stream;
        private final int format, sampleRate, frameSize;

        /** The queued buffers and their number of frames, in queue order */
        private final ArrayDeque<Integer> buffers = new ArrayDeque<>();
        private final ArrayDeque<Integer> bufferFrames = new ArrayDeque<>();
        private long framesPreviouslyPlayed;
        private boolean endOfStream, started;

        private volatile boolean paused, stopped, alPlaying;
        private volatile float millisecondsPlayed;

        private Source(long context, int source, OggAudioStream stream, AudioFormat audioFormat) {
            this.context = context;
            this.source = source;
            this.stream = stream;
            int channels = audioFormat.getChannels(), bits = audioFormat.getSampleSizeInBits();
            this.format = channels == 1 ?
                    (bits == 8 ? AL10.AL_FORMAT_MONO8 : AL10.AL_FORMAT_MONO16) :
                    (bits == 8 ? AL10.AL_FORMAT_STEREO8 : AL10.AL_FORMAT_STEREO16);
            this.sampleRate = (int) audioFormat.getSampleRate();
            this.frameSize = channels * bits / 8;
        }

        static Source open(URL url) throws IOException {
            long context = ALC10.alcGetCurrentContext();
            if (context == 0L) { // No sound engine
                return null;
            }

            OggAudioStream stream = new OggAudioStream(new BufferedInputStream(url.openStream()));
            int source = AL10.alGenSources();
            if (source == 0 || !AL10.alIsSource(source)) {
                stream.close();
                return null;
            }
            AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(source, AL10.AL_POSITION, 0, 0, 0);
            AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0); // ATTENUATION_NONE
            AL10.alSourcei(source, AL10.AL_LOOPING, AL10.AL_FALSE);
            AL10.alSourcef(source, AL10.AL_GAIN, 1);

            Source ret = new Source(context, source, stream, stream.getFormat());
            ret.fill();
            return ret;
        }

        boolean isValid() {
            return ALC10.alcGetCurrentContext() == context;
        }

        public boolean paused() {
            return paused;
        }

        public float millisecondsPlayed() {
            return millisecondsPlayed;
        }

        boolean playing() {
            return alPlaying && !paused && !stopped;
        }

        void play() {
            if (stopped) {
                return;
            }
            if (paused) {
                paused = false;
                AL10.alSourcePlay(source);
            } else if (!started) {
                started = true;
                AL10.alSourcePlay(source);
            }
            update();
        }

        void pause() {
            if (stopped) {
                return;
            }
            paused = true;
            AL10.alSourcePause(source);
            update();
        }

        void stop() {
            stopped = true;
            paused = false;
            AL10.alSourceStop(source);
            update();
        }

        void setVolume(float value) {
            AL10.alSourcef(source, AL10.AL_GAIN, Math.max(0, Math.min(1, value)));
        }

        /** Queues buffers until there are STREAMING_BUFFERS of them or the stream has ended. */
        private void fill() throws IOException {
            while (!endOfStream && buffers.size() < STREAMING_BUFFERS) {
                ByteBuffer data = stream.read(STREAMING_BUFFER_SIZE);
                if (data == null || !data.hasRemaining()) {
                    endOfStream = true;
                    break;
                }
                int frames = data.remaining() / frameSize;
                int buffer = AL10.alGenBuffers();
                AL10.alBufferData(buffer, format, data, sampleRate);
                AL10.alSourceQueueBuffers(source, buffer);
                buffers.add(buffer);
                bufferFrames.add(frames);
            }
        }

        private void stream() {
            int processed = AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED);
            for (int i = 0; i < processed && !buffers.isEmpty(); ++i) {
                AL10.alDeleteBuffers(AL10.alSourceUnqueueBuffers(source));
                buffers.poll();
                framesPreviouslyPlayed += bufferFrames.poll();
            }
            try {
                fill();
            } catch (IOException e) {
                endOfStream = true;
                AcademyCraft.log.error("Can't read media stream", e);
            }
            if (started && !stopped && !paused && !buffers.isEmpty() &&
                    AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED) {
                // The buffers ran out before they were refilled (the game froze): paulscode's streaming thread
                // didn't depend on the game
                AL10.alSourcePlay(source);
            }
            update();
        }

        private void update() {
            alPlaying = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING;
            int offset = AL10.alGetSourcei(source, AL11.AL_SAMPLE_OFFSET);
            millisecondsPlayed = (framesPreviouslyPlayed + offset) * 1000.0f / sampleRate;
        }

        void cleanup() {
            if (isValid()) {
                AL10.alSourceStop(source);
                AL10.alDeleteSources(source);
                for (int buffer : buffers) {
                    AL10.alDeleteBuffers(buffer);
                }
            }
            buffers.clear();
            bufferFrames.clear();
            closeStream();
        }

        void closeStream() {
            try {
                stream.close();
            } catch (IOException e) {
                // Ignore
            }
        }
    }

}
