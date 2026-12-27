package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.HydroMotion.V3;
import cn.academy.ability.vanilla.hydrohand.entity.EntityTyphoon;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static cn.academy.ability.vanilla.hydrohand.HydroMotion.*;

/**
 * Draws a Typhoon (8A, animatic2.py spout()): a waterspout of nine bands of the chosen water climbing from the ground
 * and turning, their flow running upwards, a ring of foam at its foot, spray thrown off its foot and its top. The
 * sheet's spout (7.5 high) is scaled by the typhoon's radius (3 there). It starts when the currents get there and
 * thins away in its last 1.5 s.
 */
public class TyphoonRender extends LegacyEntityRender<EntityTyphoon> {

    static final double W8 = 2.6, H8 = 7.5, SPRAY = 0.03;

    public TyphoonRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityTyphoon e, double x, double y, double z, float yaw, float partialTicks) {
        double t = (e.age + partialTicks - e.delay()) / 20.0, end = EntityTyphoon.DURATION / 20.0;
        if (t < 0 || t > end) {
            return;
        }
        double sc = e.radius() / 3.0, fade = 1 - ease((t - (end - 1.5)) / 1.5);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Water.Sink s = new Water.Sink(e.getLerpedPos(partialTicks), currentLight);
        V3 c = Currents.sheet(e.getLerpedPos(partialTicks));
        spout(s, c, t, sc, fade);
        foamFoot(s, c, t, sc, fade);
        spray(s, c, t, sc, end);
        s.flush(currentVertexConsumers, GL11.getMatrices().peek().getPositionMatrix());
        GL11.glPopMatrix();
    }

    private static void spout(Water.Sink s, V3 c, double t, double sc, double fade) {
        double H = H8 * sc, g = ease(t / 0.5) * fade, h = H * ease(t / 1.1);
        if (h < 0.15 * sc || g < 0.02) {
            return;
        }
        double phase = W8 * t;
        Random rnd = new Random(1);
        for (int k = 0; k < 9; ++k) {
            double ph = TAU * k / 9 + (rnd.nextDouble() * 0.4 - 0.2);
            double lo = (0.1 + 0.8 * rnd.nextDouble()) * sc, hi = H - 1.2 * rnd.nextDouble() * sc, top = Math.min(hi, h);
            if (top < lo + 0.15 * sc) {
                continue;
            }
            int n = 72;
            List<V3> pts = new ArrayList<>(n + 1);
            for (int i = 0; i <= n; ++i) {
                double zz = lo + (top - lo) * i / n, a = ph + TAU * 1.3 * (zz - lo) / (hi - lo) + phase;
                double r = (0.8 + 2.2 * Math.pow(zz / H, 1.4)) * sc;
                pts.add(c.add(r * Math.cos(a), r * Math.sin(a), zz));
            }
            boolean climbing = top < hi;
            double l0 = lo, t0 = top;
            s.tube(pts, u -> {
                double zz = l0 + (t0 - l0) * u;
                double w = (0.25 + 0.30 * zz / H) * (smooth(0.0, 0.08, u) * 0.8 + 0.2) * sc;
                return g * w * (1 - (climbing ? 0.6 : 0.5) * smooth(0.88, 1.0, u));
            }, Water.L_ROPE, 14, 0.18, 0.05, k, true, 0.3, -1.2 * t, Water.UP, Water.WHITE, 1);
        }
    }

    private static void foamFoot(Water.Sink s, V3 c, double t, double sc, double fade) {
        double g = ease(t / 0.6) * fade;
        if (g < 0.05) {
            return;
        }
        Random rnd = new Random(2);
        for (int k = 0; k < 90; ++k) {
            double a = TAU * (k + rnd.nextDouble() * 0.8 - 0.4) / 90 + W8 * 0.8 * t;
            double r = (0.7 + 0.8 * rnd.nextDouble()) * sc, zz = 0.35 * rnd.nextDouble() * sc;
            double size = (0.06 + 0.07 * rnd.nextDouble()) * (0.8 + 0.2 * Math.sin(6 * t + 2 * k)) * sc;
            s.ball(c.add(r * Math.cos(a), r * Math.sin(a), zz + 0.04 * sc * Math.sin(5 * t + k)), size * g);
        }
    }

    /** Spray thrown off its foot (from 0.2 s) and its top (from 1.1 s), every 0.03 s, falling. */
    private static void spray(Water.Sink s, V3 c, double t, double sc, double end) {
        List<double[]> base = new ArrayList<>(), top = new ArrayList<>();
        double vs = Math.sqrt(sc), H = H8 * sc;
        int i0 = (int) Math.max(0, Math.floor((t - 1.0 - 0.2) / SPRAY)), i1 = (int) Math.floor((t - 0.2) / SPRAY);
        for (int i = i0; i <= i1; ++i) {
            double te = 0.2 + SPRAY * i;
            if (te > end - 1.5) {
                break;
            }
            Random rnd = new Random(i * 7919L + 13);
            double a = rnd.nextDouble() * TAU;
            V3 radial = v(Math.cos(a), Math.sin(a), 0), tang = v(-Math.sin(a), Math.cos(a), 0);
            V3 p = c.add(radial, 1.2 * sc).add(0, 0, 0.3 * sc);
            V3 vel = radial.mul(2 + 2 * rnd.nextDouble()).add(tang, 2 + 2 * rnd.nextDouble()).add(0, 0, 1 + 2 * rnd.nextDouble()).mul(vs);
            base.add(new double[] { te, p.x, p.y, p.z, vel.x, vel.y, vel.z, (0.03 + 0.03 * rnd.nextDouble()) * sc });
            if (te > 1.1) {
                a = rnd.nextDouble() * TAU;
                radial = v(Math.cos(a), Math.sin(a), 0);
                tang = v(-Math.sin(a), Math.cos(a), 0);
                p = c.add(radial, 2.9 * sc).add(0, 0, H - 0.3 * sc);
                vel = radial.mul(1.5 + 1.5 * rnd.nextDouble()).add(tang, 3).add(0, 0, -0.5 + 1.5 * rnd.nextDouble()).mul(vs);
                top.add(new double[] { te, p.x, p.y, p.z, vel.x, vel.y, vel.z, (0.04 + 0.03 * rnd.nextDouble()) * sc });
            }
        }
        s.particles(base, t, 0.8, c.z);
        s.particles(top, t, 1.0, c.z);
    }

}
