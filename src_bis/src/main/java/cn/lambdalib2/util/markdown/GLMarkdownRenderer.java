/**
* Copyright (c) Lambda Innovation, 2013-2016
* This file is part of LambdaLib modding library.
* https://github.com/LambdaInnovation/LambdaLib
* Licensed under MIT, see project root for more information.
*/
package cn.lambdalib2.util.markdown;

import cn.lambdalib2.render.font.IFont;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.render.font.TrueTypeFont;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.Fragmentor;
import cn.lambdalib2.util.HudUtils;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.markdown.MarkdownParser.Attribute;
import cn.lambdalib2.util.markdown.MarkdownParser.Emphasize;
import cn.lambdalib2.util.markdown.MarkdownParser.Header;
import cn.lambdalib2.util.markdown.MarkdownParser.ListElement;
import cn.lambdalib2.util.markdown.MarkdownParser.Reference;
import cn.lambdalib2.util.markdown.MarkdownParser.Strong;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renders markdown to legacy opengl.
 * <p>
 * Port of GLMarkdownRenderer.scala. The header size table has 5 entries indexed by the header level (1 to 6), as in
 * the original (levels 5 and 6 are out of bounds, level 1 uses the second entry).
 */
public class GLMarkdownRenderer implements MarkdownRenderer {

    // Render parameters

    // List(1.0f, 1.2f, 1.4f, 1.6f, 1.8f).reverse.toArray
    public final float[] headerPrefixes = { 1.8f, 1.6f, 1.4f, 1.2f, 1.0f };

    public IFont font = TrueTypeFont.defaultFont;
    public IFont boldFont = TrueTypeFont.defaultFont;
    public IFont italicFont = TrueTypeFont.defaultFont;

    public float fontSize = 10.0f;
    public int lineSpacing = 4;
    public float widthLimit = Float.MAX_VALUE;

    public Color textColor = Colors.white();
    public Color refTextColor = Colors.fromHexColor(0xffe1c385);
    public Color refBackgroundColor = Colors.fromFloat(0.5f, 0.5f, 0.5f, 0.4f);

    public void setFonts(IFont _font, IFont _boldFont, IFont _italicFont) {
        font = _font;
        boldFont = _boldFont;
        italicFont = _italicFont;
    }

    //

    protected static class Context {
        public float x = 0.0f;
        public float y = 0.0f;
        public float lastSize = 0.0f;
        public boolean lineBegin = true;

        public boolean lineHead() {
            return x == 0.0f;
        }
    }

    protected final Context rc = new Context();

    //
    private final List<Runnable> instructions = new ArrayList<>();

    private static class TextInsr implements Runnable {

        float x;
        float y;
        IFont font;
        FontOption option;
        String txt;

        TextInsr(String _txt, float _x, float _y, IFont _font, FontOption _option) {
            x = _x;
            y = _y;
            font = _font;
            option = _option;
            txt = _txt;
        }

        @Override
        public void run() {
            font.draw(txt, x, y, option);
        }
    }

    private void insr(Runnable ins) {
        instructions.add(ins);
    }
    //

