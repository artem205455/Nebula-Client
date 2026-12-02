package com.nebula.client.licence;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Base64;

/**
 * What the build can check about the launch ticket without a game and without a
 * server: the signature against RFC 8032's published vectors, the refusals, and
 * the state the licence file produces.
 *
 * <p>The RFC's vectors are the independent truth here: if the verification were
 * wrong in the same way as a signer written beside it, both would still disagree
 * with the published signatures. The signer is then checked against the same
 * vectors, so the tickets the later checks build are tickets the service would
 * have signed.</p>
 *
 * <p>Nothing here is a licence and no private key of the product's is used: the
 * seed is RFC 8032's own test seed, which is published in the RFC.</p>
 */
public final class LicenceCheck {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int FAILED = 1;

    /** RFC 8032 §7.1 TEST 1: an empty message. */
    private static final String SEED_1 =
            "9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60";
    private static final String PUBLIC_1 =
            "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a";
    private static final String SIGNATURE_1 =
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155"
            + "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b";

    /** RFC 8032 §7.1 TEST 2: one byte. */
    private static final String SEED_2 =
            "4ccd089b28ff96da9db6c346ec114e0f5b8a319f35aba624da8cf6ed4fb8a6fb";
    private static final String PUBLIC_2 =
            "3d4017c3e843895a92b70aa74d1b7ebc9c982ccf2ec4968cc0cd55f12af4660c";
    private static final String MESSAGE_2 = "72";
    private static final String SIGNATURE_2 =
            "92a009a9f0d4cab8720e820b5f642540a2b27b5416503f8fb3762223ebdb69da"
            + "085ac1e43e15996e458f3613d0f11d8c387b2eaeb4302aeeb00d291612bb0c00";

    /** RFC 8032 §7.1 TEST 3: two bytes. */
    private static final String SEED_3 =
            "c5aa8df43f9f837bedb7442f31dcb7b166d38535076f094b85ce3a2e0b4458f7";
    private static final String PUBLIC_3 =
            "fc51cd8e6218a1a38da47ed00230f0580816ed13ba3303ac5deb911548908025";
    private static final String MESSAGE_3 = "af82";
    private static final String SIGNATURE_3 =
            "6291d657deec24024827e69c3abe01a30ce548a284743a445e3680d7db5ac3ac"
            + "18ff9b538d16f290ae67f760984dc6594a7c15e9716ed28dc027beceea1ec40a";

    private static final String ACCOUNT = "7c9e6679-7425-40de-944b-e07b7a56f9d2";
    private static final String DEVICE =
            "9f2c1d3e4f5a6b7c8d9e0f1a2b3c4d5e6f708192a3b4c5d6e7f8091a2b3c4d5e";

    private static int checks;

    private LicenceCheck() {
    }

    public static void main(String[] args) throws Exception {
        checkThePinnedKey();
        checkTheSignatureAgainstTheRFCVectors();
        checkAMutatedTicketIsRefused();
        checkTheLicenceFileIsReadAsItIs();
        checkTheExpiry();
        checkAnotherAccountOrDeviceIsRefused();
        checkAnUnreadableFileIsNotACrash();
        checkABuildWithoutAKeyVerifiesNothing();
        System.out.println("nebula: " + checks + " licence checks passed");
    }

