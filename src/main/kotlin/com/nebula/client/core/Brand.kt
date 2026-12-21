package com.nebula.client.core

/**
 * Product identity, in one place.
 *
 * The values mirror Nebula-Installer's `internal/config`: the same product
 * name, the same channel, the same publisher. The install record the installer
 * writes and the client's own UI have to agree on all of them.
 *
 * [VERSION] must equal `nebula_version` in gradle.properties; the build fails
 * otherwise.
 */
object Brand {

    const val MOD_ID = "nebula"
    const val NAME = "Nebula Client"
    const val SHORT_NAME = "Nebula"
    const val VERSION = "1.1.0"
    const val CHANNEL = "stable"
    const val MINECRAFT_VERSION = "1.8.9"
    const val PUBLISHER = "Nebula"
    const val SITE = "https://nebula-client.net"

    /** Marker schema this client understands, matching the installer's record. */
    const val CONFIG_SCHEMA = 1
}
