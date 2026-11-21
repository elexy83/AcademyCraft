package cn.academy.client.render.entity.ray;

import cn.academy.entity.IRay;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.ViewOptimize;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * Renders a glow-style ray, which always faces the player.
 * @author WeAthFolD
 */
@SuppressWarnings("unchecked")
public abstract class RendererRayBaseGlow<T extends IRay> extends LegacyEntityRender {

    public RendererRayBaseGlow(EntityRendererFactory.Context renderManager) {
        super(renderManager);
        this.shadowOpacity = 0;
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z,
                         float yaw, float partialTicks) {
        T ray = (T) entity;

        glPushMatrix();
        doTransform(ray);

        Vec3d position = ray.getRayPosition();
        // (sic: the original subtracts (x, y, y))
        Vec3d relativePosition = VecUtils.subtract(position,
                new Vec3d(x, y, y));
        glTranslated(x, y, z);

        Vec3d dir = VecUtils.toDirVector(entity, partialTicks);
        Vec3d start = VecUtils.multiply(dir, ray.getStartFix()),
            end = VecUtils.add(start, VecUtils.multiply(dir, ray.getLength() - ray.getStartFix()));

        Vec3d upDir;
        boolean firstPerson = ViewOptimize.isFirstPerson(ray);
        if (firstPerson) {
            upDir = new Vec3d(0, 1, -0.5);
        } else {
            Vec3d pt = new Vec3d(0, 0, 0);
            Vec3d perpViewDir = VecUtils.add(pt, relativePosition);
            upDir = VecUtils.crossProduct(perpViewDir, dir);
        }
        upDir = upDir.normalize();

        if (ray.needsViewOptimize()) {
            yaw = MathUtils.lerpDegree(entity.prevYaw, entity.getYaw(), partialTicks);
            Vec3d vec = ViewOptimize.getFixVector(ray);
            vec = vec.rotateY((float) ((270 - yaw) / 180 * Math.PI));
            start = VecUtils.add(start, vec);
        }

        doTransform(ray);

        draw(ray, start, end, upDir);

        glPopMatrix();
    }

    protected void doPostTransform(T ray) {}

    protected void doTransform(T ray) {}

    /**
     * Draw the ray at the origin. The ray should face the (1, 0, 0) direction.
     */
    protected void drawBoard(Vec3d start, Vec3d end, Vec3d upDir, double width) {
        width /= 2;
        Vec3d
            v1 = VecUtils.add(start, VecUtils.multiply(upDir, width)),
            v2 = VecUtils.add(start, VecUtils.multiply(upDir, -width)),
            v3 = VecUtils.add(end, VecUtils.multiply(upDir, -width)),
            v4 = VecUtils.add(end, VecUtils.multiply(upDir, width));

        cn.lambdalib2.render.legacy.GL11.setLightmapTextureCoords(240f, 240f);
        glBegin(GL_QUADS);
        RenderUtils.addVertexLegacy(v1, 0, 1);
        RenderUtils.addVertexLegacy(v2, 0, 0);
        RenderUtils.addVertexLegacy(v3, 1, 0);
        RenderUtils.addVertexLegacy(v4, 1, 1);
        glEnd();
    }

    protected abstract void draw(T ray, Vec3d start, Vec3d end, Vec3d sideDir);

    @Override
    protected Identifier getEntityTexture(Entity p_110775_1_) {
        return null;
    }

}
