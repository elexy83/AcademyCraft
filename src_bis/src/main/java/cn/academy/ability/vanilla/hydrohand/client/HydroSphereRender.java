package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.HydroMotion.V3;
import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;

/** Draws a thrown Hydro Sphere (3D): Baba's pocket, its white bubbles inside, four drops trailing behind it. */
public class HydroSphereRender extends LegacyEntityRender<EntityHydroSphere> {

    public HydroSphereRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityHydroSphere e, double x, double y, double z, float yaw, float partialTicks) {
        double R = EntityHydroSphere.sizeFor(e.serpents());
        Vec3d pos = e.getLerpedPos(partialTicks);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Water.Sink s = new Water.Sink(pos, currentLight);
        V3 c = Currents.sheet(pos.add(0, e.getHeight() / 2, 0));
        Currents.pocket(s, c, R, GameTimer.getTime());
        Vec3d v = e.getVelocity();
        if (v.lengthSquared() > 1e-4) {
            V3 back = Currents.sheet(v).norm().mul(-1);
            for (int k = 0; k < 4; ++k) {
                s.drop(c.add(back, R + 0.12 + 0.16 * k).add(0, 0, 0.03 * k), 0.026 - 0.004 * k, back.mul(-1), 1.8);
            }
        }
        s.flush(currentVertexConsumers, GL11.getMatrices().peek().getPositionMatrix());
        GL11.glPopMatrix();
    }

}
