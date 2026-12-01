package com.nebula.client.licence;

import java.math.BigInteger;

/**
 * The Edwards curve a launch ticket is signed on: {@code -x^2 + y^2 = 1 + d x^2
 * y^2} over {@code 2^255 - 19}.
 *
 * <p>It is here because Java 8 has no Ed25519 at all, and because writing the
 * group arithmetic inside a verification method would hide it from every other
 * reader. The equations are the ones RFC 8032's own reference implementation
 * uses (§6, public domain), in affine coordinates: slower than the reference's
 * extended ones, and easier to check line by line. A launch is verified once or
 * twice, so a few milliseconds are not worth an unreadable function.</p>
 *
 * <p>Nothing here keeps a secret: it is verification's half of the curve.
 * Signing is the service's, with the private key this build never holds.</p>
 */
final class Edwards {

    /** The field: 2^255 - 19. */
    static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19));

    /** The order of the base point: 2^252 + 27742317777372353535851937790883648493. */
    static final BigInteger Q = BigInteger.ONE.shiftLeft(252)
            .add(new BigInteger("27742317777372353535851937790883648493"));

    private static final BigInteger ONE = BigInteger.ONE;
    private static final BigInteger TWO = BigInteger.valueOf(2);
    private static final BigInteger D = BigInteger.valueOf(-121665)
            .multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P);
    private static final BigInteger SQRT_MINUS_ONE = TWO.modPow(P.subtract(ONE).shiftRight(2), P);

    /** The neutral element: (0, 1). */
    static final Point IDENTITY = new Point(BigInteger.ZERO, ONE);

    /** The base point: y = 4/5, and x even. */
    static final Point BASE = base();

    private Edwards() {
    }

    /** One point, in affine coordinates. */
    static final class Point {

        final BigInteger x;
        final BigInteger y;

        Point(BigInteger x, BigInteger y) {
            this.x = x;
            this.y = y;
        }
    }

    /**
     * The sum of two points, with the complete addition law of this curve:
     * {@code x3 = (x1 y2 + x2 y1) / (1 + d x1 x2 y1 y2)} and
     * {@code y3 = (y1 y2 + x1 x2) / (1 - d x1 x2 y1 y2)}.
     */
    static Point add(Point first, Point second) {
        BigInteger x1y2 = first.x.multiply(second.y).mod(P);
        BigInteger x2y1 = second.x.multiply(first.y).mod(P);
        BigInteger y1y2 = first.y.multiply(second.y).mod(P);
        BigInteger x1x2 = first.x.multiply(second.x).mod(P);
        BigInteger d = D.multiply(x1x2).multiply(y1y2).mod(P);
        BigInteger x = x1y2.add(x2y1).mod(P).multiply(ONE.add(d).mod(P).modInverse(P)).mod(P);
        BigInteger y = y1y2.add(x1x2).mod(P).multiply(ONE.subtract(d).mod(P).modInverse(P)).mod(P);
        return new Point(x, y);
    }

    /** A scalar multiple, by double and add. */
    static Point multiply(Point point, BigInteger scalar) {
        Point result = IDENTITY;
        Point addend = point;
        for (int bit = 0; bit < 256; bit++) {
            if (scalar.testBit(bit)) {
                result = add(result, addend);
            }
            addend = add(addend, addend);
        }
        return result;
    }

    /**
     * The point of 32 encoded bytes, or null when the bytes are not one: the
     * sign bit is the top bit of the last byte, and the other 255 are y.
     */
    static Point decode(byte[] encoded) {
        if (encoded == null || encoded.length != 32) {
            return null;
        }
        byte[] copy = encoded.clone();
        int sign = (copy[31] >> 7) & 0x01;
        copy[31] = (byte) (copy[31] & 0x7f);
        BigInteger y = fromLittleEndian(copy);
        if (y.compareTo(P) >= 0) {
            return null;
        }
        BigInteger yy = y.multiply(y).mod(P);
        BigInteger u = yy.subtract(ONE).mod(P);
        BigInteger v = D.multiply(yy).add(ONE).mod(P);
        // A v of zero has no inverse, and no point of this curve has it.
        BigInteger x = sqrt(u.multiply(v.modInverse(P)).mod(P));
        if (x == null) {
            return null;
        }
        if (x.signum() == 0 && sign == 1) {
            // Zero has no negative: a point encoded as its own negative is not
            // a point RFC 8032 accepts.
            return null;
        }
        if ((x.testBit(0) ? 1 : 0) != sign) {
            x = P.subtract(x);
        }
        return new Point(x, y);
    }

    /** True when two points are the same. */
    static boolean same(Point first, Point second) {
        return first.x.equals(second.x) && first.y.equals(second.y);
    }

    /** A value of 32 little-endian bytes, which is how RFC 8032 encodes one. */
    static BigInteger fromLittleEndian(byte[] value) {
        byte[] reversed = new byte[value.length];
        for (int index = 0; index < value.length; index++) {
            reversed[index] = value[value.length - 1 - index];
        }
        return new BigInteger(1, reversed);
    }

    /** The square root modulo the field, or null when the value has none. */
    private static BigInteger sqrt(BigInteger value) {
        BigInteger x = value.modPow(P.add(BigInteger.valueOf(3)).shiftRight(3), P);
        if (x.multiply(x).mod(P).equals(value)) {
            return x;
        }
        x = x.multiply(SQRT_MINUS_ONE).mod(P);
        if (x.multiply(x).mod(P).equals(value)) {
            return x;
        }
        return null;
    }

    private static Point base() {
        BigInteger y = BigInteger.valueOf(4)
                .multiply(BigInteger.valueOf(5).modInverse(P)).mod(P);
        BigInteger yy = y.multiply(y).mod(P);
        BigInteger u = yy.subtract(ONE).mod(P);
        BigInteger v = D.multiply(yy).add(ONE).mod(P);
        BigInteger x = sqrt(u.multiply(v.modInverse(P)).mod(P));
        if (x == null) {
            throw new IllegalStateException("Ed25519: the base point is not on the curve");
        }
        if (x.testBit(0)) {
            x = P.subtract(x);
        }
        return new Point(x, y);
    }
}
