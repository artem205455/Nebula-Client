package com.nebula.client.events;

/**
 * Base of everything the client's own bus carries.
 *
 * <p>This is not a second general-purpose event system competing with the
 * Loader's. Loader events stop at {@link SteinBridge}: modules see these, which
 * are few, named after what the client cares about, and free of Loader types so
 * a module never has to import a Stein event class to react to a tick.</p>
 */
public abstract class Event {

    private final long timestamp = System.currentTimeMillis();

    public long getTimestamp() {
        return timestamp;
    }
}
