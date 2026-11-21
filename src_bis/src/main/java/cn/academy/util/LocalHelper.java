package cn.academy.util;

import cn.lambdalib2.util.I18n;

/**
 * This class wraps around MinecraftClient localization with namespace helper support.
 * All localization codes should not reference MC code and use this.
 */
public class LocalHelper {

    public static final LocalHelper root = at("");

    public static LocalHelper at(String path) {
        return new LocalHelper(path);
    }

    private final String path;

    public String get(String id) {
        return I18n.translateToLocal(path + id);
    }

    public String getFormatted(String id, Object ...args) {
        return I18n.translateToLocalFormatted(path + id, args);
    }

    public LocalHelper subPath(String id) {
        return new LocalHelper(path + id);
    }

    private LocalHelper(String _path) {
        if (_path.isEmpty() || _path.endsWith(".")) {
            path = _path;
        } else {
            path = _path + ".";
        }
    }

}