package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.client.Flakes.Rand;
import cn.academy.ability.vanilla.darkmatter.entity.EntityMatterSphere;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the thrown sphere of Matter Sphere (client only), third version: line B of POWER_DESIGN.md § 10 as the approved
 * clip draws it (6A, tools/darkmatter/animatic.py sph_frame): the ball of flakes turning in three arms, formed (as
 * WingsRender held it), in its light; a wake of flakes for half a second and a speed line behind it.
 */
public class MatterSphereRender extends LegacyEntityRender<EntityMatterSphere> {

    /** The ball's radius once formed (WingsRender: 0.15 + 0.4). */
    private static final double RADIUS = 0.55;

    private final Matter.Sink sink = new Matter.Sink();
    private final Map<EntityMatterSphere, Wake> memory = new WeakHashMap<>();
    private final double[] line = new double[3 * 13];

    /** The flakes a sphere leaves behind. */
    private static final class Wake {
        final Flakes flakes = new Flakes(700);
        final Rand rnd;
        double last = Double.NaN;

        Wake(long seed) {
            rnd = new Rand(seed);
        }
    }

    public MatterSphereRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityMatterSphere e, double x, double y, double z, float yaw, float partialTicks) {
        double time = Matter.clock.getAsDouble(), u = (e.age + partialTicks) / 20.0;
        Wake w = memory.computeIfAbsent(e, k -> new Wake(977L * k.getId() + 3));
        double dt = Double.isNaN(w.last) ? 0 : Math.max(0, Math.min(0.5, time - w.last));
        w.last = time;
        w.flakes.step(dt);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y + e.getHeight() / 2, z);
        Vec3d c = e.getLerpedPos(partialTicks).add(0, e.getHeight() / 2, 0);
        Matter.Sink s = sink.begin(c, time);
        Vec3d v = e.getVelocity();               // blocks a tick
        double speed = v.length();
        // the wake: flakes off the ball for half a second
        if (u < 0.5) {
            for (int q = 0, n = w.rnd.count(900, Math.max(0, Math.min(u, 0.5) - Math.max(u - dt, 0))); q < n; ++q) {
                double dx = w.rnd.gauss(), dy = w.rnd.gauss(), dz = w.rnd.gauss(), l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (l < 1e-9) {
                    continue;
                }
                dx /= l;
                dy /= l;
                dz /= l;
                double r = RADIUS * w.rnd.uniform(0.6, 1.0), sp = w.rnd.uniform(0.1, 0.5);
                w.flakes.add(c.x + dx * r, c.y + dy * r, c.z + dz * r, dx * sp, dy * sp, dz * sp, w.rnd, 0.4, 0.9, 0.012,
                        0.028, 1.8, Matter.ground);
            }
        }
        s.ball(0, 0, 0, RADIUS, Double.NaN, 1, null, null);
        // a speed line behind it: where it was over the last 0.08 s (1.6 ticks)
        if (u < 0.4 && speed > 0.05) {
            for (int q = 0; q <= 12; ++q) {
                double back = 1.6 * (1 - q / 12.0);
                line[3 * q] = -v.x * back;
                line[3 * q + 1] = -v.y * back;
                line[3 * q + 2] = -v.z * back;
            }
            s.rampStreak(line, 13, 0.05, (float) (0.8 * (1 - u / 0.4)));
        }
        s.flakes(w.flakes);
        s.flush(currentVertexConsumers, GL11.getMatrices().peek().getPositionMatrix());
        GL11.glPopMatrix();
    }

}
