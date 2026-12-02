package com.nebula.client.licence;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Log;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Locale;

/**
 * The launch ticket the launcher wrote, verified here rather than believed.
 *
 * <p>The launcher activates the licence, asks the service for a five-minute
 * ticket and writes it next to the account:</p>
 *
 * <pre>
 * &lt;gamedir&gt;/.nebula/licence.json
 * {"schema":1,"device":"9f2c…","ticket":"&lt;base64url(payload)&gt;.&lt;base64url(signature)&gt;"}
 * </pre>
 *
 * <p>This class does not trust that file, and does not trust the launcher's own
 * answer either: it verifies the Ed25519 signature with the public key compiled
 * into this build, then checks the account, the device and the expiry. A ticket
 * for another account, one signed for another device, a mutated payload and an
 * expired ticket are each refused, and each says which it was. The public key is
 * never taken from an answer: a key that arrived over the network would let the
 * answer verify itself.</p>
 *
 * <p>The state is recomputed when the file changes and when the account changes,
 * and the expiry is re-checked every tick, so a ticket that runs out mid-session
 * stops being active without a restart. Nothing here asks the network: a launch
 * that offline is either licensed by the ticket it holds or not licensed at all,
 * and this build says which.</p>
 */
public final class Licence {

    /** The file the launcher writes, inside the game directory's {@code .nebula}. */
    public static final String FILE_NAME = "licence.json";

    /**
     * The Ed25519 public key of the licence service, in base64.
     *
     * <p>It is compiled into this build on purpose: a key read from a file or
     * from an answer could be replaced along with the ticket, and then the
     * ticket would verify itself. A build with an empty value is one whose
     * operator has not generated the service's key yet: it verifies nothing and
     * reports {@link LicenceState#NO_KEY} rather than pretending.</p>
     *
     * <p>The service prints its key at startup and serves it at
     * {@code GET /v1/licence/key}; the value here is that key, byte for byte.
     * It is a public key, so it is not a secret and committing it is the
     * point.</p>
     */
    public static final String PUBLIC_KEY = "hANk1X6zohETYR7vRhyRrKSu6NwKdB6qzRKUo26ABmg=";

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int PUBLIC_KEY_BYTES = 32;
    private static final int DEVICE_HEX = 64;

    private final File file;
    private final String publicKey;

    private long stamp = Long.MIN_VALUE;
    private String account = "";

    private volatile LicenceState state = LicenceState.NOT_ACTIVATED;
    private volatile String detail = LicenceState.NOT_ACTIVATED.description();
    private volatile long expiresAt;

    public Licence(File gameDirectory) {
        this(gameDirectory, PUBLIC_KEY);
    }

    /** One build's own key, which is a constant in a release and a fixture in a check. */
    Licence(File gameDirectory, String publicKey) {
        this.file = new File(new File(gameDirectory, ".nebula"), FILE_NAME);
        this.publicKey = publicKey == null ? "" : publicKey.trim();
    }

    /** The state of the last check. */
    public LicenceState state() {
        return state;
    }

    /** One line about that state, which is what a window or a log shows. */
    public String detail() {
        return detail;
    }

    /** True while nothing a licence blocks may be drawn. */
    public boolean allowsCosmetics() {
        return !state.blocksCosmetics();
    }

    /** The file this build reads. */
    public File file() {
        return file;
    }

    /**
     * Re-reads the file when it or the account changed, and re-checks the
     * expiry every tick. It is called from the game's own tick, so it does no
     * more than one {@code isFile} and one {@code lastModified} when nothing
     * changed.
     */
    public void tick(String nebulaUuid) {
        String wanted = nebulaUuid == null ? "" : nebulaUuid.trim().toLowerCase(Locale.ROOT);
        long modified = file.isFile() ? file.lastModified() : 0L;
        if (modified != stamp || !wanted.equals(account)) {
            stamp = modified;
            account = wanted;
            check(wanted);
            return;
        }
        if (state == LicenceState.ACTIVE && now() >= expiresAt) {
            // A ticket that runs out while the game is open is a state, not a
            // request: the next launch asks the service again.
            set(LicenceState.EXPIRED, LicenceState.EXPIRED.description());
        }
    }

