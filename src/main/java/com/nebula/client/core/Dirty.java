package com.nebula.client.core;

/**
 * The "something changed, write it down" flag.
 *
 * <p>Settings and module toggles are changed from a dozen places; the config
 * writer is the only thing that needs to know. This tiny class keeps that
 * knowledge out of both, so neither has to import the other.</p>
 */
public final class Dirty {

    private static volatile boolean dirty;

    private Dirty() {
    }

    public static void mark() {
        dirty = true;
    }

    /** Reads and clears the flag. */
    public static boolean consume() {
        if (!dirty) {
            return false;
        }
        dirty = false;
        return true;
    }

    public static boolean isDirty() {
        return dirty;
    }
}
