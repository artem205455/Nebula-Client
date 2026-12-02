package com.nebula.client.net;

import java.util.Locale;

/**
 * The hosts that never go through the proxy, whatever the mode.
 *
 * <p>Microsoft's sign-in, Xbox Live, Minecraft's own services and Mojang's
 * metadata are somebody else's connections: routing them through Tor would be a
 * change of account behaviour this product does not make, and a sign-in that
 * arrives from an exit node is one Microsoft's own risk checks treat
 * differently. Their traffic keeps the direct route.</p>
 *
 * <p>The list is a constant rather than a setting, as it is in the installer:
 * a silent change to it is an authentication failure nobody can explain. It is
 * matched as a whole name or as a suffix at a dot, so
 * {@code login.live.com} matches {@code login.live.com} and
 * {@code a.login.live.com}, and {@code login.live.com.evil.example} matches
 * neither.</p>
 */
final class DirectHosts {

    /** The names that keep the direct route, and only these. */
    private static final String[] HOSTS = {
        "login.microsoftonline.com",
        "login.live.com",
        "xboxlive.com",
        "xsts.auth.xboxlive.com",
        "minecraft.net",
        "mojang.com",
        "piston-meta.mojang.com",
        "libraries.minecraft.net",
        "resources.download.minecraft.net",
    };

    private DirectHosts() {
    }

    /** True when one host keeps the direct route. */
    static boolean bypassed(String host) {
        String name = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
        if (name.endsWith(".") && name.length() > 1) {
            name = name.substring(0, name.length() - 1);
        }
        if (name.isEmpty()) {
            return false;
        }
        for (String direct : HOSTS) {
            if (name.equals(direct) || name.endsWith("." + direct)) {
                return true;
            }
        }
        return false;
    }
}