    /** One whole check, from the file to the state. */
    private void check(String nebulaUuid) {
        if (!file.isFile()) {
            set(LicenceState.NOT_ACTIVATED, LicenceState.NOT_ACTIVATED.description());
            return;
        }
        String text;
        try {
            text = new String(Files.readAllBytes(file.toPath()), UTF8);
        } catch (Exception broken) {
            set(LicenceState.UNREADABLE, LicenceState.UNREADABLE.description()
                    + ": " + file.getAbsolutePath());
            return;
        }
        JsonObject root;
        try {
            JsonElement parsed = new JsonParser().parse(text);
            if (!parsed.isJsonObject()) {
                throw new IllegalStateException("the document is not an object");
            }
            root = parsed.getAsJsonObject();
        } catch (RuntimeException broken) {
            set(LicenceState.UNREADABLE, LicenceState.UNREADABLE.description()
                    + ": the document is not an object");
            return;
        }

        if (publicKey.isEmpty()) {
            set(LicenceState.NO_KEY, LicenceState.NO_KEY.description());
            return;
        }
        byte[] key = decode(publicKey, false);
        if (key == null || key.length != PUBLIC_KEY_BYTES) {
            set(LicenceState.NO_KEY, LicenceState.NO_KEY.description()
                    + ": the key this build carries is not one");
            return;
        }

        String ticket = text(root, "ticket");
        String device = text(root, "device").toLowerCase(Locale.ROOT);
        int dot = ticket.indexOf('.');
        if (dot <= 0 || dot == ticket.length() - 1) {
            set(LicenceState.REFUSED, "the ticket is not two segments");
            return;
        }
        String encoded = ticket.substring(0, dot);
        String encodedSignature = ticket.substring(dot + 1);
        byte[] signature = decode(encodedSignature, true);
        if (signature == null || signature.length != 64) {
            set(LicenceState.REFUSED, "the ticket's signature is not 64 bytes");
            return;
        }
        // The signature is checked before a single field of the payload is
        // read: an unsigned payload is not one to reason about.
        if (!Ed25519.verify(key, encoded.getBytes(UTF8), signature)) {
            set(LicenceState.REFUSED, "the ticket is not signed by this product's key");
            return;
        }
        byte[] payload = decode(encoded, true);
        if (payload == null) {
            set(LicenceState.REFUSED, "the ticket's payload is not base64url");
            return;
        }
        LicenceTicket parsed = LicenceTicket.parse(new String(payload, UTF8));
        if (parsed == null) {
            set(LicenceState.REFUSED, "the ticket's payload is not one this build reads");
            return;
        }
        if (nebulaUuid.isEmpty()) {
            set(LicenceState.REFUSED, "the launcher named no Nebula account for this launch");
            return;
        }
        if (!parsed.subject().equals(nebulaUuid)) {
            set(LicenceState.REFUSED, "the ticket is for another Nebula account");
            return;
        }
        if (!isDigest(device)) {
            set(LicenceState.REFUSED, "the licence file names no device");
            return;
        }
        if (!parsed.device().equals(device)) {
            set(LicenceState.REFUSED, "the ticket was issued for another device");
            return;
        }
        long now = now();
        if (parsed.expiresAt() <= now) {
            expiresAt = parsed.expiresAt();
            set(LicenceState.EXPIRED, "the ticket expired at " + parsed.expiresAt());
            return;
        }
        expiresAt = parsed.expiresAt();
        set(LicenceState.ACTIVE, "licence " + parsed.licence() + " is active until "
                + parsed.expiresAt());
    }

    /** Records one state, and logs it only when it changed. */
    private void set(LicenceState next, String why) {
        boolean changed = next != state || !why.equals(detail);
        state = next;
        detail = why;
        if (!changed) {
            return;
        }
        if (next == LicenceState.ACTIVE) {
            Log.info("[nebula] licence: {}", why);
        } else {
            Log.warn("[nebula] licence: {}: {}", next.description(), why);
        }
    }

    private static long now() {
        return System.currentTimeMillis() / 1000L;
    }

    private static String text(JsonObject root, String name) {
        JsonElement element = root.get(name);
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        return element.getAsString().trim();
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

    /**
     * One base64 value, in the standard alphabet or in the URL one the ticket
     * is written in. It answers null rather than throwing: a ticket that is not
     * base64 is a refusal, not a crash.
     */
    private static byte[] decode(String value, boolean url) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return url ? Base64.getUrlDecoder().decode(value) : Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException notBase64) {
            return null;
        }
    }
}
