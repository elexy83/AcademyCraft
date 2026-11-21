package cn.lambdalib2.config;

import cn.lambdalib2.util.Debug;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Minimal port of Forge's net.minecraftforge.common.config.Configuration, reading and writing the same
 * ".cfg" text format (categories with typed entries, e.g. {@code B:attackPlayer=true}).
 */
public class Configuration {

    private final Path file;
    private final Map<String, Map<String, Property>> categories = new LinkedHashMap<>();
    private final Map<String, Map<String, String>> loadedScalars = new HashMap<>();
    private final Map<String, Map<String, String[]>> loadedLists = new HashMap<>();

    public Configuration(Path file) {
        this.file = file;
        load();
    }

    /** Forge's Configuration#hasKey: the key exists in the category (loaded from the file or requested since). */
    public synchronized boolean hasKey(String category, String key) {
        Map<String, Property> cat = categories.get(category);
        if (cat != null && cat.containsKey(key)) {
            return true;
        }
        return loadedScalars.getOrDefault(category, Collections.emptyMap()).containsKey(key)
                || loadedLists.getOrDefault(category, Collections.emptyMap()).containsKey(key);
    }

    /** Forge's Configuration#get(category, key, boolean) */
    public synchronized Property get(String category, String key, boolean defaultValue) {
        return get(category, key, defaultValue, null);
    }

    /** Forge's Configuration#get(category, key, int) */
    public synchronized Property get(String category, String key, int defaultValue) {
        return get(category, key, defaultValue, null);
    }

    /** Forge's Configuration#get(category, key, String) */
    public synchronized Property get(String category, String key, String defaultValue) {
        return get(category, key, defaultValue, null);
    }

    public synchronized Property get(String category, String key, boolean defaultValue, String comment) {
        return getScalar(category, key, Property.Type.BOOLEAN, String.valueOf(defaultValue), comment);
    }

    public synchronized Property get(String category, String key, int defaultValue, String comment) {
        return getScalar(category, key, Property.Type.INTEGER, String.valueOf(defaultValue), comment);
    }

    public synchronized Property get(String category, String key, double defaultValue, String comment) {
        return getScalar(category, key, Property.Type.DOUBLE, String.valueOf(defaultValue), comment);
    }

    public synchronized Property get(String category, String key, String defaultValue, String comment) {
        return getScalar(category, key, Property.Type.STRING, defaultValue, comment);
    }

    public synchronized Property get(String category, String key, String[] defaultValues, String comment) {
        Map<String, Property> cat = categories.computeIfAbsent(category, k -> new LinkedHashMap<>());
        Property existing = cat.get(key);
        if (existing != null) return existing;

        String[] loaded = loadedLists.getOrDefault(category, Collections.emptyMap()).get(key);
        Property prop = new Property(key, Property.Type.STRING, loaded != null ? loaded : defaultValues, comment);
        cat.put(key, prop);
        return prop;
    }

    public synchronized Property get(String category, String key, double[] defaultValues) {
        Map<String, Property> cat = categories.computeIfAbsent(category, k -> new LinkedHashMap<>());
        Property existing = cat.get(key);
        if (existing != null) return existing;

        String[] defs = new String[defaultValues.length];
        for (int i = 0; i < defaultValues.length; ++i) defs[i] = String.valueOf(defaultValues[i]);
        String[] loaded = loadedLists.getOrDefault(category, Collections.emptyMap()).get(key);
        Property prop = new Property(key, Property.Type.DOUBLE, loaded != null ? loaded : defs, null);
        cat.put(key, prop);
        return prop;
    }

    // The helpers below append the default value (and range) to the comment, like Forge's.

    public synchronized String getString(String key, String category, String defaultValue, String comment) {
        return get(category, key, defaultValue, comment + " [default: " + defaultValue + "]").getString();
    }

