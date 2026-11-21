package cn.lambdalib2.event;

import cn.lambdalib2.util.Debug;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Minimal port of Forge's EventBus: {@link #register(Object)} scans {@link SubscribeEvent} methods
 * (static methods if a Class is passed, instance methods otherwise), {@link #post(Event)} dispatches the event
 * to every listener whose parameter type is assignable from the event type, by priority.
 */
public class EventBus {

    private static class ListenerEntry {
        final Object target; // null for static
        final Method method;
        final Class<?> eventType;
        final EventPriority priority;
        final boolean receiveCanceled;

        ListenerEntry(Object target, Method method, SubscribeEvent anno) {
            this.target = target;
            this.method = method;
            this.eventType = method.getParameterTypes()[0];
            this.priority = anno.priority();
            this.receiveCanceled = anno.receiveCanceled();
        }
    }

    private final List<ListenerEntry> listeners = new CopyOnWriteArrayList<>();
    private final Set<Object> registered = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<Class<?>, List<ListenerEntry>> dispatchCache = new ConcurrentHashMap<>();

    public synchronized void register(Object target) {
        if (registered.contains(target)) {
            return;
        }
        registered.add(target);

        boolean isStatic = target instanceof Class;
        Class<?> cls = isStatic ? (Class<?>) target : target.getClass();

        List<ListenerEntry> added = new ArrayList<>();
        Set<String> seenSignatures = new HashSet<>();
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                SubscribeEvent anno = m.getAnnotation(SubscribeEvent.class);
                if (anno == null) continue;
                if (Modifier.isStatic(m.getModifiers()) != isStatic) continue;
                if (m.getParameterCount() != 1 || !Event.class.isAssignableFrom(m.getParameterTypes()[0])) {
                    throw new IllegalArgumentException("Method " + m + " has @SubscribeEvent but has wrong parameters");
                }
                String sig = m.getName() + "(" + m.getParameterTypes()[0].getName() + ")";
                if (!seenSignatures.add(sig)) continue; // overridden in subclass
                m.setAccessible(true);
                added.add(new ListenerEntry(isStatic ? null : target, m, anno));
            }
        }

        listeners.addAll(added);
        dispatchCache.clear();
    }

    public synchronized void unregister(Object target) {
        if (!registered.remove(target)) {
            return;
        }
        boolean isStatic = target instanceof Class;
        listeners.removeIf(l -> isStatic ? (l.target == null && l.method.getDeclaringClass() == target) : l.target == target);
        dispatchCache.clear();
    }

    /**
     * @return true if the event was canceled
     */
    public boolean post(Event event) {
        List<ListenerEntry> list = dispatchCache.computeIfAbsent(event.getClass(), this::buildDispatch);
        for (ListenerEntry l : list) {
            if (event.isCanceled() && !l.receiveCanceled) {
                continue;
            }
            try {
                l.method.invoke(l.target, event);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException re) throw re;
                if (cause instanceof Error err) throw err;
                throw new RuntimeException(cause);
            } catch (IllegalAccessException e) {
                Debug.error("Can't invoke event listener " + l.method, e);
            }
        }
        return event.isCancelable() && event.isCanceled();
    }

    private List<ListenerEntry> buildDispatch(Class<?> eventType) {
        List<ListenerEntry> ret = new ArrayList<>();
        for (ListenerEntry l : listeners) {
            if (l.eventType.isAssignableFrom(eventType)) {
                ret.add(l);
            }
        }
        ret.sort(Comparator.comparingInt(l -> l.priority.ordinal()));
        return ret;
    }
}
