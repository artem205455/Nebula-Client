package com.nebula.client.events;

/**
 * Base of everything the client's own bus carries.
 *
 * <p>This is not a second general-purpose event system competing with Forge's.
 * Forge events stop at {@link ForgeBridge}: modules see these, which are few,
 * named after what the client cares about, and free of Forge types so a module
 * never has to import MinecraftForge to react to a tick.</p>
 */
public abstract class Event {

    private final long timestamp = System.currentTimeMillis();

    public long getTimestamp() {
        return timestamp;
    }
}
