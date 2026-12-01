package com.nebula.client.licence;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Locale;

/**
 * The payload of one launch ticket: what the service signed, and what this build
 * reads before it believes a licence.
 *
 * <pre>
 * {"schema":1,"subject":"7c9e6679-7425-40de-944b-e07b7a56f9d2",
 *  "device":"9f2c…","licence":12,"issuedAt":1795000000,"expiresAt":1795000300}
 * </pre>
 *
 * <p>The subject is the Nebula account the licence belongs to, the device is the
 * SHA-256 of the launcher's device identifier, and the ticket lives for five
 * minutes: a launch inside that window needs no request, and the next one asks
 * the service again. Nothing here is trusted on its own — the signature is
 * checked before a payload is read at all — and the shape is checked after it,
 * so a signed ticket of another product is refused rather than half-read.</p>
 */
final class LicenceTicket {

    /** The schema this build reads, and the only one. */
    static final int SCHEMA = 1;

    private static final int DEVICE_HEX = 64;

    private final String subject;
    private final String device;
    private final long licence;
    private final long issuedAt;
    private final long expiresAt;

    private LicenceTicket(String subject, String device, long licence, long issuedAt,
            long expiresAt) {
        this.subject = subject;
        this.device = device;
        this.licence = licence;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
    }

    /** The Nebula account the licence belongs to, lower case. */
    String subject() {
        return subject;
    }

    /** The SHA-256 of the launcher's device identifier, lower case. */
    String device() {
        return device;
    }

    /** The licence's own number, which is what the service's row is keyed by. */
    long licence() {
        return licence;
    }

    /** When the service issued the ticket, in Unix seconds. */
    long issuedAt() {
        return issuedAt;
    }

    /** When the ticket stops being valid, in Unix seconds. */
    long expiresAt() {
        return expiresAt;
    }

    /**
     * The ticket in one JSON object, or null when the document is not one this
     * build reads: a missing field, a schema that is not this one, an account
     * that is not a UUID, a device that is not a digest and a lifetime that
     * makes no sense are all the same answer here.
     */
    static LicenceTicket parse(String payload) {
        if (payload == null || payload.isEmpty()) {
            return null;
        }
        JsonObject root;
        try {
            JsonElement parsed = new JsonParser().parse(payload);
            if (!parsed.isJsonObject()) {
                return null;
            }
            root = parsed.getAsJsonObject();
        } catch (RuntimeException notJson) {
            return null;
        }
        long schema;
        try {
            schema = root.get("schema").getAsLong();
        } catch (RuntimeException missing) {
            return null;
        }
        if (schema != SCHEMA) {
            return null;
        }
        String subject = text(root, "subject").toLowerCase(Locale.ROOT);
        if (!isUuid(subject)) {
            return null;
        }
        String device = text(root, "device").toLowerCase(Locale.ROOT);
        if (!isDigest(device)) {
            return null;
        }
        long licence;
        long issuedAt;
        long expiresAt;
        try {
            licence = root.get("licence").getAsLong();
            issuedAt = root.get("issuedAt").getAsLong();
            expiresAt = root.get("expiresAt").getAsLong();
        } catch (RuntimeException missing) {
            return null;
        }
        if (licence <= 0L || issuedAt <= 0L || expiresAt <= issuedAt) {
            return null;
        }
        return new LicenceTicket(subject, device, licence, issuedAt, expiresAt);
    }

    private static String text(JsonObject root, String name) {
        JsonElement element = root.get(name);
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        return element.getAsString().trim();
    }

    private static boolean isUuid(String value) {
        if (value.length() != 36) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            boolean dash = index == 8 || index == 13 || index == 18 || index == 23;
            if (dash) {
                if (character != '-') {
                    return false;
                }
                continue;
            }
            boolean hex = (character >= '0' && character <= '9')
                    || (character >= 'a' && character <= 'f');
            if (!hex) {
                return false;
            }
        }
        return true;
    }

    private static boolean isDigest(String value) {
        if (value.length() != DEVICE_HEX) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            boolean hex = (character >= '0' && character <= '9')
                    || (character >= 'a' && character <= 'f');
            if (!hex) {
                return false;
            }
        }
        return true;
    }
}
