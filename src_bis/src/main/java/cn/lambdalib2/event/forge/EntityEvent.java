package cn.lambdalib2.event.forge;

import cn.lambdalib2.event.Event;
import net.minecraft.entity.Entity;

/** Port of Forge's EntityEvent. */
public class EntityEvent extends Event {
    private final Entity entity;

    public EntityEvent(Entity entity) {
        this.entity = entity;
    }

    public Entity getEntity() {
        return entity;
    }
}
