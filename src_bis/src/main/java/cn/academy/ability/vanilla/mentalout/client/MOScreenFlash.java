package cn.academy.ability.vanilla.mentalout.client;

import cn.lambdalib2.auxgui.AuxGui;
import cn.lambdalib2.auxgui.AuxGuiHandler;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.ScaledResolution;

/**
 * The screen of a player caught by Exterior (client only): like the frame of the anime when Misaki clicks her remote,
 * the image flashes twice in negative, then fades from a white light.
 */
public class MOScreenFlash extends AuxGui {

    private static MOScreenFlash current;

    private final double start = GameTimer.getTime();

    private MOScreenFlash() {}

    /** Flashes the screen (again from the start if it is already flashing). */
    public static void flash() {
        if (current != null && !current.disposed) {
            current.dispose();
        }
        current = new MOScreenFlash();
        AuxGuiHandler.register(current);
    }

    @Override
    public void draw(ScaledResolution sr) {
        double t = GameTimer.getTime() - start;
        if (t > 0.75) {
            dispose();
            return;
        }
        double w = sr.getScaledWidth_double(), h = sr.getScaledHeight_double();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        if (t < 0.07 || t > 0.12 && t < 0.2) {
            // white drawn as one minus the destination: the image in negative
            GL11.glBlendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ZERO);
            GL11.glColor4f(1, 1, 1, 1);
            quad(w, h);
        } else if (t >= 0.2) {
            double f = 1 - (t - 0.2) / 0.55;
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 0.97f, 0.88f, (float) (0.6 * f * f));
            quad(w, h);
        }
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void quad(double w, double h) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2d(0, 0);
        GL11.glVertex2d(0, h);
        GL11.glVertex2d(w, h);
        GL11.glVertex2d(w, 0);
        GL11.glEnd();
    }

}
