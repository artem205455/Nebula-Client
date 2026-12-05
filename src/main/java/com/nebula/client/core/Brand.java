package com.nebula.client.core;

/**
 * Product identity, in one place.
 *
 * <p>The values mirror Nebula-Installer's <code>internal/config</code>: the same
 * product name, the same channel, the same publisher. The install record the
 * installer writes and the client's own UI have to agree on all of them.</p>
 *
 * <p>{@link #VERSION} must equal {@code nebula_version} in gradle.properties;
 * the build fails otherwise.</p>
 */
public final class Brand {

    public static final String MOD_ID = "nebula";
    public static final String NAME = "Nebula Client";
    public static final String SHORT_NAME = "Nebula";
    public static final String VERSION = "1.1.0";
    public static final String CHANNEL = "stable";
    public static final String MINECRAFT_VERSION = "1.8.9";
    public static final String PUBLISHER = "Nebula";
    public static final String SITE = "https://nebula-client.net";

    /** Marker schema this client understands, matching the installer's record. */
    public static final int CONFIG_SCHEMA = 1;

    private Brand() {
    }
}
