package com.nebula.client.cosmetics

import java.security.MessageDigest
import java.util.Locale

/**
 * The digest of one image: what the answer names, what the cache is keyed by,
 * and what a file is checked against before the game sees it.
 *
 * A digest in an answer is not a promise, so every file — the one fetched and
 * the one on disk — is hashed here and compared with the digest the answer
 * named. A file that does not match is a substituted or a damaged image, and
 * it is refused before a decoder reads it: the game then keeps what it draws.
 *
 * Nothing here knows about Minecraft or about a network, so the check can run
 * it without either.
 */
object Digests {

    private val HEX = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
    )

    /** The lowercase hex SHA-256 of these bytes, or an empty string when it cannot be computed. */
    @JvmStatic
    fun sha256(bytes: ByteArray?): String {
        if (bytes == null) {
            return ""
        }
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val sum = digest.digest(bytes)
            val hex = CharArray(sum.size * 2)
            for (index in sum.indices) {
                val value = sum[index].toInt() and 0xFF
                hex[index * 2] = HEX[value ushr 4]
                hex[index * 2 + 1] = HEX[value and 0x0F]
            }
            return String(hex)
        } catch (error: Exception) {
            return ""
        }
    }

    /** True when these bytes are the image the answer named. */
    @JvmStatic
    fun matches(bytes: ByteArray?, expected: String?): Boolean {
        if (bytes == null || bytes.isEmpty() || expected == null || expected.isEmpty()) {
            return false
        }
        return expected.lowercase(Locale.ROOT) == sha256(bytes)
    }
}
