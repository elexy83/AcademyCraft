package cn.academy.datapart;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

import java.util.function.Consumer;

/**
 * Simple static event dispatch helper.
 * In the original mod, MinecraftForge.EVENT_BUS.post(event) was used everywhere.
 * Fabric doesn't have a global event bus, so we post to listeners registered here.
 *
 * For complex cross-mod event hooks, individual Fabric events are registered.
 * For AC-internal events (CategoryChange, SkillLearn, etc.), we use simple
 * callback lists that other AC subsystems register into.
 */
public final class ACEvents {

    private ACEvents() {}

    /** Post an event to all registered listeners. Uses the event's own listener list. */
    @SuppressWarnings("unchecked")
    public static <T> void post(T event) {
        if (event instanceof IAcEvent acEvent) {
            acEvent.dispatch();
        }
    }

    /** Marker interface for AC internal events that know how to dispatch themselves. */
    public interface IAcEvent {
        void dispatch();
    }
}
