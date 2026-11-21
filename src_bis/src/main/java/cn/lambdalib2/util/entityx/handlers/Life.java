package cn.lambdalib2.util.entityx.handlers;

import cn.lambdalib2.util.entityx.MotionHandler;

/**
 * Port of LambdaLib2 Life: kills the entity after the given number of ticks.
 */
public class Life extends MotionHandler {

    public int ticks;

    public Life(int ticks) {
        this.ticks = ticks;
    }

    @Override
    public String getID() {
        return "Life";
    }

    @Override
    public void onStart() {}

    @Override
    public void onUpdate() {
        if (getTarget().age == ticks) {
            getTarget().discard();
        }
    }

}
