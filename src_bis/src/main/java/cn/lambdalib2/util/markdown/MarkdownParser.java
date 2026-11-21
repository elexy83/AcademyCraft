/**
* Copyright (c) Lambda Innovation, 2013-2016
* This file is part of LambdaLib modding library.
* https://github.com/LambdaInnovation/LambdaLib
* Licensed under MIT, see project root for more information.
*/
package cn.lambdalib2.util.markdown;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Simple markdown dialect parser that uses recursion and regex heavily :-) Current supported syntax as follows:
 *
 *   * Header: 1~6 `#`s followed by text
 *   * List element: `*` followed by a ` ` followed by text
 *   * Emphasize: `**` followed by text followed by `**`
 *   * Strong: `__` followed by text followed by `__`
 *
 * Above are rules that works on texts. Anything that are not text are treated as **tags**. Currently you can specify
 * tag in two ways:
 *
 *   * Inline tag: `![tag_name attr1=val1 attr2=val2 ...]`
 *     - You can wrap the value name with quotes to avoid parse interrupting.
 *   * Image tag: `![hover](url)`
 *     - Which is directly translated to `![image src=<url> hover=<hover>`.
 *
 * After parsing, the elements are passed to the `MarkdownRenderer` instructively.
 * <p>
 * Port of MarkdownParser.scala (the scala regex extractors match the whole string: Matcher#matches).
 */
public final class MarkdownParser {

    private MarkdownParser() {}

    public interface Attribute {}
    public record ListElement() implements Attribute {}
    public record Header(int level) implements Attribute {}
    public record Emphasize() implements Attribute {}
    public record Strong() implements Attribute {}
    public record Reference() implements Attribute {}

    public interface Instruction {}
    public record Tag(String name, Map<String, String> attrs) implements Instruction {}
    public record Text(String text, Set<Attribute> attrs) implements Instruction {}

    public static void accept(String content, MarkdownRenderer target) {
        for (String ln : lines(content)) {
            parseLine(ln, target);
        }
    }

    /** scala StringLike#lines: split after LF / FF, the line ends ("\n", "\r\n", "\f") stripped. */
    private static List<String> lines(String content) {
        List<String> ret = new ArrayList<>();
        int len = content.length();
        int index = 0;
        while (index < len) {
            int start = index;
            while (index < len && !isLineBreak(content.charAt(index))) index += 1;
            index += 1;
            String line = content.substring(start, Math.min(index, len));
            ret.add(stripLineEnd(line));
        }
        return ret;
    }

    private static boolean isLineBreak(char c) {
        return c == '\n' || c == '\f';
    }

    private static String stripLineEnd(String s) {
        int len = s.length();
        if (len == 0) return s;
        char last = s.charAt(len - 1);
        if (isLineBreak(last))
            return s.substring(0, (last == '\n' && len >= 2 && s.charAt(len - 2) == '\r') ? len - 2 : len - 1);
        return s;
    }

    private static void parseLine(String ln, MarkdownRenderer target) {
        Set<Attribute> attributes = new LinkedHashSet<>();
        if (ln.startsWith("#")) {
            int sharps = 0;
            while (sharps < ln.length() && ln.charAt(sharps) == '#') ++sharps;
            int level = Math.min(6, sharps);
            attributes.add(new Header(level));
            String rest = ln.substring(sharps);
            int i = 0;
            while (i < rest.length() && rest.charAt(i) == ' ') ++i;
            processSpan(rest.substring(i), attributes, target);
            target.onNewline();
        } else if (ln.startsWith("* ")) {
            attributes.add(new ListElement());
            processSpan(ln.substring(2), attributes, target);
            target.onNewline();
        } else if (ln.startsWith("> ")) {
            attributes.add(new Reference());
            processSpan(ln.substring(2), attributes, target);
            // target.onNewline()
        } else {
            processSpan(ln, attributes, target);
        }
    }

    static final Pattern star = Pattern.compile("(.*)\\*\\*(.*)");
    static final Pattern underscore = Pattern.compile("(.*)__(.*)");
    static final Pattern image = Pattern.compile("(.*)!\\[([^\\[\\]]*)\\]\\(([^\\(\\)]+)\\)(.*)");
    static final Pattern inlineTag = Pattern.compile("(.*)!\\[([^\\[\\]]+)\\](.*)");

    private static void processSpan(String ln, Set<Attribute> attrs, MarkdownRenderer target) {
        List<Instruction> list = parseSpan(ln, attrs);
        if (list.isEmpty()) {
            target.onNewline();
        } else {
            for (Instruction ins : list) {
                if (ins instanceof Text text) {
                    target.onTextContent(text.text(), text.attrs());
                } else if (ins instanceof Tag tag) {
                    target.onTag(tag.name(), tag.attrs());
                }
            }
        }
    }

    static final Pattern stringProperty = Pattern.compile(" *([^=]+)= *\"([^\"]+)\"(.*)");
    static final Pattern property = Pattern.compile(" *([^=]+)= *([^ =]+)(.*)");

    private static Tag parseTag(String content) {
        int rwind = content.indexOf(' ');
        int ind = rwind == -1 ? content.length() : rwind;

        return new Tag(content.substring(0, ind), parseProperties(content.substring(ind), new LinkedHashMap<>()));
    }

    private static Map<String, String> parseProperties(String rest, Map<String, String> prev) {
        Matcher m = stringProperty.matcher(rest);
        if (m.matches()) {
            prev.put(m.group(1).trim(), m.group(2).trim());
            return parseProperties(m.group(3), prev);
        }
        m = property.matcher(rest);
        if (m.matches()) {
            prev.put(m.group(1).trim(), m.group(2).trim());
            return parseProperties(m.group(3), prev);
        }
        return prev;
    }

    private static List<Instruction> parseSpan(String line, Set<Attribute> baseattr) {
        List<Instruction> ret = new ArrayList<>();

        Matcher m = image.matcher(line);
        if (m.matches()) {
            ret.addAll(parseSpan(m.group(1), baseattr));
            Map<String, String> attrs = new LinkedHashMap<>();
            attrs.put("hover", m.group(2));
            attrs.put("src", m.group(3));
            ret.add(new Tag("img", attrs));
            ret.addAll(parseSpan(m.group(4), baseattr));
            return ret;
        }

        m = inlineTag.matcher(line);
        if (m.matches()) {
            ret.addAll(parseSpan(m.group(1), baseattr));
            ret.add(parseTag(m.group(2)));
            ret.addAll(parseSpan(m.group(3), baseattr));
            return ret;
        }

        // case star(star(prev, content), rest)
        m = star.matcher(line);
        if (m.matches()) {
            Matcher m2 = star.matcher(m.group(1));
            if (m2.matches()) {
                ret.addAll(parseSpan(m2.group(1), baseattr));
                ret.add(new Text(m2.group(2), with(baseattr, new Emphasize())));
                ret.addAll(parseSpan(m.group(2), baseattr));
                return ret;
            }
        }

        // case underscore(underscore(prev, content), rest)
        m = underscore.matcher(line);
        if (m.matches()) {
            Matcher m2 = underscore.matcher(m.group(1));
            if (m2.matches()) {
                ret.addAll(parseSpan(m2.group(1), baseattr));
                ret.add(new Text(m2.group(2), with(baseattr, new Strong())));
                ret.addAll(parseSpan(m.group(2), baseattr));
                return ret;
            }
        }

        if (!line.isEmpty()) {
            ret.add(new Text(line, baseattr));
        }
        return ret;
    }

    /** baseattr + attr */
    private static Set<Attribute> with(Set<Attribute> base, Attribute attr) {
        Set<Attribute> ret = new LinkedHashSet<>(base);
        ret.add(attr);
        return ret;
    }

}
