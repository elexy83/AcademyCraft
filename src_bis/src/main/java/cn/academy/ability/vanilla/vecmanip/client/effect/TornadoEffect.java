package cn.academy.ability.vanilla.vecmanip.client.effect;

import cn.academy.Resources;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

import static cn.academy.util.ImprovedNoise.noise;
import static cn.lambdalib2.render.legacy.GL11.*;
import static cn.lambdalib2.util.RandUtils.RNG;
import static cn.lambdalib2.util.RandUtils.ranged;

/**
 * class TornadoEffect + object TornadoRenderer of TornadoEffect.scala (client only).
 */
public class TornadoEffect {

    /** object TornadoEffect_ */
    static final int divide = 40;

    public static class Ring {
        public final double y;
        public final double width;
        public final double phase;
        public final double sizeScale;

        Ring(double y, double width, double phase, double sizeScale) {
            this.y = y;
            this.width = width;
            this.phase = phase;
            this.sizeScale = sizeScale;
        }
    }

    public final double ht;
    public final double sz;
    public final double density;
    public final double dscale;

    private final List<Ring> rings = new ArrayList<>();
    private final double timeOffest = RNG.nextDouble() * 20;

    public double alpha = 1.0;

    public TornadoEffect(double ht, double sz) {
        this(ht, sz, 1.0, 1.0);
    }

    public TornadoEffect(double ht, double sz, double density, double dscale) {
        this.ht = ht;
        this.sz = sz;
        this.density = density;
        this.dscale = dscale;

        double accum = 0.0;
        double stdstep = ht / divide;
        while (accum < ht) {
            accum += stdstep * (1.0 + RNG.nextGaussian() * 0.2);

            if (RNG.nextDouble() < density) {
                rings.add(new Ring(accum, stdstep * ranged(1.8, 2.2), RNG.nextDouble() * 360, ranged(0.9, 1.2)));

                if (RNG.nextDouble() < 0.35) {
                    rings.add(new Ring(accum, stdstep * ranged(1.8, 2.2), RNG.nextDouble() * 360, ranged(1.2, 1.7)));
                }
            }
        }
    }

    public double time() {
        return GameTimer.getTime() * 4.0 - timeOffest;
    }

    public List<Ring> getRings() {
        return rings;
    }

    /** object TornadoRenderer */
    public static final class TornadoRenderer {

        private TornadoRenderer() {}

        static final Identifier texture = Resources.getTexture("effects/tornado_ring");

        static final int div = 20;
        static final double uStep = 1.0 / div;
        static final double pi2 = Math.PI * 2;
        /** Vector2d(sin, cos) */
        static final double[][] circleData = new double[div][];

        static {
            for (int x = 0; x < div; ++x) {
                double rad = (double) x / div * pi2;
                circleData[x] = new double[] { Math.sin(rad), Math.cos(rad) };
            }
        }

        private static void calcdx(double ny, double tinput, double[] target) {
            double t = tinput * 0.1;
            target[0] = noise(ny, t) * (0.3 + Math.pow(ny * 2, 1.4));
            target[1] = noise(ny, t, 1) * (0.3 + Math.pow(ny * 2, 1.4));
        }

        private static double r(double ny, double t) {
            return (0.5 + 0.3 * noise(ny, 0.2 * t)) + 0.5 * Math.pow(1.5 * ny, 2) + noise(ny);
        }

        private static double rot(double ny, double t) {
            return 0.1 * (1 + 0.5 * ny) * t;
        }

        private static void drawRing(double y, double w, double[] vdx, double r, double rot) {
            double dx = vdx[0];
            double dz = vdx[1];

            for (int idx = 0; idx < div; ++idx) {
                double[] v0 = circleData[idx];
                double[] v1 = circleData[(idx + 1) % div];

                double x0 = v0[0] * r;
                double z0 = v0[1] * r;
                double x1 = v1[0] * r;
                double z1 = v1[1] * r;

                double y0 = y + w / 2;
                double y1 = y - w / 2;
                double u0 = uStep * idx - rot;
                double u1 = u0 + uStep;
                glTexCoord2d(u0, 0);
                glNormal3d(x0, y0, 0);
                glVertex3d(x0 + dx, y0, z0 + dz);

                glTexCoord2d(u0, 1);
                glVertex3d(x0 + dx, y1, z0 + dz);

                glTexCoord2d(u1, 1);
                glVertex3d(x1 + dx, y1, z1 + dz);

                glTexCoord2d(u1, 0);
                glVertex3d(x1 + dx, y0, z1 + dz);
            }
        }

        public static void doRender(TornadoEffect eff) {
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            RenderUtils.loadTexture(texture);
            glPushMatrix();

            glDepthMask(false);
            glDisable(GL_CULL_FACE);
            glColor4d(1, 1, 1, eff.alpha * 0.7);
            glBegin(GL_QUADS);

            double[] vdx = { 0.0, 0.0 };

            double time = eff.time();
            for (Ring ring : eff.getRings()) {
                double ny = ring.y / eff.ht;
                calcdx(ny, time, vdx);
                vdx[0] = vdx[0] * eff.sz * eff.dscale;
                vdx[1] = vdx[1] * eff.sz * eff.dscale;
                double vr = r(ny, time) * eff.sz * ring.sizeScale;
                drawRing(ring.y, ring.width, vdx, vr, rot(ny, time) + ring.phase);
            }

            glEnd();
            glColor4f(1, 1, 1, 1);
            glEnable(GL_CULL_FACE);
            glDepthMask(true);
            glPopMatrix();
        }

    }

}
