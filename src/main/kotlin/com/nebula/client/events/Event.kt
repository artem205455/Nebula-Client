package com.nebula.client.events

/**
 * Base of everything the client's own bus carries.
 *
 * This is not a second general-purpose event system competing with the
 * Loader's. Loader events stop at [SteinBridge]: modules see these, which
 * are few, named after what the client cares about, and free of Loader types so
 * a module never has to import a Stein event class to react to a tick.
 */
abstract class Event {

    val timestamp: Long = System.currentTimeMillis()
}
