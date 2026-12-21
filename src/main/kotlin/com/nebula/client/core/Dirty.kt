package com.nebula.client.core

/**
 * The "something changed, write it down" flag.
 *
 * Settings and module toggles are changed from a dozen places; the config
 * writer is the only thing that needs to know. This tiny object keeps that
 * knowledge out of both, so neither has to import the other.
 */
object Dirty {

    @Volatile
    private var dirty = false

    @JvmStatic
    fun mark() {
        dirty = true
    }

    /** Reads and clears the flag. */
    @JvmStatic
    fun consume(): Boolean {
        if (!dirty) {
            return false
        }
        dirty = false
        return true
    }

    @JvmStatic
    fun isDirty(): Boolean {
        return dirty
    }
}
