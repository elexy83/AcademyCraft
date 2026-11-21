package cn.lambdalib2.util.entityx;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.world.World;

/**
 * Port of LambdaLib2 EntityAdvanced: an entity whose update is driven by {@link EntityX} motion handlers.
 * Like the original, tick() does not run the vanilla base tick (the world still increments age and previous pos).
 */
public abstract class EntityAdvanced extends Entity {

    public EntityX entityX;

    public EntityAdvanced(EntityType<?> type, World world) {
        super(type, world);
        entityX = new EntityX(this);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    private boolean firstUpdate = true;

    @Override
    public void tick() {
        if (firstUpdate) {
            firstUpdate = false;
            entityX.startUpdate();
            onFirstUpdate();
        }
        entityX.update();
    }

    public boolean firstUpdated() {
        return !firstUpdate;
    }

    protected void onFirstUpdate() {
    }

    public void reset() {
        firstUpdate = true;
    }

    public void addMotionHandler(MotionHandler mh) {
        entityX.addMotionHandler(mh);
    }

    public void removeMotionHandlers() {
        entityX.removeMotionHandlers();
    }

    @SuppressWarnings("unchecked")
    public <U extends MotionHandler> U getMotionHandler(Class<? extends U> klass) {
        return (U) entityX.getMotionHandler(klass);
    }

    public void execute(EntityCallback c) {
        entityX.execute(c);
    }

    public void executeAfter(EntityCallback c, int ticks) {
        entityX.executeAfter(c, ticks);
    }

    public void postEvent(EntityEvent event) {
        entityX.postEvent(event);
    }

    public void regEventHandler(EntityEventHandler eeh) {
        entityX.regEventHandler(eeh);
    }

    public void resetEntityX() {
        entityX = new EntityX(this);
    }

}
