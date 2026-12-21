package com.nebula.client.net

import java.util.Locale

/**
 * How this build reaches Nebula's own hosts: directly, through a SOCKS5 proxy,
 * or directly with the proxy when it is running.
 *
 * The launcher writes the mode in `.nebula/nebula.json`, and this mod only
 * reads it. Three values, and nothing else:
 *
 * - `direct` — the connection is made as it always was;
 * - `tor` — every request goes through the SOCKS5 proxy, and the name is
 *   resolved by the proxy, so no DNS query for a Nebula host leaves the machine;
 * - `auto` — the proxy when it accepts a connection, and a direct connection
 *   when it does not: a player without a running Tor still plays.
 *
 * A mode this build does not know is an error and never a quiet fallback to
 * [DIRECT]: a silent direct route is exactly the leak a proxy is chosen to
 * prevent, so the caller refuses the network instead of guessing.
 */
enum class NetMode(private val label: String) {

    DIRECT("direct"),
    TOR("tor"),
    AUTO("auto");

    /** The mode as the launcher writes it. */
    fun label(): String = label

    companion object {
        /**
         * Reads one mode. A missing value is [DIRECT], which is what every
         * build did before this setting existed; anything else must be one of
         * the three.
         *
         * @throws IllegalArgumentException when the value is not a mode
         */
        @JvmStatic
        fun parse(raw: String?): NetMode {
            val value = (raw ?: "").trim().lowercase(Locale.ROOT)
            if (value.isEmpty()) {
                return DIRECT
            }
            for (mode in NetMode.entries) {
                if (mode.label == value) {
                    return mode
                }
            }
            throw IllegalArgumentException(
                "net: $raw is not a network mode: use direct, tor or auto",
            )
        }
    }
}