    /**
     * The key this build pins: 32 bytes, and the fingerprint the launcher and the
     * service are documented with. A key that decodes to anything else, or one
     * whose digest is not the published one, is a build that would refuse every
     * real ticket — so it fails here rather than at a player's launch.
     */
    private static void checkThePinnedKey() throws Exception {
        byte[] key = java.util.Base64.getDecoder().decode(Licence.PUBLIC_KEY);
        equal("the pinned key is 32 bytes", Integer.valueOf(32), Integer.valueOf(key.length));
        StringBuilder hex = new StringBuilder();
        for (byte one : key) {
            hex.append(Character.forDigit((one >> 4) & 0xf, 16));
            hex.append(Character.forDigit(one & 0xf, 16));
        }
        equal("the pinned key in hexadecimal",
                "840364d57eb3a21113611eef461c91aca4aee8dc0a741eaacd1294a36e800668",
                hex.toString());
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(key);
        StringBuilder fingerprint = new StringBuilder();
        for (byte one : digest) {
            fingerprint.append(Character.forDigit((one >> 4) & 0xf, 16));
            fingerprint.append(Character.forDigit(one & 0xf, 16));
        }
        equal("the pinned key's fingerprint",
                "5b51f7c65a438621cd73b06636b6be5540541a65a6a1b9d5ad1cdddac99dcc91",
                fingerprint.toString());
        truth("this build pins a key", !Licence.PUBLIC_KEY.isEmpty());
    }

    private static void checkTheSignatureAgainstTheRFCVectors() {
        byte[] seed1 = hex(SEED_1);
        byte[] public1 = hex(PUBLIC_1);
        byte[] signature1 = hex(SIGNATURE_1);
        equal("TEST 1 public key", PUBLIC_1, hex(TestKeys.publicKey(seed1)));
        equal("TEST 1 signature", SIGNATURE_1, hex(TestKeys.sign(seed1, new byte[0])));
        truth("TEST 1 verifies", Ed25519.verify(public1, new byte[0], signature1));

        byte[] seed2 = hex(SEED_2);
        byte[] message2 = hex(MESSAGE_2);
        equal("TEST 2 public key", PUBLIC_2, hex(TestKeys.publicKey(seed2)));
        equal("TEST 2 signature", SIGNATURE_2, hex(TestKeys.sign(seed2, message2)));
        truth("TEST 2 verifies",
                Ed25519.verify(hex(PUBLIC_2), message2, hex(SIGNATURE_2)));

        byte[] seed3 = hex(SEED_3);
        byte[] message3 = hex(MESSAGE_3);
        equal("TEST 3 public key", PUBLIC_3, hex(TestKeys.publicKey(seed3)));
        equal("TEST 3 signature", SIGNATURE_3, hex(TestKeys.sign(seed3, message3)));
        truth("TEST 3 verifies",
                Ed25519.verify(hex(PUBLIC_3), message3, hex(SIGNATURE_3)));
    }

    private static void checkAMutatedTicketIsRefused() {
        byte[] publicKey = hex(PUBLIC_3);
        byte[] message = hex(MESSAGE_3);
        byte[] signature = hex(SIGNATURE_3);

        byte[] mutatedSignature = signature.clone();
        mutatedSignature[0] = (byte) (mutatedSignature[0] ^ 0x01);
        falsity("a mutated signature", Ed25519.verify(publicKey, message, mutatedSignature));

        byte[] mutatedMessage = message.clone();
        mutatedMessage[0] = (byte) (mutatedMessage[0] ^ 0x01);
        falsity("a mutated message", Ed25519.verify(publicKey, mutatedMessage, signature));

        byte[] otherKey = hex(PUBLIC_1);
        falsity("another key", Ed25519.verify(otherKey, message, signature));

        // S is reduced: a signature with S + Q is the same signature to a naive
        // check, and RFC 8032 refuses it.
        java.math.BigInteger s = Edwards.fromLittleEndian(
                java.util.Arrays.copyOfRange(signature, 32, 64)).add(Edwards.Q);
        byte[] unreduced = signature.clone();
        byte[] encodedS = little(s, 32);
        System.arraycopy(encodedS, 0, unreduced, 32, 32);
        falsity("an unreduced S", Ed25519.verify(publicKey, message, unreduced));

        falsity("a short signature", Ed25519.verify(publicKey, message, new byte[63]));
        falsity("no signature", Ed25519.verify(publicKey, message, null));
        falsity("a short key", Ed25519.verify(new byte[31], message, signature));
        falsity("a key that is not a point", Ed25519.verify(new byte[32], message, signature));
    }

