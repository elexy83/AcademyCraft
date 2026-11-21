package cn.lambdalib2.util.entityx.handlers;

import cn.lambdalib2.util.*;
import cn.lambdalib2.util.entityx.MotionHandler;
import cn.lambdalib2.util.entityx.event.CollideEvent;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

import java.util.function.Predicate;

/**
 * Port of LambdaLib2 Rigidbody: simple motion integration with collision events.
 */
public class Rigidbody extends MotionHandler {

    public double gravity = 0.00; //block/tick^2
    public double linearDrag = 1.0;
    public Predicate<Entity> entitySel;
    public IBlockSelector blockFil = BlockSelectors.filNormal;

    public boolean accurateCollision = false;

    @Override
    public String getID() {
        return "Rigidbody";
    }

    @Override
    public void onStart() {}

    @Override
    public void onUpdate() {
        Entity target = getTarget();
        Vec3d m = target.getVelocity();

        RayTraceResult result = null;
        if (accurateCollision) {
            float hw = target.getWidth() / 2, hh = target.getHeight();
            Vec3d[] points = {
                    new Vec3d(target.getX() - hw, target.getY(), target.getZ() - hw),
                    new Vec3d(target.getX() - hw, target.getY(), target.getZ() + hw),
                    new Vec3d(target.getX() + hw, target.getY(), target.getZ() + hw),
                    new Vec3d(target.getX() + hw, target.getY(), target.getZ() - hw),
                    new Vec3d(target.getX() - hw, target.getY() + hh, target.getZ() - hw),
                    new Vec3d(target.getX() - hw, target.getY() + hh, target.getZ() + hw),
                    new Vec3d(target.getX() + hw, target.getY() + hh, target.getZ() + hw),
                    new Vec3d(target.getX() + hw, target.getY() + hh, target.getZ() - hw),
            };
            Vec3d motion = new Vec3d(m.x, m.y, m.z);
            // Original behaviour kept: Raytrace.perform never returns null (a miss is a MISS result), so the loop
            // always stops after the first corner (-hw, 0, -hw).
            for (Vec3d vec : points) {
                Vec3d next = VecUtils.add(vec, motion);
                if ((result = Raytrace.perform(target.getWorld(), vec, next, entitySel, blockFil)) != null)
                    break;
            }
        } else {
            Vec3d cur = new Vec3d(target.getX(), target.getY(), target.getZ()),
                    next = new Vec3d(target.getX() + m.x, target.getY() + m.y, target.getZ() + m.z);
            result = Raytrace.perform(target.getWorld(), cur, next, entitySel, blockFil);
        }

        if (result != null && result.typeOfHit != RayTraceResult.Type.MISS) {
            getEntityX().postEvent(new CollideEvent(result)); //Let the event handlers do the actual job.
        }

        // (event handlers may have changed the motion)
        m = target.getVelocity();
        double mx = m.x, my = m.y - gravity, mz = m.z;
        mx *= linearDrag;
        my *= linearDrag;
        mz *= linearDrag;
        target.setVelocity(mx, my, mz);

        target.lastRenderX = target.prevX = target.getX();
        target.lastRenderY = target.prevY = target.getY();
        target.lastRenderZ = target.prevZ = target.getZ();
        target.setPosition(target.getX() + mx, target.getY() + my, target.getZ() + mz);
    }

}
