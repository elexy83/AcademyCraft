package cn.academy.client.render.entity.ray;

import cn.academy.entity.IRay;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.ViewOptimize;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Renders a ray drawn along its local X axis.
 * @author WeAthFolD
 */
public abstract class RendererRayBaseSimple<T extends Entity> extends LegacyEntityRender<T> {

    protected RendererRayBaseSimple(EntityRendererFactory.Context renderManager) {
        super(renderManager);
        this.shadowOpacity = 0;
    }

    @Override
    public void doRender(T ent, double x, double y, double z, float yaw, float partialTicks) {
        IRay ray = (IRay) ent;

        GL11.glPushMatrix();

        double length = ray.getLength();
        double fix = ray.getStartFix();

        Vec3d vo;
        if (ray.needsViewOptimize())
            vo = ViewOptimize.getFixVector(ray);
        else
            vo = new Vec3d(0, 0, 0);
        // Rotate fix vector to world coordinate
        yaw = MathUtils.lerpDegree(ent.prevYaw, ent.getYaw(), partialTicks);
        vo = vo.rotateY(MathUtils.toRadians(270 - yaw));

        Vec3d start = new Vec3d(0, 0, 0),
            end = VecUtils.add(start, VecUtils.multiply(VecUtils.toDirVector(ent, partialTicks), length));
        start = VecUtils.add(start, vo);

        x += start.x;
        y += start.y;
        z += start.z;

        Vec3d delta = VecUtils.subtract(end, start);
        double dxzsq = delta.x * delta.x + delta.z * delta.z;
        double npitch = MathUtils.toDegrees(Math.atan2(delta.y, Math.sqrt(dxzsq)));
        double nyaw = MathUtils.toDegrees(Math.atan2(delta.x, delta.z));

        GL11.glTranslated(x, y, z);
        GL11.glRotated(-90 + nyaw, 0, 1, 0);
        GL11.glRotated(npitch, 0, 0, 1);
        GL11.glTranslated(fix, 0, 0);
        draw(ent, ray.getLength() - fix);

        GL11.glPopMatrix();
    }

    /**
     * It is suggested to ignore the entity position and draw the ray from (0, 0, 0) to (length, 0, 0).
     */
    protected abstract void draw(T entity, double suggestedLength);

    @Override
    protected Identifier getEntityTexture(T p_110775_1_) {
        return null;
    }

}
