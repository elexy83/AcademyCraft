package cn.lambdalib2.util.entityx;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/**
 * Port of LambdaLib2 MotionHandler.
 */
public abstract class MotionHandler<T extends Entity> {

    public boolean isActive = true;
    boolean isDead = false;
    T target;
    EntityX entityX;

    public MotionHandler() {}

    public abstract String getID();

    public abstract void onStart();

    public abstract void onUpdate();

    public void setDead() {
        isDead = true;
    }

    protected T getTarget() {
        return target;
    }

    protected EntityX getEntityX() {
        return entityX;
    }

    protected World world() {
        return target.getWorld();
    }

    public boolean isRemote() {
        return target.getWorld().isClient;
    }

}
