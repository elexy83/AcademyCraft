package cn.academy.ability.vanilla.mentalout.client;

import cn.lambdalib2.util.GameTimer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.DoubleUnaryOperator;

/**
 * The incantation of a Mental Out skill (client only), 9B of POWER_DESIGN.md § 11 (tools/mentalout/mo_video.py,
 * hud_star; animatic.py, clip_incantation): the four-point star round the crosshair, 9 GUI pixels high each way, the
 * screen inside it darkened as an empty gauge and filled from the bottom with the incantation, in the star's two tones
 * (the lit half up and left); a white outline. Full, it flashes as the star in a mind (1.45 times its size, its tones
 * gone white, settled in 0.22 s); cast, it goes out in 0.25 s, a little smaller; cancelled, it fades in 0.2 s. Drawn
 * under the crosshair (InGameHudMixin), whose inverted colours stay over it; in third person too.
 */
public final class MOIncantationHUD {

    private static final double APPEAR = 0.15, CANCEL = 0.2, CAST = 0.25, HALF = 9;
    private static final double[] SHAPE = MindStars.outline(1, 0, 0.26, 12);

    private static MOIncantationHUD current;

    /** Its clock (s): the game's (tools/offline/draw/Mental.java gives the clips'). */
    public static DoubleSupplier clock = GameTimer::getTime;

    /** The incantation's progress (0 to 1) at a tick delta. */
    private final DoubleUnaryOperator progress;
    private final double start = clock.getAsDouble();
    private double endAt = -1, endP;
    private boolean cast;
    /** Its flash once full (MindStars' light, out at the cast). */
    private MindStars.Star flash;

    private MOIncantationHUD(DoubleUnaryOperator progress) {
        this.progress = progress;
    }

    /** A new incantation: its star replaces any other. */
    public static MOIncantationHUD start(DoubleUnaryOperator progress) {
        current = new MOIncantationHUD(progress);
        return current;
    }

    /** The incantation ends: cast (the star goes out), or cancelled (it fades). */
    public void end(boolean cast) {
        if (endAt >= 0) {
            return;
        }
        endAt = clock.getAsDouble();
        endP = Math.max(0, Math.min(1, progress.applyAsDouble(0)));
        this.cast = cast;
        if (flash != null) {
            flash.t1 = endAt;
        }
    }

    public static void draw(DrawContext ctx, float tickDelta) {
        if (current == null) {
            return;
        }
        double[] look = current.look(tickDelta);
        if (look == null) {
            current = null;
        } else if (look[1] > 0.003) {
            render(ctx, look);
        }
    }

    /** Now: { its fill (0 to 1), opacity, scale, glint }, or null once it is over. */
    public double[] look(double td) {
        double now = clock.getAsDouble();
        double a = Math.min(1, (now - start) / APPEAR), scale = 1, glint = 0, p;
        if (endAt >= 0 && !cast) {
            double v = (now - endAt) / CANCEL;
            if (v >= 1) {
                return null;
            }
            a *= 1 - v;
            p = endP;
        } else {
            p = endAt >= 0 ? endP : Math.max(0, Math.min(1, progress.applyAsDouble(td)));
            if (p >= 1 && flash == null) {
                flash = new MindStars.Star();
                flash.t0 = now;
                flash.t1 = endAt >= 0 ? endAt : 1e9;
            }
            double[] st = flash != null ? flash.at(now) : null;
            if (st != null) {
                scale = Math.max(1, st[0]); // the star is there already: it swells from its size, not from nothing
                glint = st[2];
            }
            if (endAt >= 0) {
                double v = (now - endAt) / CAST;
                if (v >= 1) {
                    return null;
                }
                scale *= 1 - 0.2 * v;
                a *= 1 - MindStars.smooth(v);
            }
        }
        return new double[] { p, a, scale, glint };
    }

    /** Where the triangles of the star go (x, y in GUI pixels, colour and opacity 0 to 1). */
    public interface Sink {
        void triangle(float x0, float y0, float x1, float y1, float x2, float y2, float r, float g, float b, float a);
    }

