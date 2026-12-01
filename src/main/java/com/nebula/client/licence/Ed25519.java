package com.nebula.client.licence;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Ed25519 verification, and nothing else.
 *
 * <p>Java 8 has no Ed25519 in any provider, so this is a port of the
 * verification half of RFC 8032's reference implementation (§6, public domain),
 * with the group arithmetic in {@link Edwards}: decode the public key and the
 * signature's R, refuse an S that is not below the curve's order, and check
 * {@code [S]B = R + [k]A} with {@code k = SHA-512(R || A || M) mod Q}. The two
 * shapes of the alternative — a bundled signature library, or a home-grown
 * scheme — are both worse here: a library means a shaded jar in a Forge 1.8.9
 * mod, and a scheme of our own is exactly what a licence must not rest on.</p>
 *
 * <p>There is no signing here, and no key generation: the private key exists
 * only on the service, and this build holds the public half.</p>
 */
final class Ed25519 {

    /** The length of a public key. */
    static final int PUBLIC_KEY_BYTES = 32;

    /** The length of a signature: R followed by S. */
    static final int SIGNATURE_BYTES = 64;

    private Ed25519() {
    }

    /**
     * True when {@code signature} is this key's signature of {@code message}.
     * Every failure — a wrong length, a point that is not on the curve, a
     * scalar that is too large — is false, and never an exception: a ticket
     * from anywhere at all must be refused rather than break the game.
     */
    static boolean verify(byte[] publicKey, byte[] message, byte[] signature) {
        if (publicKey == null || publicKey.length != PUBLIC_KEY_BYTES) {
            return false;
        }
        if (signature == null || signature.length != SIGNATURE_BYTES) {
            return false;
        }
        if (message == null) {
            return false;
        }
        try {
            byte[] encodedR = new byte[32];
            byte[] encodedS = new byte[32];
            System.arraycopy(signature, 0, encodedR, 0, 32);
            System.arraycopy(signature, 32, encodedS, 0, 32);

            BigInteger scalar = Edwards.fromLittleEndian(encodedS);
            if (scalar.compareTo(Edwards.Q) >= 0) {
                // A scalar that is not reduced is a signature that could be
                // replayed as another one: RFC 8032 refuses it outright.
                return false;
            }
            Edwards.Point key = Edwards.decode(publicKey);
            Edwards.Point r = Edwards.decode(encodedR);
            if (key == null || r == null) {
                return false;
            }

            BigInteger k = Edwards.fromLittleEndian(sha512(encodedR, publicKey, message))
                    .mod(Edwards.Q);
            Edwards.Point left = Edwards.multiply(Edwards.BASE, scalar);
            Edwards.Point right = Edwards.add(r, Edwards.multiply(key, k));
            return Edwards.same(left, right);
        } catch (RuntimeException notAVerification) {
            // A point whose denominator is zero, a length that is not one, and
            // anything else this arithmetic refuses: none of it is a signature.
            return false;
        }
    }

    private static byte[] sha512(byte[]... parts) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-512");
        } catch (NoSuchAlgorithmException impossible) {
            // Every Java runtime has SHA-512: a build without it is not one
            // this mod can run on at all.
            throw new IllegalStateException("SHA-512 is not available", impossible);
        }
        for (byte[] part : parts) {
            digest.update(part);
        }
        return digest.digest();
    }
}
