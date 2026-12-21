package com.nebula.client.events

import java.util.ArrayList
import java.util.HashMap
import java.util.function.Consumer

/**
 * A small synchronous bus, keyed by event class.
 *
 * Posting walks the event's class hierarchy, so a listener on [Event] sees
 * everything and a listener on one concrete type sees only that. Listeners are
 * copied before they run: a listener that subscribes another listener while
 * handling an event cannot disturb the iteration.
 */
class EventBus {

    private val listeners = HashMap<Class<*>, MutableList<Consumer<*>>>()

    fun <T : Event> subscribe(type: Class<T>?, listener: Consumer<T>?) {
        if (type == null || listener == null) {
            return
        }
        val existing = listeners.getOrPut(type) { ArrayList<Consumer<*>>() }
        existing.add(listener)
    }

    fun <T : Event> unsubscribe(type: Class<T>?, listener: Consumer<T>?) {
        if (type == null || listener == null) {
            return
        }
        listeners[type]?.remove(listener)
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Event> post(event: T?): T? {
        if (event == null) {
            return null
        }
        var type: Class<*>? = event.javaClass
        while (type != null && Event::class.java.isAssignableFrom(type)) {
            val subscribers = listeners[type]
            if (subscribers == null || subscribers.isEmpty()) {
                type = type.superclass
                continue
            }
            val snapshot = subscribers.toTypedArray()
            for (listener in snapshot) {
                (listener as Consumer<Event>).accept(event)
            }
            type = type.superclass
        }
        return event
    }
}
