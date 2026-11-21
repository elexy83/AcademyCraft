package cn.lambdalib2.util;

import net.minecraft.util.Language;

/**
 * Replacement for 1.12's translation helpers:
 * <ul>
 *     <li>{@link #translateToLocal(String)} / {@link #translateToLocalFormatted(String, Object...)} =
 *     net.minecraft.util.text.translation.I18n (works on both sides; in single player it uses the client language)</li>
 *     <li>{@link #format(String, Object...)} = client net.minecraft.client.resources.I18n#format</li>
 * </ul>
 */
public final class I18n {

    private I18n() {}

    public static String translateToLocal(String key) {
        return Language.getInstance().get(key);
    }

    public static String translateToLocalFormatted(String key, Object... format) {
        String s = translateToLocal(key);
        try {
            return String.format(s, format);
        } catch (Exception e) {
            return "Format error: " + s;
        }
    }

    public static boolean canTranslate(String key) {
        return Language.getInstance().hasTranslation(key);
    }

    /** Client-side formatted translation (same behaviour as 1.12 client I18n.format). */
    public static String format(String key, Object... args) {
        return translateToLocalFormatted(key, args);
    }

    public static boolean hasKey(String key) {
        return canTranslate(key);
    }
}
