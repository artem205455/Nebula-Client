package com.nebula.client.cosmetics;

import java.security.MessageDigest;
import java.util.Locale;

/**
 * The digest of one image: what the answer names, what the cache is keyed by,
 * and what a file is checked against before the game sees it.
 *
 * <p>A digest in an answer is not a promise, so every file — the one fetched
 * and the one on disk — is hashed here and compared with the digest the answer
 * named. A file that does not match is a substituted or a damaged image, and it
 * is refused before a decoder reads it: the game then keeps what it draws.</p>
 *
 * <p>Nothing here knows about Minecraft or about a network, so the check can
 * run it without either.</p>
 */
final class Digests {

    private static final char[] HEX = {
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
    };

    private Digests() {
    }

    /** The lowercase hex SHA-256 of these bytes, or an empty string when it cannot be computed. */
    static String sha256(byte[] bytes) {
        if (bytes == null) {
            return "";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] sum = digest.digest(bytes);
            char[] hex = new char[sum.length * 2];
            for (int index = 0; index < sum.length; index++) {
                int value = sum[index] & 0xFF;
                hex[index * 2] = HEX[value >>> 4];
                hex[index * 2 + 1] = HEX[value & 0x0F];
            }
            return new String(hex);
        } catch (Exception error) {
            return "";
        }
    }

    /** True when these bytes are the image the answer named. */
    static boolean matches(byte[] bytes, String expected) {
        if (bytes == null || bytes.length == 0 || expected == null || expected.isEmpty()) {
            return false;
        }
        return expected.toLowerCase(Locale.ROOT).equals(sha256(bytes));
    }
}
