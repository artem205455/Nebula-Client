package com.nebula.client.cosmetics

import java.net.URI

/**
 * Where an image may come from: the API's own origin, and nowhere else.
 *
 * The answer names an image's address, and an address in an answer is data,
 * never a permission: this mod fetches an image from the Nebula origin it was
 * built for, and from nowhere else. An address on another host, on another
 * port, under another path, over plain http, with a user in it or with a
 * fragment is refused before a connection is made — a substituted answer must
 * not be able to send a request to a machine of somebody else's.
 *
 * The base is the API's own address (the one the launcher wrote in
 * `.nebula/nebula.json`); an image's address must be https, on that host and
 * that port, and under that base's path. A query is allowed, because a
 * content-addressed file may be asked for with one; a fragment is not, since
 * it never reaches a server.
 *
 * One host is allowed beside the API's own: Mojang's texture host, where a
 * Microsoft account's official skin and cape are. It is never a general
 * permission — only https on port 443, only a path under `/texture/`, and
 * only a single hash there — so a substituted answer still cannot send a
 * request anywhere else, and no other domain, lookalike or redirect is
 * accepted.
 */
object ImageOrigin {

    /** The one official host an authorised Mojang texture is fetched from. */
    const val OFFICIAL_HOST = "textures.minecraft.net"

    /** The path a texture lives under on that host, and its one segment. */
    private const val OFFICIAL_PREFIX = "/texture/"
    private const val OFFICIAL_HASH_MIN = 32
    private const val OFFICIAL_HASH_MAX = 128

    /** True when the address is one this mod may fetch an image from. */
    @JvmStatic
    fun trusted(base: String?, address: String?): Boolean {
        val origin = parse(base) ?: return false
        val image = parse(address) ?: return false
        val originScheme = origin.scheme
        val imageScheme = image.scheme
        if (originScheme == null || !originScheme.equals("https", ignoreCase = true) ||
            imageScheme == null || !imageScheme.equals("https", ignoreCase = true)
        ) {
            return false
        }
        val imageHost = image.host
        if (host(origin).isEmpty() || imageHost == null || imageHost.isEmpty()) {
            return false
        }
        if (image.rawUserInfo != null || image.rawFragment != null) {
            return false
        }
        if (official(image)) {
            return true
        }
        if (!host(origin).equals(host(image), ignoreCase = true)) {
            return false
        }
        if (port(origin) != port(image)) {
            return false
        }
        if (image.rawUserInfo != null || image.rawFragment != null) {
            return false
        }
        val prefix = path(origin)
        val imagePath = path(image)
        if (imagePath.isEmpty()) {
            return false
        }
        if (imagePath != prefix && !imagePath.startsWith("$prefix/")) {
            return false
        }
        // The prefix test above compares the raw path, and "/api/skins/../x"
        // does start with "/api/skins/". A dot segment therefore still reaches
        // another path on this origin, which is what this object promises an
        // answer cannot do. The segments are refused rather than normalised,
        // because the server may normalise them differently from java.net.URI.
        val remainder = if (imagePath == prefix) "" else imagePath.substring(prefix.length + 1)
        for (segment in remainder.split("/")) {
            if (dotSegment(segment)) {
                return false
            }
        }
        return true
    }

    // dotSegment reports a segment that means "." or "..", in plain and in the
    // percent-encoded forms a server may decode before it routes a request, and
    // a segment that carries an encoded separator at all: a server decodes "%2f"
    // and "%5c" into a path separator, so "/..%2fadmin" leaves the prefix
    // although no segment of the raw path equals "..".
    private fun dotSegment(segment: String): Boolean {
        val decoded = segment.replace("%2e", ".").replace("%2E", ".")
        if (decoded == "." || decoded == "..") {
            return true
        }
        return decoded.indexOf("%2f") >= 0 || decoded.indexOf("%2F") >= 0 ||
            decoded.indexOf("%5c") >= 0 || decoded.indexOf("%5C") >= 0
    }

    // official reports one Mojang texture: the official host, the standard
    // port, and one hash under the texture prefix. It is a scope of its own
    // beside the API's base, never a host that merely ends the same way.
    private fun official(image: URI): Boolean {
        if (!OFFICIAL_HOST.equals(host(image), ignoreCase = true)) {
            return false
        }
        if (port(image) != 443) {
            return false
        }
        val imagePath = path(image)
        if (!imagePath.startsWith(OFFICIAL_PREFIX)) {
            return false
        }
        val hash = imagePath.substring(OFFICIAL_PREFIX.length)
        if (hash.length < OFFICIAL_HASH_MIN || hash.length > OFFICIAL_HASH_MAX) {
            return false
        }
        for (index in hash.indices) {
            val character = hash[index]
            val hex = (character in '0'..'9') || (character in 'a'..'f')
            if (!hex) {
                return false
            }
        }
        return true
    }

    private fun parse(value: String?): URI? {
        if (value == null || value.isEmpty()) {
            return null
        }
        return try {
            URI(value.trim())
        } catch (error: Exception) {
            null
        }
    }

    private fun host(uri: URI): String = uri.host ?: ""

    private fun port(uri: URI): Int {
        if (uri.port > 0) {
            return uri.port
        }
        return if ("https".equals(uri.scheme, ignoreCase = true)) 443 else -1
    }

    private fun path(uri: URI): String {
        var path = uri.rawPath ?: ""
        while (path.length > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length - 1)
        }
        return path
    }
}
