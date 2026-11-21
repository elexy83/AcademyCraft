package cn.academy.misc.media;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * object MediaManager of MediaManager.scala.
 */
public final class MediaManager {

    private static final Map<String, Media> medias = new HashMap<>();
    private static final List<Media> internalMediasList = new ArrayList<>();
    private static final List<Media> mediasList = new ArrayList<>();

    private MediaManager() {}

    public static void register(Media media) {
        medias.put(media.id, media);
        mediasList.add(media);
        if (!media.external) {
            internalMediasList.add(media);
        }
    }

    /** medias(id) of scala: fails for an unknown id */
    public static Media get(String id) {
        Media ret = medias.get(id);
        if (ret == null) {
            throw new NoSuchElementException("key not found: " + id);
        }
        return ret;
    }

    public static List<Media> internalMedias() {
        return Collections.unmodifiableList(internalMediasList);
    }

    public static List<Media> allMedias() {
        return Collections.unmodifiableList(mediasList);
    }

}
