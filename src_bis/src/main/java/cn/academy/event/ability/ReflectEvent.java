package cn.academy.event.ability;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.entity.Entity;

/**
 * Fired when an entity is attacked by a reflectable skill.
 * If handled, the event should be canceled to indicate that reflection occurred,
 * preventing normal damage.
 */
public class ReflectEvent {

    public static final Event<Callback> EVENT = EventFactory.createArrayBacked(Callback.class,
            callbacks -> event -> { for (Callback c : callbacks) c.onReflect(event); });

    public interface Callback {
        void onReflect(ReflectEvent event);
    }

    public final Entity target;
    private boolean canceled = false;

    public ReflectEvent(Entity target) {
        this.target = target;
    }

    public boolean isCanceled() {
        return canceled;
    }

    public void setCanceled(boolean canceled) {
        this.canceled = canceled;
    }

    /**
     * Dispatches the event and returns true if it was canceled (handled by a reflector).
     */
    public boolean dispatch() {
        EVENT.invoker().onReflect(this);
        return isCanceled();
    }
}