    @Override
    public void onTextContent(String text, Set<Attribute> attr) {
        IFont usedFont = font;
        float usedSize = fontSize;
        boolean listElement = false;
        Color usedColor = textColor;

        for (Attribute a : attr) {
            if (a instanceof ListElement) {
                if (rc.lineBegin) {
                    listElement = true;
                }
            } else if (a instanceof Header header) {
                usedSize = fontSize * headerPrefixes[header.level()];
                if (header.level() <= 3) {
                    usedFont = boldFont;
                }
            } else if (a instanceof Emphasize) {
                usedFont = italicFont;
            } else if (a instanceof Strong) {
                usedFont = boldFont;
            } else if (a instanceof Reference) {
                usedColor = refTextColor;
                if (rc.lineHead()) rc.x = usedSize;
            }
            // Ignore everything else
        }

        final FontOption option = new FontOption(usedSize, usedColor);

        final IFont sizeFont = usedFont;
        List<String> lines = Fragmentor.toMultiline(text, new Fragmentor.IFontSizeProvider() {
            @Override
            public double getCharWidth(int chr) {
                return sizeFont.getCharWidth(chr, option);
            }

            @Override
            public double getTextWidth(String str) {
                return sizeFont.getTextWidth(str, option);
            }
        }, rc.x, widthLimit);

        if (listElement) {
            final float dotSize = usedSize * 0.2f;
            float indent = usedSize * 1.2f;
            rc.x = indent;
            final float x = rc.x;
            final float y = rc.y;
            final float size = usedSize;
            insr(() -> {
                GL11.glColor4f(1, 1, 1, 1);
                HudUtils.colorRect(x, y + size / 2 - dotSize / 2, dotSize, dotSize);
            });
            rc.x += dotSize * 2;
        }

        for (int i = 0; i < lines.size(); ++i) {
            String ln = lines.get(i);

            float width = usedFont.getTextWidth(ln, option);

            // Note: widthLimit * 1.2 is a magic number and this is a temporary hack.
            // should find a better way to handle line seperation.
            if (i != 0 || width + rc.x > widthLimit * 1.2) {
                newline(true);
            }

            rc.lastSize = option.fontSize;

            insr(new TextInsr(ln, rc.x, rc.y, usedFont, option));
            rc.x += width;
        }
    }

    private void newline(boolean continue_) {
        rc.x = 0.0f;
        if (continue_) {
            rc.y += rc.lastSize;
        } else {
            rc.y += rc.lastSize + lineSpacing;
            rc.lastSize = 0;
        }

        rc.lineBegin = !continue_;
    }

    @Override
    public void onNewline() {
        newline(false);
    }

    @Override
    public void onTag(String name, Map<String, String> attr) {
        if (name.equals("img")) {
            final Identifier src = Identifier.of(require(attr, "src"));
            String hover = attr.get("hover");
            float scale = attr.containsKey("scale") ? Float.parseFloat(attr.get("scale")) : 1;

            float sizeX, sizeY;
            if (attr.containsKey("width") && attr.containsKey("height")) {
                sizeX = Float.parseFloat(attr.get("width")) * scale;
                sizeY = Float.parseFloat(attr.get("height")) * scale;
            } else {
                RenderUtils.loadTexture(src);
                float twidth = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
                float theight = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);

                sizeX = twidth * scale;
                sizeY = theight * scale;
            }

            if (sizeX + rc.x > widthLimit) {
                scale = (widthLimit - rc.x) / sizeX;
                sizeX = sizeX * scale;
                sizeY = sizeY * scale;
            }

            final float x = rc.x;
            final float y = sizeY >= rc.lastSize ? rc.y : rc.y + rc.lastSize - sizeY;
            final float w = sizeX, h = sizeY;
            insr(() -> {
                RenderUtils.loadTexture(src);
                GL11.glColor4f(1, 1, 1, 1);
                HudUtils.rect(x, y, w, h);
            });

            float newY = rc.y + Math.max(0f, sizeY - fontSize);
            // Take all contents rendered in same line previously and alter their position
            // Note that this will be buggy when multiple images are introduced.
            // Maybe we should introduce line number to make this easy to proccess?
            for (int i = instructions.size() - 2; i >= 0; --i) {
                Runnable r = instructions.get(i);
                if (!(r instanceof TextInsr)) {
                    break;
                }
                TextInsr t = (TextInsr) r;
                if (t.y == rc.y) {
                    t.y = newY;
                }
            }

            rc.x += sizeX;
            rc.y = newY;
            rc.lastSize = fontSize;
        }
        // Ignore
    }

    /** scala Map#apply: fails on a missing key. */
    protected static String require(Map<String, String> attr, String key) {
        String ret = attr.get(key);
        if (ret == null) {
            throw new java.util.NoSuchElementException("key not found: " + key);
        }
        return ret;
    }

    public void render() {
        for (Runnable r : instructions) {
            r.run();
        }
    }

    public float getMaxHeight() {
        return rc.y + fontSize;
    }

}
