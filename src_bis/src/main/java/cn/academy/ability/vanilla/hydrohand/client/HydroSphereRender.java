package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Draws the thrown sphere of Hydro Sphere (client only): a rippling ball of water with a trail of droplets.
 */
public class HydroSphereRender extends LegacyEntityRender<EntityHydroSphere> {

    public HydroSphereRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityHydroSphere e, double x, double y, double z, float yaw, float partialTicks) {
        double time = (e.age + partialTicks) / 20.0;
        double r = EntityHydroSphere.sizeFor(e.serpents());
        WaterDraw.begin();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y + e.getHeight() / 2, z);
        Vector3f cam = WaterDraw.camera();
        Vec3d v = e.getVelocity();
        double speed = v.length();
        // Stretched a little along its flight
        WaterDraw.blob(Vec3d.ZERO, r, r, r, cam, 0.82f, time * 1.2, 0.1, time);
        if (speed > 0.05) {
            Vec3d back = v.multiply(-1 / speed);
            for (int i = 0; i < 6; ++i) {
                double f = (i + 1) / 7.0;
                Vec3d p = back.multiply(r + f * 1.6).add(
                        (WaterDraw.hash(i + e.getId()) - 0.5) * r, (WaterDraw.hash(i * 3 + e.getId()) - 0.5) * r, 0);
                WaterDraw.droplet(cam, p, 0.16 * (1 - f) + 0.05, 0.7f * (float) (1 - f));
            }
        }
        GL11.glPopMatrix();
        WaterDraw.end();
    }

}
