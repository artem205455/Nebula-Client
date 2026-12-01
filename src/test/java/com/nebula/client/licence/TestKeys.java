package com.nebula.client.licence;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The service's half of a ticket, for the check: RFC 8032's signing, written on
 * the arithmetic the verification uses.
 *
 * <p>The client never signs anything, so this file is in the test tree and
 * nowhere else. It exists because a licence's state machine cannot be checked
 * without a ticket a real key signed: an expired ticket, a ticket for another
 * account and a ticket for another device are all valid signatures, and a check
 * that could not produce one would be checking the refusal path only.</p>
 *
 * <p>The signer is checked against RFC 8032's published vectors before it is
 * used, so a ticket this file produces is the same ticket the service would.</p>
 */
final class TestKeys {

    private static final BigInteger Q = Edwards.Q;
    private static final BigInteger EIGHT = BigInteger.valueOf(8);

    private TestKeys() {
    }

    /** The public key of one seed, in the encoded form of 32 bytes. */
    static byte[] publicKey(byte[] seed) {
        return encode(Edwards.multiply(Edwards.BASE, scalar(seed)));
    }

    /** One signature of one message, for one seed. */
    static byte[] sign(byte[] seed, byte[] message) {
        byte[] hashed = sha512(seed);
        BigInteger a = little(clamp(hashed));
        byte[] prefix = new byte[32];
        System.arraycopy(hashed, 32, prefix, 0, 32);
        byte[] publicKey = encode(Edwards.multiply(Edwards.BASE, a));

        BigInteger r = little(sha512(prefix, message)).mod(Q);
        byte[] encodedR = encode(Edwards.multiply(Edwards.BASE, r));
        BigInteger k = little(sha512(encodedR, publicKey, message)).mod(Q);
        BigInteger s = r.add(k.multiply(a)).mod(Q);

        byte[] signature = new byte[64];
        System.arraycopy(encodedR, 0, signature, 0, 32);
        byte[] encodedS = little(s, 32);
        System.arraycopy(encodedS, 0, signature, 32, 32);
        return signature;
    }

    private static BigInteger scalar(byte[] seed) {
        return little(clamp(sha512(seed)));
    }

    private static byte[] clamp(byte[] hashed) {
        byte[] scalar = new byte[32];
        System.arraycopy(hashed, 0, scalar, 0, 32);
        scalar[0] = (byte) (scalar[0] & 248);
        scalar[31] = (byte) (scalar[31] & 127);
        scalar[31] = (byte) (scalar[31] | 64);
        return scalar;
    }

    private static byte[] encode(Edwards.Point point) {
        byte[] encoded = little(point.y, 32);
        if (point.x.testBit(0)) {
            encoded[31] = (byte) (encoded[31] | 0x80);
        }
        return encoded;
    }

    private static BigInteger little(byte[] value) {
        byte[] reversed = new byte[value.length];
        for (int index = 0; index < value.length; index++) {
            reversed[index] = value[value.length - 1 - index];
        }
        return new BigInteger(1, reversed);
    }

    private static byte[] little(BigInteger value, int length) {
        byte[] big = value.toByteArray();
        byte[] out = new byte[length];
        for (int index = 0; index < length && index < big.length; index++) {
            out[index] = big[big.length - 1 - index];
        }
        return out;
    }

    private static byte[] sha512(byte[]... parts) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-512");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-512 is not available", impossible);
        }
        for (byte[] part : parts) {
            digest.update(part);
        }
        return digest.digest();
    }
}
