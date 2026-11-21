package cn.lambdalib2.event.forge;

import net.minecraft.entity.LivingEntity;

/** Port of Forge's LivingEvent (and its LivingUpdateEvent). */
public class LivingEvent extends EntityEvent {
    private final LivingEntity entityLiving;

    public LivingEvent(LivingEntity entity) {
        super(entity);
        entityLiving = entity;
    }

    public LivingEntity getEntityLiving() {
        return entityLiving;
    }

    /** Fired at the start of every LivingEntity tick, on both sides. */
    public static class LivingUpdateEvent extends LivingEvent {
        public LivingUpdateEvent(LivingEntity e) {
            super(e);
        }
    }
}
