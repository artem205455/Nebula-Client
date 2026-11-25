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
 */
final class ImageOrigin {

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
        return path.equals(prefix) || path.startsWith(prefix + "/");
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