    private static void render(DrawContext ctx, double[] look) {
        MinecraftClient mc = MinecraftClient.getInstance();
        double gui = mc.getWindow().getScaleFactor();
        // the crosshair's centre (InGameHud#renderCrosshair: 15 px at (width - 15) / 2)
        float cx = (ctx.getScaledWindowWidth() - 15) / 2 + 7.5f, cy = (ctx.getScaledWindowHeight() - 15) / 2 + 7.5f;
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        shape((x0, y0, x1, y1, x2, y2, r, g, b, a) -> {
            bb.vertex(m, x0, y0, 0).color(r, g, b, a);
            bb.vertex(m, x1, y1, 0).color(r, g, b, a);
            bb.vertex(m, x2, y2, 0).color(r, g, b, a);
        }, cx, cy, look, gui);
        BuiltBuffer built = bb.endNullable();
        if (built != null) {
            BufferRenderer.drawWithGlobalProgram(built);
        }
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
    }

    /** The star at (cx, cy) as look has it (GUI pixels; gui: the GUI scale, real pixels per GUI pixel), in order. */
    public static void shape(Sink sink, float cx, float cy, double[] look, double gui) {
        double p = look[0], a = look[1], scale = look[2], glint = look[3];
        double h = HALF * scale;
        int n = SHAPE.length / 2;
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; ++i) {
            xs[i] = (float) (cx + SHAPE[2 * i] * h);
            ys[i] = (float) (cy - SHAPE[2 * i + 1] * h);
        }
        float[] col = MindStars.tones(0, glint);
        double fillY = cy + h - 2 * h * p; // filled below this line (GUI y goes down)
        for (int i = 0; i < n; ++i) {
            int j = (i + 1) % n;
            float[] tri = { cx, cy, xs[i], ys[i], xs[j], ys[j] };
            // the screen inside darkened: the empty gauge
            polygon(sink, tri, 0, 0, 0, (float) (0.35 * a));
            // the filled part, its lit half (up and left) and its shaded half
            List<float[]> filled = clip(tri, 0, 1, -fillY); // y >= fillY
            for (float[] poly : filled) {
                for (float[] part : clip(poly, -0.6f, -1, -(-0.6 * cx - cy))) { // 0.6 (x - cx) + (y - cy) < 0
                    polygon(sink, part, col[0], col[1], col[2], (float) (0.95 * a));
                }
                for (float[] part : clip(poly, 0.6f, 1, -(0.6 * cx + cy))) {
                    polygon(sink, part, col[3], col[4], col[5], (float) (0.95 * a));
                }
            }
        }
        // the outline
        float w = (float) (Math.max(1, Math.round(2 * gui / 3)) / gui) / 2;
        float oa = (float) (200 / 255.0 * a);
        for (int i = 0; i < n; ++i) {
            int j = (i + 1) % n;
            float dx = xs[j] - xs[i], dy = ys[j] - ys[i], len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 1e-4f) {
                continue;
            }
            float nx = -dy / len * w, ny = dx / len * w, ex = dx / len * w, ey = dy / len * w;
            float x0 = xs[i] - ex, y0 = ys[i] - ey, x1 = xs[j] + ex, y1 = ys[j] + ey;
            polygon(sink, new float[] { x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny },
                    1, 1, 1, oa);
        }
    }

    /** A convex polygon (x, y pairs) as a fan of triangles. */
    private static void polygon(Sink sink, float[] p, float r, float g, float b, float a) {
        int n = p.length / 2;
        for (int k = 1; k + 1 < n; ++k) {
            sink.triangle(p[0], p[1], p[2 * k], p[2 * k + 1], p[2 * k + 2], p[2 * k + 3], r, g, b, a);
        }
    }

    /**
     * The part of a convex polygon where ax + by + c >= 0 (Sutherland-Hodgman against one half-plane), as a list of at
     * most one polygon.
     */
    private static List<float[]> clip(float[] p, double ax, double by, double c) {
        int n = p.length / 2;
        List<float[]> out = new ArrayList<>(1);
        float[] res = new float[4 * n];
        int k = 0;
        for (int i = 0; i < n; ++i) {
            int j = (i + 1) % n;
            double di = ax * p[2 * i] + by * p[2 * i + 1] + c, dj = ax * p[2 * j] + by * p[2 * j + 1] + c;
            if (di >= 0) {
                res[k++] = p[2 * i];
                res[k++] = p[2 * i + 1];
            }
            if ((di >= 0) != (dj >= 0)) {
                double t = di / (di - dj);
                res[k++] = (float) (p[2 * i] + (p[2 * j] - p[2 * i]) * t);
                res[k++] = (float) (p[2 * i + 1] + (p[2 * j + 1] - p[2 * i + 1]) * t);
            }
        }
        if (k >= 6) {
            float[] poly = new float[k];
            System.arraycopy(res, 0, poly, 0, k);
            out.add(poly);
        }
        return out;
    }

}
