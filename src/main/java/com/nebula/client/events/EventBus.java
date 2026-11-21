package com.nebula.client.events;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A small synchronous bus, keyed by event class.
 *
 * <p>Posting walks the event's class hierarchy, so a listener on {@link Event}
 * sees everything and a listener on one concrete type sees only that. Listeners
 * are copied before they run: a listener that subscribes another listener while
 * handling an event cannot disturb the iteration.</p>
 */
public final class EventBus {

    private final Map<Class<?>, List<Consumer<? extends Event>>> listeners =
            new HashMap<Class<?>, List<Consumer<? extends Event>>>();

    public <T extends Event> void subscribe(Class<T> type, Consumer<T> listener) {
        if (type == null || listener == null) {
            return;
        }
        List<Consumer<? extends Event>> existing = listeners.get(type);
        if (existing == null) {
            existing = new ArrayList<Consumer<? extends Event>>();
            listeners.put(type, existing);
        }
        existing.add(listener);
    }

    public <T extends Event> void unsubscribe(Class<T> type, Consumer<T> listener) {
        List<Consumer<? extends Event>> existing = listeners.get(type);
        if (existing != null) {
            existing.remove(listener);
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends Event> T post(T event) {
        if (event == null) {
            return null;
        }
        for (Class<?> type = event.getClass(); type != null && Event.class.isAssignableFrom(type);
                type = type.getSuperclass()) {
            List<Consumer<? extends Event>> subscribers = listeners.get(type);
            if (subscribers == null || subscribers.isEmpty()) {
                continue;
            }
            Consumer<? extends Event>[] snapshot =
                    subscribers.toArray(new Consumer[subscribers.size()]);
            for (Consumer<? extends Event> listener : snapshot) {
                ((Consumer<Event>) listener).accept(event);
            }
        }
        return event;
    }
}
