package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.entity.EntityAntimatterBall;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** Draws a ball of antimatter (client only): a black core in a violet halo, with a short trail. */
public class AntimatterBallRender extends LegacyEntityRender<EntityAntimatterBall> {

    public AntimatterBallRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityAntimatterBall e, double x, double y, double z, float yaw, float partialTicks) {
        double time = (e.age + partialTicks) / 20.0;
        MatterDraw.beginSoft();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y + e.getHeight() / 2, z);
        Vector3f cam = MatterDraw.camera();
        MatterDraw.additive(true);
        MatterDraw.billboard(MatterDraw.GLOW, cam, Vec3d.ZERO, 1.1, 0, 0.62f, 0.32f, 1.0f, 0.85f);
        Vec3d v = e.getVelocity();
        double speed = v.length();
        if (speed > 0.05) {
            Vec3d back = v.multiply(-1 / speed);
            for (int i = 1; i <= 4; ++i) {
                MatterDraw.billboard(MatterDraw.GLOW, cam, back.multiply(i * 0.22), 0.6 * (1 - i / 5.0), 0,
                        0.55f, 0.25f, 1.0f, 0.5f * (1 - i / 5f));
            }
        }
        MatterDraw.billboard(MatterDraw.SPARKLE, cam, Vec3d.ZERO, 0.6, time * 6, 0.9f, 0.8f, 1.0f, 0.7f);
        MatterDraw.additive(false);
        MatterDraw.billboard(MatterDraw.GLOW, cam, Vec3d.ZERO, 0.42, 0, 0.02f, 0.0f, 0.04f, 1.0f);
        GL11.glPopMatrix();
        MatterDraw.end();
    }

}