    private static void checkTheLicenceFileIsReadAsItIs() throws Exception {
        byte[] seed = hex(SEED_3);
        File directory = directory();
        long now = now();

        Licence licence = new Licence(directory, publicKey(seed));
        licence.tick(ACCOUNT);
        equal("no file is no activation", LicenceState.NOT_ACTIVATED, licence.state());
        truth("an unactivated licence does not block", licence.allowsCosmetics());

        write(directory, ticket(seed, ACCOUNT, DEVICE, 12L, now - 30L, now + 300L));
        licence.tick(ACCOUNT);
        equal("a ticket this build signed", LicenceState.ACTIVE, licence.state());
        truth("an active licence is verified", licence.state().active());
        truth("an active licence does not block", licence.allowsCosmetics());
    }

    private static void checkTheExpiry() throws Exception {
        byte[] seed = hex(SEED_3);
        File directory = directory();
        long now = now();
        Licence licence = new Licence(directory, publicKey(seed));

        write(directory, ticket(seed, ACCOUNT, DEVICE, 12L, now - 600L, now - 60L));
        licence.tick(ACCOUNT);
        equal("an expired ticket", LicenceState.EXPIRED, licence.state());
        falsity("an expired licence blocks", licence.allowsCosmetics());
    }

    private static void checkAnotherAccountOrDeviceIsRefused() throws Exception {
        byte[] seed = hex(SEED_3);
        long now = now();

        File otherAccount = directory();
        Licence licence = new Licence(otherAccount, publicKey(seed));
        write(otherAccount, ticket(seed, "00000000-0000-4000-8000-000000000000",
                DEVICE, 12L, now - 30L, now + 300L));
        licence.tick(ACCOUNT);
        equal("another account", LicenceState.REFUSED, licence.state());
        falsity("a ticket for another account blocks", licence.allowsCosmetics());

        File otherDevice = directory();
        Licence device = new Licence(otherDevice, publicKey(seed));
        String another =
                "0000000000000000000000000000000000000000000000000000000000000001";
        write(otherDevice, ticket(seed, ACCOUNT, another, 12L, now - 30L, now + 300L));
        device.tick(ACCOUNT);
        equal("another device", LicenceState.REFUSED, device.state());

        // A payload that was changed after the service signed it is not a
        // ticket, whatever it says.
        File changed = directory();
        Licence mutated = new Licence(changed, publicKey(seed));
        String valid = ticket(seed, ACCOUNT, DEVICE, 12L, now - 30L, now + 300L);
        String payload = valid.substring(0, valid.indexOf('.'));
        String signature = valid.substring(valid.indexOf('.') + 1);
        String replaced = new String(Base64.getUrlDecoder().decode(payload), UTF8)
                .replace("\"licence\":12", "\"licence\":13");
        write(changed, Base64.getUrlEncoder().withoutPadding()
                .encodeToString(replaced.getBytes(UTF8)) + "." + signature);
        mutated.tick(ACCOUNT);
        equal("a changed payload", LicenceState.REFUSED, mutated.state());

        File garbage = directory();
        Licence broken = new Licence(garbage, publicKey(seed));
        writeRaw(garbage, "{\"schema\":1,\"device\":\"" + DEVICE + "\",\"ticket\":\"not a ticket\"}");
        broken.tick(ACCOUNT);
        equal("a ticket that is not two segments", LicenceState.REFUSED, broken.state());
    }

    private static void checkAnUnreadableFileIsNotACrash() throws Exception {
        byte[] seed = hex(SEED_3);

        File broken = directory();
        Licence licence = new Licence(broken, publicKey(seed));
        writeRaw(broken, "not json at all");
        licence.tick(ACCOUNT);
        equal("a document that is not JSON", LicenceState.UNREADABLE, licence.state());
        truth("an unreadable file does not block", licence.allowsCosmetics());

        File missingTicket = directory();
        Licence empty = new Licence(missingTicket, publicKey(seed));
        writeRaw(missingTicket, "{\"schema\":1}");
        empty.tick(ACCOUNT);
        equal("a file with no ticket", LicenceState.REFUSED, empty.state());
    }

