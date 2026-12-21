package com.nebula.client.net

import java.util.Locale

/**
 * The hosts that never go through the proxy, whatever the mode.
 *
 * Microsoft's sign-in, Xbox Live, Minecraft's own services and Mojang's
 * metadata are somebody else's connections: routing them through Tor would be
 * a change of account behaviour this product does not make, and a sign-in
 * that arrives from an exit node is one Microsoft's own risk checks treat
 * differently. Their traffic keeps the direct route.
 *
 * The list is a constant rather than a setting, as it is in the installer: a
 * silent change to it is an authentication failure nobody can explain. It is
 * matched as a whole name or as a suffix at a dot, so `login.live.com` matches
 * `login.live.com` and `a.login.live.com`, and `login.live.com.evil.example`
 * matches neither.
 */
object DirectHosts {

    /** The names that keep the direct route, and only these. */
    private val HOSTS = arrayOf(
        "login.microsoftonline.com",
        "login.live.com",
        "xboxlive.com",
        "xsts.auth.xboxlive.com",
        "minecraft.net",
        "mojang.com",
        "piston-meta.mojang.com",
        "libraries.minecraft.net",
        "resources.download.minecraft.net",
    )

    /** True when one host keeps the direct route. */
    @JvmStatic
    fun bypassed(host: String?): Boolean {
        var name = (host ?: "").trim().lowercase(Locale.ROOT)
        if (name.endsWith(".") && name.length > 1) {
            name = name.substring(0, name.length - 1)
        }
        if (name.isEmpty()) {
            return false
        }
        for (direct in HOSTS) {
            if (name == direct || name.endsWith(".$direct")) {
                return true
            }
        }
        return false
    }
}