    public synchronized boolean getBoolean(String key, String category, boolean defaultValue, String comment) {
        return get(category, key, defaultValue, comment + " [default: " + defaultValue + "]").getBoolean(defaultValue);
    }

    public synchronized int getInt(String key, String category, int defaultValue, int minValue, int maxValue, String comment) {
        int v = get(category, key, defaultValue,
                comment + " [range: " + minValue + " ~ " + maxValue + ", default: " + defaultValue + "]").getInt();
        return Math.max(minValue, Math.min(maxValue, v));
    }

    public synchronized String[] getStringList(String key, String category, String[] defaultValue, String comment) {
        // Forge's list Property default string: "[a], [b], ..."
        StringBuilder def = new StringBuilder();
        for (String s : defaultValue) {
            def.append(", [").append(s).append("]");
        }
        String defStr = def.length() > 0 ? def.substring(2) : "";
        return get(category, key, defaultValue, comment + " [default: " + defStr + "]").getStringList();
    }

    private Property getScalar(String category, String key, Property.Type type, String defaultValue, String comment) {
        Map<String, Property> cat = categories.computeIfAbsent(category, k -> new LinkedHashMap<>());
        Property existing = cat.get(key);
        if (existing != null) return existing;

        String loaded = loadedScalars.getOrDefault(category, Collections.emptyMap()).get(key);
        Property prop = new Property(key, type, loaded != null ? loaded : defaultValue, comment);
        cat.put(key, prop);
        return prop;
    }

    private void load() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            String currentCategory = null;
            String listKey = null;
            List<String> listValues = null;
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                if (listKey != null) {
                    if (line.equals(">")) {
                        loadedLists.computeIfAbsent(currentCategory, k -> new HashMap<>())
                                .put(listKey, listValues.toArray(new String[0]));
                        listKey = null;
                        listValues = null;
                    } else {
                        listValues.add(line);
                    }
                    continue;
                }

                if (line.endsWith("{")) {
                    currentCategory = line.substring(0, line.length() - 1).trim();
                    if (currentCategory.startsWith("\"") && currentCategory.endsWith("\"")) {
                        currentCategory = currentCategory.substring(1, currentCategory.length() - 1);
                    }
                } else if (line.equals("}")) {
                    currentCategory = null;
                } else if (currentCategory != null && line.length() > 2 && line.charAt(1) == ':') {
                    String rest = line.substring(2);
                    if (rest.endsWith("<")) {
                        listKey = rest.substring(0, rest.length() - 1).trim();
                        listValues = new ArrayList<>();
                    } else {
                        int eq = rest.indexOf('=');
                        if (eq > 0) {
                            loadedScalars.computeIfAbsent(currentCategory, k -> new HashMap<>())
                                    .put(rest.substring(0, eq).trim(), rest.substring(eq + 1));
                        }
                    }
                }
            }
        } catch (IOException e) {
            Debug.error("Error reading config " + file, e);
        }
    }

    public synchronized void save() {
        StringBuilder sb = new StringBuilder();
        sb.append("# Configuration file\n\n");
        for (Map.Entry<String, Map<String, Property>> cat : categories.entrySet()) {
            sb.append(cat.getKey()).append(" {\n");
            for (Property p : cat.getValue().values()) {
                if (p.comment != null && !p.comment.isEmpty()) {
                    for (String c : p.comment.split("\n")) {
                        sb.append("    # ").append(c).append('\n');
                    }
                }
                if (p.isList) {
                    sb.append("    ").append(p.type.id).append(':').append(p.name).append(" <\n");
                    for (String v : p.getStringList()) {
                        sb.append("        ").append(v).append('\n');
                    }
                    sb.append("     >\n\n");
                } else {
                    sb.append("    ").append(p.type.id).append(':').append(p.name).append('=').append(p.value).append("\n\n");
                }
            }
            sb.append("}\n\n\n");
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Debug.error("Error saving config " + file, e);
        }
    }
}
