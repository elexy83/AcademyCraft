package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidDisc;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidJavelin;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidThrown;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the thrown weapons of Liquid Shadow, modelled (client only, LiquidModel): the javelin (pointing along its
 * flight, its tip at the front of its box, drops trailing behind it, a clone's a white streak instead as in its clip;
 * planted where it fell, a little puddle where it entered the ground) and the ricochet disc (spinning in flight, its
 * hooked teeth leading; lying flat on the ground).
 */
public class ThrownRender extends LegacyEntityRender<EntityLiquidThrown> {

    /** The javelin's tip from the middle of its box. */
    private static final double TIP = 0.45;

    private static final LiquidModel.Pose POSE = new LiquidModel.Pose();

    public ThrownRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityLiquidThrown e, double x, double y, double z, float yaw, float partialTicks) {
        double time = (e.age + partialTicks) / 20.0;
        GL11.glPushMatrix();
        GL11.glTranslated(x, y + e.getHeight() / 2, z);
        LiquidShapes.Sink sink = LiquidMetal.sink(currentVertexConsumers, currentLight,
                LiquidMetal.outlineWidth(LiquidMetal.camera().length()));
        if (e instanceof EntityLiquidJavelin) {
            Vec3d dir;
            Vec3d v = e.getVelocity();
            boolean flying = !e.grounded() && v.lengthSquared() > 1e-4;
            if (flying) {
                dir = v.normalize();
            } else {
                double ry = Math.toRadians(e.getYaw()), rp = Math.toRadians(e.getPitch());
                dir = new Vec3d(Math.sin(ry) * Math.cos(rp), Math.sin(rp), Math.cos(ry) * Math.cos(rp));
            }
            double[] d = { dir.x, dir.y, dir.z };
            double back = AttachRender.JAVELIN_TIP - TIP;
            POSE.set(new double[] { -d[0] * back, -d[1] * back, -d[2] * back }, d, new double[] { 0, 1, 0 }, 1);
            sink.model(LiquidModel.get(LiquidModel.JAVELIN), POSE, null);
            if (flying && ((EntityLiquidJavelin) e).byClone()) {
                // a clone's: the white streak of its clip behind it (Flash), from a little behind its end
                double[][] trail = new double[6][];
                for (int k = 0; k < 6; ++k) {
                    double b = back + 0.95 + 0.12 * k;
                    trail[k] = new double[] { -d[0] * b, -d[1] * b, -d[2] * b };
                }
                Vector3f eye = LiquidMetal.camera();
                Flash.streak(Flash.buffer(currentVertexConsumers),
                        new Matrix4f(GL11.getMatrices().peek().getPositionMatrix()), trail, 6, 0.010, 0.0015,
                        new double[] { eye.x, eye.y, eye.z });
            } else if (flying) {
                // drops trailing behind
                for (int k = 0; k < 3; ++k) {
                    double b = back + 1.15 + 0.28 * k, wob = 0.03 * Math.sin(time * 40 + k * 2.1);
                    double[] p = { -d[0] * b + wob, -d[1] * b + wob * 0.5, -d[2] * b - wob };
                    LiquidShapes.drop(sink, p, d, 0.03 * (1 - 0.25 * k), 2.2);
                }
            } else if (dir.y < -0.2) {
                // where it entered the ground (the bottom of its box)
                double s = (-e.getHeight() / 2) / dir.y;
                if (s > 0 && s < 1.0) {
                    LiquidShapes.puddle(sink, new double[] { d[0] * s, -e.getHeight() / 2 + 0.005, d[2] * s }, 0.13, 0.02,
                            time, 0.12);
                }
            }
        } else if (e instanceof EntityLiquidDisc) {
            // it spins the way its hooked teeth point (models_b.disc: clockwise seen from its top), their tips leading
            double spin = e.grounded() ? 0.4 : -time * 30;
            POSE.set(new double[] { 0, 0, 0 }, new double[] { 0, 1, 0 },
                    new double[] { Math.sin(spin), 0, Math.cos(spin) }, 1);
            sink.model(LiquidModel.get(LiquidModel.DISC), POSE, null);
        }
        GL11.glPopMatrix();
    }

}
