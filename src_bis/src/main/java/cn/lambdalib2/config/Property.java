package cn.lambdalib2.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Minimal port of Forge's config Property (one value or a list of values, stored as strings).
 */
public class Property {

    public enum Type {
        BOOLEAN('B'), INTEGER('I'), DOUBLE('D'), STRING('S');

        final char id;

        Type(char id) {
            this.id = id;
        }

        static Type of(char c) {
            for (Type t : values()) {
                if (t.id == c) return t;
            }
            return STRING;
        }
    }

    final String name;
    final Type type;
    final boolean isList;
    String comment;
    String value;
    String[] values;

    Property(String name, Type type, String value, String comment) {
        this.name = name;
        this.type = type;
        this.isList = false;
        this.value = value;
        this.comment = comment;
    }

    Property(String name, Type type, String[] values, String comment) {
        this.name = name;
        this.type = type;
        this.isList = true;
        this.values = values;
        this.comment = comment;
    }

    public boolean getBoolean() {
        return Boolean.parseBoolean(value);
    }

    public boolean getBoolean(boolean def) {
        if ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value)) {
            return Boolean.parseBoolean(value);
        }
        return def;
    }

    public int getInt() {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public double getDouble() {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public String getString() {
        return value;
    }

    public String[] getStringList() {
        return values == null ? new String[0] : values;
    }

    public int[] getIntList() {
        List<Integer> ret = new ArrayList<>();
        for (String s : getStringList()) {
            try {
                ret.add(Integer.parseInt(s.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return ret.stream().mapToInt(Integer::intValue).toArray();
    }

    public double[] getDoubleList() {
        String[] list = getStringList();
        double[] ret = new double[list.length];
        for (int i = 0; i < list.length; ++i) {
            try {
                ret[i] = Double.parseDouble(list[i].trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return ret;
    }

    public void set(double[] v) {
        String[] s = new String[v.length];
        for (int i = 0; i < v.length; ++i) s[i] = String.valueOf(v[i]);
        values = s;
    }

    public void set(boolean v) {
        value = String.valueOf(v);
    }

    public void set(int v) {
        value = String.valueOf(v);
    }

    public void set(double v) {
        value = String.valueOf(v);
    }

    public void set(String v) {
        value = v;
    }

    public void set(String[] v) {
        values = Arrays.copyOf(v, v.length);
    }

    public String getName() {
        return name;
    }

    public boolean isIntValue() {
        if (isList || type != Type.INTEGER) return false;
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public boolean isBooleanValue() {
        return !isList && type == Type.BOOLEAN && ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value));
    }

    public boolean isDoubleValue() {
        if (isList || type != Type.DOUBLE) return false;
        try {
            Double.parseDouble(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public Type getType() {
        return type;
    }

    public boolean isList() {
        return isList;
    }
}
