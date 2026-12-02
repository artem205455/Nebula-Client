package com.nebula.client.net;

import java.util.Locale;

/**
 * How this build reaches Nebula's own hosts: directly, through a SOCKS5 proxy,
 * or directly with the proxy when it is running.
 *
 * <p>The launcher writes the mode in {@code .nebula/nebula.json}, and this mod
 * only reads it. Three values, and nothing else:</p>
 *
 * <ul>
 *   <li>{@code direct} — the connection is made as it always was;</li>
 *   <li>{@code tor} — every request goes through the SOCKS5 proxy, and the name
 *       is resolved by the proxy, so no DNS query for a Nebula host leaves the
 *       machine;</li>
 *   <li>{@code auto} — the proxy when it accepts a connection, and a direct
 *       connection when it does not: a player without a running Tor still
 *       plays.</li>
 * </ul>
 *
 * <p>A mode this build does not know is an error and never a quiet fallback to
 * {@link #DIRECT}: a silent direct route is exactly the leak a proxy is chosen
 * to prevent, so the caller refuses the network instead of guessing.</p>
 */
public enum NetMode {

    DIRECT("direct"),
    TOR("tor"),
    AUTO("auto");

    private final String label;

    NetMode(String label) {
        this.label = label;
    }

    /** The mode as the launcher writes it. */
    public String label() {
        return label;
    }

    /**
     * Reads one mode. A missing value is {@link #DIRECT}, which is what every
     * build did before this setting existed; anything else must be one of the
     * three.
     *
     * @throws IllegalArgumentException when the value is not a mode
     */
    public static NetMode parse(String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return DIRECT;
        }
        for (NetMode mode : values()) {
            if (mode.label.equals(value)) {
                return mode;
            }
        }
        throw new IllegalArgumentException(
                "net: " + raw + " is not a network mode: use direct, tor or auto");
    }
}