    private static void checkABuildWithoutAKeyVerifiesNothing() throws Exception {
        File directory = directory();
        Licence licence = new Licence(directory, "");
        write(directory, ticket(hex(SEED_3), ACCOUNT, DEVICE, 12L, now() - 30L, now() + 300L));
        licence.tick(ACCOUNT);
        equal("a build with no key", LicenceState.NO_KEY, licence.state());
        falsity("a build with no key claims a verified licence",
                licence.state().active());
    }

    // --- the pieces ------------------------------------------------------

    private static File directory() throws Exception {
        File directory = Files.createTempDirectory("nebula-licence").toFile();
        directory.deleteOnExit();
        return directory;
    }

    private static void write(File gameDirectory, String ticket) throws Exception {
        writeRaw(gameDirectory, "{\"schema\":1,\"device\":\"" + DEVICE
                + "\",\"ticket\":\"" + ticket + "\"}");
    }

    private static void writeRaw(File gameDirectory, String document) throws Exception {
        File nebula = new File(gameDirectory, ".nebula");
        if (!nebula.isDirectory() && !nebula.mkdirs()) {
            fail("the .nebula folder could not be made");
        }
        File file = new File(nebula, Licence.FILE_NAME);
        Files.write(file.toPath(), document.getBytes(UTF8));
        // A ticket check re-reads only a file whose timestamp changed, and two
        // scenarios in the same millisecond would otherwise share a state.
        if (!file.setLastModified(file.lastModified() + 1000L * (checks + 1))) {
            fail("the licence file's timestamp could not be set");
        }
    }

    private static String ticket(byte[] seed, String subject, String device, long licence,
            long issuedAt, long expiresAt) {
        String payload = "{\"schema\":1,\"subject\":\"" + subject + "\",\"device\":\""
                + device + "\",\"licence\":" + licence + ",\"issuedAt\":" + issuedAt
                + ",\"expiresAt\":" + expiresAt + "}";
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(UTF8));
        byte[] signature = TestKeys.sign(seed, encoded.getBytes(UTF8));
        return encoded + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
    }

    private static String publicKey(byte[] seed) {
        return Base64.getEncoder().encodeToString(TestKeys.publicKey(seed));
    }

    private static long now() {
        return System.currentTimeMillis() / 1000L;
    }

    private static byte[] hex(String value) {
        byte[] out = new byte[value.length() / 2];
        for (int index = 0; index < out.length; index++) {
            out[index] = (byte) Integer.parseInt(value.substring(index * 2, index * 2 + 2), 16);
        }
        return out;
    }

    private static String hex(byte[] value) {
        StringBuilder text = new StringBuilder(value.length * 2);
        for (byte one : value) {
            text.append(Character.forDigit((one >> 4) & 0xf, 16));
            text.append(Character.forDigit(one & 0xf, 16));
        }
        return text.toString();
    }

    private static byte[] little(java.math.BigInteger value, int length) {
        byte[] big = value.toByteArray();
        byte[] out = new byte[length];
        for (int index = 0; index < length && index < big.length; index++) {
            out[index] = big[big.length - 1 - index];
        }
        return out;
    }

    private static void truth(String what, boolean value) {
        if (!value) {
            fail(what);
        }
        checks++;
    }

    private static void falsity(String what, boolean value) {
        if (value) {
            fail(what);
        }
        checks++;
    }

    private static void equal(String what, Object expected, Object actual) {
        boolean same = expected == null ? actual == null : expected.equals(actual);
        if (!same) {
            fail(what + ": expected " + expected + ", got " + actual);
        }
        checks++;
    }

    private static void fail(String message) {
        System.out.println("nebula: " + message);
        System.exit(FAILED);
    }
}
