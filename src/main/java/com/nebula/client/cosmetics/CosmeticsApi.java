package com.nebula.client.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.nebula.client.core.Brand;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The API the game itself uses, and the two images it names.
 *
 * <p>Three calls of the batch contract, all public and none with a token (the
 * mod holds none, §7 of the contract):</p>
 *
 * <ul>
 *   <li>{@code POST /v1/lookup/minecraft} — up to 64 Minecraft UUIDs, and the
 *       Nebula UUID each of them is linked to (§2.4);</li>
 *   <li>{@code POST /v1/cosmetics} — up to 64 Nebula UUIDs, and the skin, the
 *       cape and the version of each (§6.4);</li>
 *   <li>{@code GET} of the two image addresses that answer names
 *       ({@code /v1/users/{u}/skin.png}, {@code /v1/capes/{id}/image.png}).</li>
 * </ul>
 *
 * <p>And the profile call, on the product's main domain:</p>
 *
 * <ul>
 *   <li>{@code GET /api/client/cosmetics?nick=<minecraft name>} — the skin and
 *       the cape of the account that plays under that name. It is the profile
 *       the launcher named, so it is asked every round and never held on disk
 *       ({@link #localPlayer}).</li>
 * </ul>
 *
 * <p>Every call runs on the cosmetics worker, never on the game thread: a
 * request on the thread that draws the world would be a stutter, and a server
 * list would wait for it. Each call has a connect timeout of four seconds and a
 * read timeout of six, at most two attempts, and a pause between them: a
 * service that is down answers as an {@link CosmeticsException} within twelve
 * seconds, and the caller keeps drawing the game's own skins.</p>
 *
 * <p>A batch is never retried on a 4xx: the request itself was refused, so a
 * second copy would be refused too. A 429 carries the wait the answer names,
 * and the caller paces the next batch by it — the batch is one a minute per
 * address (§5), which the caller spends deliberately.</p>
 *
 * <p>Nothing is followed and nothing is guessed: a redirect is not followed
 * (the address of an image is the one the answer named, and a redirect could
 * point elsewhere), and an image that is not https is refused before a request
 * is made.</p>
 */
public final class CosmeticsApi {

    /** The most UUIDs one batch may carry (§5), and the most a caller sends. */
    public static final int MAX_UUIDS = 64;

    /** The length of a Minecraft display name. */
    private static final int MAX_NICK = 16;

    private static final int CONNECT_TIMEOUT_MS = 4000;
    private static final int READ_TIMEOUT_MS = 6000;
    private static final int ATTEMPTS = 2;
    private static final long BACKOFF_MS = 800L;
    private static final int MAX_ANSWER_BYTES = 1 << 20;
    private static final int MAX_IMAGE_BYTES = 64 << 10;
    private static final long DEFAULT_RETRY_MS = 60_000L;
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final byte[] PNG_SIGNATURE = {
        (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A,
    };

    private final String base;

    public CosmeticsApi(String base) {
        String trimmed = base == null ? "" : base.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        this.base = trimmed;
    }

    public String base() {
        return base;
    }

    /**
     * The Nebula UUID of each Minecraft UUID that is linked, and nothing for the
     * others: a tab list with one player who has no Nebula profile gets the
     * rest (§2.4).
     */
    public Map<UUID, String> lookup(Collection<UUID> minecraft) throws CosmeticsException {
        Map<UUID, String> linked = new HashMap<UUID, String>();
        List<UUID> asked = distinctMinecraft(minecraft);
        if (asked.isEmpty()) {
            return linked;
        }
        JsonObject request = new JsonObject();
        JsonArray uuids = new JsonArray();
        for (UUID uuid : asked) {
            uuids.add(new JsonPrimitive(uuid.toString()));
        }
        request.add("minecraftUuids", uuids);

        JsonObject answer = post("/v1/lookup/minecraft", request.toString());
        JsonElement results = answer.get("results");
        if (results == null || !results.isJsonArray()) {
            throw unexpected("the lookup answer has no results");
        }
        for (JsonElement element : results.getAsJsonArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            UUID owner = parseUuid(string(entry, "minecraftUuid"));
            String nebula = string(entry, "nebulaUuid").toLowerCase(Locale.ROOT);
            if (owner == null || !isUuid(nebula)) {
                continue;
            }
            linked.put(owner, nebula);
        }
        return linked;
    }

    /** The cosmetics of each Nebula UUID the answer names, keyed by that UUID. */
    public Map<String, PlayerCosmetics> cosmetics(Collection<String> nebulaUuids)
            throws CosmeticsException {
        Map<String, PlayerCosmetics> players = new HashMap<String, PlayerCosmetics>();
        Set<String> asked = new LinkedHashSet<String>();
        for (String raw : nebulaUuids) {
            String uuid = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
            if (isUuid(uuid)) {
                asked.add(uuid);
            }
            if (asked.size() >= MAX_UUIDS) {
                break;
            }
        }
        if (asked.isEmpty()) {
            return players;
        }
        JsonObject request = new JsonObject();
        JsonArray uuids = new JsonArray();
        for (String uuid : asked) {
            uuids.add(new JsonPrimitive(uuid));
        }
        request.add("nebulaUuids", uuids);

        JsonObject answer = post("/v1/cosmetics", request.toString());
        JsonElement entries = answer.get("players");
        if (entries == null || !entries.isJsonArray()) {
            throw unexpected("the cosmetics answer has no players");
        }
        for (JsonElement element : entries.getAsJsonArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            PlayerCosmetics player = PlayerCosmetics.parse(element.getAsJsonObject());
            if (player != null) {
                players.put(player.nebulaUuid(), player);
            }
        }
        return players;
    }

    /**
     * One PNG: a skin or a cape, and the bytes must be the image the answer
     * named when the answer named a digest.
     *
     * <p>The address is checked against this API's own origin — an address in
     * an answer is data, not a permission — and a body that named a digest is
     * checked against it, so a substituted or a damaged file is refused before
     * a decoder or the game sees it. An answer that named an address and no
     * digest is checked as a PNG and by its shape where it is decoded. A
     * redirect is not followed either: the only image fetched is the one the
     * answer named.</p>
     */
    public byte[] image(String key, String address, boolean verified) throws CosmeticsException {
        if (key == null || key.isEmpty()) {
            throw new CosmeticsException("an image was asked for without its name",
                    0, 0L, null);
        }
        if (!ImageOrigin.trusted(base, address)) {
            throw new CosmeticsException("a cosmetic image is not on this API's origin",
                    0, 0L, null);
        }
        IOException last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                Answer answer = exchange("GET", address, null, MAX_IMAGE_BYTES);
                if (answer.status >= 300 && answer.status < 400) {
                    // A redirect is never followed: the address of an image
                    // is the one the answer named.
                    throw unexpected("a cosmetic image answered a redirect: "
                            + answer.status);
                }
                if (answer.status == 200) {
                    if (!isPNG(answer.body)) {
                        throw unexpected("an image is not a PNG");
                    }
                    if (verified && !Digests.matches(answer.body, key)) {
                        // The file is not the image the answer named: a
                        // substituted or damaged file is refused here.
                        throw unexpected("an image does not match its digest");
                    }
                    return answer.body;
                }
                if (answer.status >= 500) {
                    if (attempt < ATTEMPTS) {
                        pause(BACKOFF_MS * attempt);
                        continue;
                    }
                    throw refused(answer, "the image answered " + answer.status);
                }
                throw refused(answer, "the image answered " + answer.status);
            } catch (IOException error) {
                last = error;
                if (attempt < ATTEMPTS) {
                    pause(BACKOFF_MS * attempt);
                }
            }
        }
        throw new CosmeticsException("the cosmetic image could not be fetched",
                0, 0L, last);
    }

    /**
     * The cosmetics of the profile the launcher named: one Minecraft name, and
     * the skin and cape the account that holds it shows now.
     *
     * <p>It is the product's main domain, not the distribution host: the game
     * asks the address a player already has, and the releases keep theirs. The
     * answer is asked for every round and never held on this disk, so a change
     * in the Dashboard is drawn at the next one; a name the service does not
     * know, or a name two accounts hold, is nothing drawn — the game keeps its
     * own skin, and the log says which of the two it was.</p>
     */
    public PlayerCosmetics localPlayer(String nick, String nebulaUuid) throws CosmeticsException {
        String name = nick == null ? "" : nick.trim();
        if (!validNick(name)) {
            throw unexpected("a Minecraft name is 1 to 16 letters, digits or underscores");
        }
        String address = origin() + "/api/client/cosmetics?nick=" + name;
        IOException last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                Answer answer = exchange("GET", address, null, MAX_ANSWER_BYTES);
                if (answer.status == 200) {
                    return PlayerCosmetics.local(name, nebulaUuid,
                            object(answer, "GET /api/client/cosmetics"));
                }
                if (answer.status == 404 || answer.status == 409) {
                    // No profile under that name, or one name two accounts
                    // hold: neither is an account to draw, and both are the
                    // same answer here.
                    return PlayerCosmetics.none(name);
                }
                if (answer.status >= 500) {
                    if (attempt < ATTEMPTS) {
                        pause(BACKOFF_MS * attempt);
                        continue;
                    }
                    throw refused(answer, "the profile answered " + answer.status);
                }
                throw refused(answer, "the profile answered " + answer.status);
            } catch (IOException error) {
                last = error;
                if (attempt < ATTEMPTS) {
                    pause(BACKOFF_MS * attempt);
                }
            }
        }
        throw new CosmeticsException("the cosmetics API could not be reached: " + origin(),
                0, 0L, last);
    }

    /**
     * The product's own address: the API base without its own prefix.
     *
     * <p>The profile route is a second path on the same process, so a build
     * that names the API base names the profile's host as well and no second
     * address is a setting.</p>
     */
    public String origin() {
        int cut = base.indexOf("/api/");
        return cut > 0 ? base.substring(0, cut) : base;
    }

    private JsonObject post(String path, String body) throws CosmeticsException {
        IOException last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                Answer answer = exchange("POST", base + path, body.getBytes(UTF8),
                        MAX_ANSWER_BYTES);
                if (answer.status == 200) {
                    try {
                        JsonElement parsed = new JsonParser().parse(new String(answer.body, UTF8));
                        if (!parsed.isJsonObject()) {
                            throw unexpected("the answer is not an object: " + path);
                        }
                        return parsed.getAsJsonObject();
                    } catch (RuntimeException broken) {
                        // A page that answered instead of JSON is a refused
                        // answer, not a crash of the worker.
                        throw unexpected("the answer is not JSON: " + path);
                    }
                }
                if (answer.status >= 500) {
                    if (attempt < ATTEMPTS) {
                        pause(BACKOFF_MS * attempt);
                        continue;
                    }
                    throw refused(answer, path + " answered " + answer.status);
                }
                // A 4xx is the request's own refusal: a second copy of it
                // would be refused too, so it is not sent.
                throw refused(answer, path + " answered " + answer.status);
            } catch (IOException error) {
                last = error;
                if (attempt < ATTEMPTS) {
                    pause(BACKOFF_MS * attempt);
                }
            }
        }
        throw new CosmeticsException("the cosmetics API could not be reached: " + base,
                0, 0L, last);
    }

    private Answer exchange(String method, String address, byte[] body, int cap)
            throws IOException, CosmeticsException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setUseCaches(false);
            // The address is the one an answer named, and a redirect could
            // point somewhere else: it is not followed.
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "NebulaClient/" + Brand.VERSION);
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setFixedLengthStreamingMode(body.length);
                OutputStream output = connection.getOutputStream();
                try {
                    output.write(body);
                } finally {
                    output.close();
                }
            }
            int status = connection.getResponseCode();
            InputStream input = status >= 400 ? connection.getErrorStream()
                    : connection.getInputStream();
            return new Answer(status, read(input, cap));
        } finally {
            connection.disconnect();
        }
    }

    private static byte[] read(InputStream input, int cap) throws IOException {
        if (input == null) {
            return new byte[0];
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int total = 0;
            int read = input.read(chunk);
            while (read > 0) {
                total += read;
                if (total > cap) {
                    throw new IOException("the answer is larger than " + cap + " bytes");
                }
                buffer.write(chunk, 0, read);
                read = input.read(chunk);
            }
            return buffer.toByteArray();
        } finally {
            input.close();
        }
    }

    private static CosmeticsException refused(Answer answer, String what) {
        long wait = 0L;
        String message = "";
        String code = "";
        try {
            JsonElement parsed = new JsonParser().parse(new String(answer.body, UTF8));
            if (parsed.isJsonObject()) {
                JsonObject body = parsed.getAsJsonObject();
                message = string(body, "message");
                code = string(body, "error");
                JsonElement retry = body.get("retryAfter");
                if (retry != null && retry.isJsonPrimitive()) {
                    wait = retry.getAsLong() * 1000L;
                }
            }
        } catch (RuntimeException ignored) {
            // A refusal that is not JSON is still a refusal: the status is
            // what the caller acts on.
        }
        if (answer.status == 429 && wait <= 0L) {
            wait = DEFAULT_RETRY_MS;
        }
        StringBuilder text = new StringBuilder(what);
        if (!code.isEmpty()) {
            text.append(" (").append(code).append(')');
        }
        if (!message.isEmpty()) {
            text.append(": ").append(message);
        }
        return new CosmeticsException(text.toString(), answer.status, wait, null);
    }

    private static CosmeticsException unexpected(String what) {
        return new CosmeticsException(what, 0, 0L, null);
    }

    /** One answer body, or a refusal when it is not one JSON object. */
    private static JsonObject object(Answer answer, String what) throws CosmeticsException {
        try {
            JsonElement parsed = new JsonParser().parse(new String(answer.body, UTF8));
            if (!parsed.isJsonObject()) {
                throw unexpected("the answer is not an object: " + what);
            }
            return parsed.getAsJsonObject();
        } catch (RuntimeException broken) {
            // A page that answered instead of JSON is a refused answer, not a
            // crash of the worker.
            throw unexpected("the answer is not JSON: " + what);
        }
    }

    /** True when a value is a Minecraft display name. */
    private static boolean validNick(String nick) {
        if (nick == null || nick.isEmpty() || nick.length() > MAX_NICK) {
            return false;
        }
        for (int index = 0; index < nick.length(); index++) {
            char character = nick.charAt(index);
            boolean letter = (character >= 'a' && character <= 'z')
                    || (character >= 'A' && character <= 'Z');
            boolean digit = character >= '0' && character <= '9';
            if (!letter && !digit && character != '_') {
                return false;
            }
        }
        return true;
    }

    private static void pause(long milliseconds) {
        if (milliseconds <= 0L) {
            return;
        }
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static List<UUID> distinctMinecraft(Collection<UUID> minecraft) {
        List<UUID> asked = new ArrayList<UUID>();
        if (minecraft == null) {
            return asked;
        }
        Set<UUID> seen = new LinkedHashSet<UUID>();
        for (UUID uuid : minecraft) {
            if (uuid != null) {
                seen.add(uuid);
            }
            if (seen.size() >= MAX_UUIDS) {
                break;
            }
        }
        asked.addAll(seen);
        return asked;
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value.trim());
        } catch (RuntimeException error) {
            return null;
        }
    }

    private static boolean isUuid(String value) {
        return parseUuid(value) != null;
    }

    private static boolean isPNG(byte[] body) {
        if (body == null || body.length < PNG_SIGNATURE.length) {
            return false;
        }
        for (int index = 0; index < PNG_SIGNATURE.length; index++) {
            if (body[index] != PNG_SIGNATURE[index]) {
                return false;
            }
        }
        return true;
    }

    private static String string(JsonObject body, String name) {
        JsonElement element = body.get(name);
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        return element.getAsString().trim();
    }

    /** One answer, with its status and its body. */
    private static final class Answer {

        private final int status;
        private final byte[] body;

        private Answer(int status, byte[] body) {
            this.status = status;
            this.body = body;
        }
    }
}
