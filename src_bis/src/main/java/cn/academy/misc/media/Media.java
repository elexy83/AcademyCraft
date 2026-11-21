package cn.academy.misc.media;

import cn.academy.AcademyCraft;
import cn.lambdalib2.config.Property;
import net.minecraft.util.Identifier;

import java.net.URL;
import java.util.Locale;

/**
 * class Media of MediaManager.scala.
 * <p>
 * 1.21: an Identifier can't hold the upper case letters, spaces... that 1.12's ResourceLocation accepted (it lower
 * cased them): in the cover of an external media (id = its file name), the characters 1.21 refuses become '_'.
 */
public abstract class Media {

    public final boolean external;
    public final String id;
    public final URL source;
    public final Identifier cover;
    public final float lengthSecs;

    public Media(boolean external, String id, URL source, Identifier cover, float lengthSecs) {
        this.external = external;
        this.id = id;
        this.source = source;
        this.cover = cover;
        this.lengthSecs = lengthSecs;
    }

    public Media(boolean external, String id, URL source, float length) {
        this(external, id, source, Identifier.of("academy", "media/cover/" + coverPath(id) + ".png"), length);
    }

    private static String coverPath(String id) {
        String lower = id.toLowerCase(Locale.ROOT);
        StringBuilder ret = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); ++i) {
            char c = lower.charAt(i);
            ret.append(Identifier.isPathCharacterValid(c) ? c : '_');
        }
        return ret.toString();
    }

    public Property propExternalName() {
        return AcademyCraft.config.get("media", id + "_name", id);
    }

    public Property propExternalDesc() {
        return AcademyCraft.config.get("media", id + "_desc", id);
    }

    public abstract String name();

    public abstract String desc();

    public String displayLength() {
        return MediaBackend.getDisplayTime(lengthSecs);
    }

}
