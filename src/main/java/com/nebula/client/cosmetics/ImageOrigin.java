package com.nebula.client.cosmetics;

import java.net.URI;

/**
 * Where an image may come from: the API's own origin, and nowhere else.
 *
 * <p>The answer names an image's address, and an address in an answer is data,
 * never a permission: this mod fetches an image from the Nebula origin it was
 * built for, and from nowhere else. An address on another host, on another
 * port, under another path, over plain http, with a user in it or with a
 * fragment is refused before a connection is made — a substituted answer must
 * not be able to send a request to a machine of somebody else's.</p>
 *
 * <p>The base is the API's own address (the one the launcher wrote in
 * {@code .nebula/nebula.json}); an image's address must be https, on that
 * host and that port, and under that base's path. A query is allowed, because
 * a content-addressed file may be asked for with one; a fragment is not, since
 * it never reaches a server.</p>
 *
 * <p>One host is allowed beside the API's own: Mojang's texture host, where a
 * Microsoft account's official skin and cape are. It is never a general
 * permission — only https on port 443, only a path under {@code /texture/}, and
 * only a single hash there — so a substituted answer still cannot send a
 * request anywhere else, and no other domain, lookalike or redirect is
 * accepted.</p>
 */
final class ImageOrigin {

    /** The one official host an authorised Mojang texture is fetched from. */
    static final String OFFICIAL_HOST = "textures.minecraft.net";

    /** The path a texture lives under on that host, and its one segment. */
    private static final String OFFICIAL_PREFIX = "/texture/";
    private static final int OFFICIAL_HASH_MIN = 32;
    private static final int OFFICIAL_HASH_MAX = 128;

    private ImageOrigin() {
    }

    /** True when the address is one this mod may fetch an image from. */
    static boolean trusted(String base, String address) {
        URI origin = parse(base);
        URI image = parse(address);
        if (origin == null || image == null) {
            return false;
        }
        if (!"https".equalsIgnoreCase(origin.getScheme())
                || !"https".equalsIgnoreCase(image.getScheme())) {
            return false;
        }
        if (host(origin).isEmpty() || image.getHost() == null || image.getHost().isEmpty()) {
            return false;
        }
        if (image.getRawUserInfo() != null || image.getRawFragment() != null) {
            return false;
        }
        if (official(image)) {
            return true;
        }
        if (!host(origin).equalsIgnoreCase(host(image))) {
            return false;
        }
        if (port(origin) != port(image)) {
            return false;
        }
        if (image.getRawUserInfo() != null || image.getRawFragment() != null) {
            return false;
        }
        String prefix = path(origin);
        String path = path(image);
        if (path.isEmpty()) {
            return false;
        }
        if (!path.equals(prefix) && !path.startsWith(prefix + "/")) {
            return false;
        }
        // The prefix test above compares the raw path, and "/api/skins/../x"
        // does start with "/api/skins/". A dot segment therefore still reaches
        // another path on this origin, which is what this class promises an
        // answer cannot do. The segments are refused rather than normalised,
        // because the server may normalise them differently from java.net.URI.
        String remainder = path.equals(prefix) ? "" : path.substring(prefix.length() + 1);
        for (String segment : remainder.split("/", -1)) {
            if (dotSegment(segment)) {
                return false;
            }
        }
        return true;
    }

    // dotSegment reports a segment that means "." or "..", in plain and in the
    // percent-encoded forms a server may decode before it routes a request, and
    // a segment that carries an encoded separator at all: a server decodes "%2f"
    // and "%5c" into a path separator, so "/..%2fadmin" leaves the prefix
    // although no segment of the raw path equals "..".
    private static boolean dotSegment(String segment) {
        String decoded = segment.replace("%2e", ".").replace("%2E", ".");
        if (decoded.equals(".") || decoded.equals("..")) {
            return true;
        }
        return decoded.indexOf("%2f") >= 0 || decoded.indexOf("%2F") >= 0
                || decoded.indexOf("%5c") >= 0 || decoded.indexOf("%5C") >= 0;
    }

    // official reports one Mojang texture: the official host, the standard
    // port, and one hash under the texture prefix. It is a scope of its own
    // beside the API's base, never a host that merely ends the same way.
    private static boolean official(URI image) {
        if (!OFFICIAL_HOST.equalsIgnoreCase(host(image))) {
            return false;
        }
        if (port(image) != 443) {
            return false;
        }
        String path = path(image);
        if (!path.startsWith(OFFICIAL_PREFIX)) {
            return false;
        }
        String hash = path.substring(OFFICIAL_PREFIX.length());
        if (hash.length() < OFFICIAL_HASH_MIN || hash.length() > OFFICIAL_HASH_MAX) {
            return false;
        }
        for (int index = 0; index < hash.length(); index++) {
            char character = hash.charAt(index);
            boolean hex = (character >= '0' && character <= '9')
                    || (character >= 'a' && character <= 'f');
            if (!hex) {
                return false;
            }
        }
        return true;
    }

    private static URI parse(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return new URI(value.trim());
        } catch (Exception error) {
            return null;
        }
    }

    private static String host(URI uri) {
        return uri.getHost() == null ? "" : uri.getHost();
    }

    private static int port(URI uri) {
        if (uri.getPort() > 0) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : -1;
    }

    private static String path(URI uri) {
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }
}
