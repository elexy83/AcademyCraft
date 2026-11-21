package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.Resources;
import cn.lambdalib2.auxgui.AuxGui;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.HudUtils;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.ScaledResolution;
import net.minecraft.util.Identifier;

import java.util.function.DoubleSupplier;

/**
 * The incantation of a Mental Out skill (client only), in the spirit of AcademyCraft's charging HUD (Body Intensify):
 * a golden vignette that grows with the incantation and a ring around the crosshair that fills up; once complete,
 * stars orbit the ring. Casting makes the ring burst, cancelling fades it out.
 */
public class MOIncantationHUD extends AuxGui {

    private static final Identifier MASK = Resources.getTexture("effects/mo_mask");
    private static final Identifier RING = Resources.getTexture("effects/ripple");
    private static final Identifier STAR = Resources.getTexture("effects/mo_star");

    private static final double RING_SIZE = 34, CAST_TIME = 0.4, CANCEL_TIME = 0.2;

    private final DoubleSupplier progress;
    private double endTime = -1;
    private boolean cast;
    private double readyTime = -1;

    public MOIncantationHUD(DoubleSupplier progress) {
        this.progress = progress;
    }

    /** Ends the HUD: burst if the skill was cast, fade out otherwise. */
    public void end(boolean cast) {
        if (endTime < 0) {
            endTime = GameTimer.getTime();
            this.cast = cast;
        }
    }

    @Override
    public void draw(ScaledResolution sr) {
        double width = sr.getScaledWidth_double(), height = sr.getScaledHeight_double();
        double now = GameTimer.getTime();
        double p = Math.max(0, Math.min(1, progress.getAsDouble()));
        double alpha, scale = 1, flash = 0;
        if (endTime >= 0) {
            double dt = now - endTime;
            double dur = cast ? CAST_TIME : CANCEL_TIME;
            if (dt >= dur) {
                dispose();
                return;
            }
            alpha = 1 - dt / dur;
            if (cast) {
                p = 1;
                scale = 1 + 0.9 * dt / dur;
                flash = alpha;
            }
        } else {
            alpha = Math.min(1, getTimeActive() / 0.15);
        }
        boolean ready = p >= 1;
        if (ready && readyTime < 0) {
            readyTime = now;
        }

        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);

        // Golden vignette
        GL11.glColor4d(1.0, 0.76, 0.24, alpha * (0.25 + 0.6 * p) + 0.35 * flash);
        RenderUtils.loadTexture(MASK);
        HudUtils.rect(0, 0, width, height);

        double cx = width / 2, cy = height / 2, size = RING_SIZE * scale, rad = size / 2;
        RenderUtils.loadTexture(RING);

        // Ring track
        GL11.glColor4d(1.0, 0.85, 0.45, 0.16 * alpha);
        HudUtils.rect(cx - rad, cy - rad, size, size);

        // Progress: a fan from the center reveals the ring clockwise from the top
        double pulse = ready ? 0.75 + 0.25 * Math.sin((now - readyTime) * 9) : 1;
        GL11.glColor4d(1.0, 0.8, 0.3, 0.95 * alpha * pulse);
        int segments = Math.max(2, (int) Math.ceil(72 * p));
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glTexCoord2d(0.5, 0.5);
        GL11.glVertex2d(cx, cy);
        for (int i = 0; i <= segments; ++i) {
            double ang = -Math.PI / 2 + Math.PI * 2 * p * i / segments;
            double c = Math.cos(ang), s = Math.sin(ang);
            GL11.glTexCoord2d(0.5 + 0.5 * c, 0.5 + 0.5 * s);
            GL11.glVertex2d(cx + rad * c, cy + rad * s);
        }
        GL11.glEnd();

        // Complete: four stars orbit the ring
        if (ready) {
            double appear = Math.min(1, (now - readyTime) / 0.2);
            RenderUtils.loadTexture(STAR);
            GL11.glColor4d(1.0, 0.92, 0.6, alpha * appear);
            for (int i = 0; i < 4; ++i) {
                double ang = (now - readyTime) * 1.8 + i * Math.PI / 2;
                double sx = cx + Math.cos(ang) * rad * 0.98, sy = cy + Math.sin(ang) * rad * 0.98;
                double ss = 9 * (0.6 + 0.4 * appear);
                HudUtils.rect(sx - ss / 2, sy - ss / 2, ss, ss);
            }
        }

        GL11.glColor4d(1, 1, 1, 1);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
    }

}
