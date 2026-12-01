package com.nebula.client.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Log;
import java.io.File;
import java.net.URI;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Locale;
import java.util.UUID;

/**
 * What the launcher wrote for this game directory, and nothing else.
 *
 * <p>The file is {@code <gamedir>/.nebula/nebula.json}, the one the launcher
 * writes when a player signs in and picks the Minecraft profile to play:</p>
 *
 * <pre>
 * {"schema":2,"nebulaUuid":"7c9e6679-…","minecraftNick":"Notch",
 *  "apiBase":"https://nebula.xyz.ci/api/skins"}
 * </pre>
 *
 * <p>It carries no token and no secret, because the mod reads public data only:
 * a skin and a cape are public, as a profile is, and nothing it sends is
 * believed. A missing file, a file this build cannot read and a file without a
 * Nebula UUID all mean the same thing — the catalogue is off, the game draws
 * what it always drew, and nothing is retried in a loop.</p>
 *
 * <p>{@code minecraftNick} is the Minecraft profile the player chose, and it is
 * a separate name from the Nebula Account's: the cosmetics of that profile are
 * asked for by it. A file without one is still read — the game then asks for
 * the profile it is running under, which is the same one.</p>
 *
 * <p>The file is re-read when its timestamp changes, so a profile switched in
 * the launcher takes effect without a restart. The check is one
 * {@code isFile} and one {@code lastModified} per tick, and the parse happens
 * only on a change.</p>
 */
public final class NebulaSettings {

    /** The file the launcher writes, inside the game directory's {@code .nebula}. */
    public static final String FILE_NAME = "nebula.json";

    /**
     * The address a build uses when the launcher names none: the product's main
     * domain and the prefix the same server publishes the API under. The
     * distribution host keeps the releases, and no cosmetics read goes there.
     */
    public static final String DEFAULT_API_BASE = "https://nebula.xyz.ci/api/skins";

    private static final Charset UTF8 = Charset.forName("UTF-8");

    /** The length of a Minecraft display name. */
    private static final int NICK_MAX = 16;

    private final File file;

    private volatile String nebulaUuid = "";
    private volatile String minecraftNick = "";
    private volatile String apiBase = "";

    private long stamp = -1L;

    public NebulaSettings(File gameDirectory) {
        this.file = new File(new File(gameDirectory, ".nebula"), FILE_NAME);
    }

    public File file() {
        return file;
    }

    /** True when the launcher named a Nebula user: the catalogue can be used. */
    public boolean isConfigured() {
        return !nebulaUuid.isEmpty();
    }

    public String nebulaUuid() {
        return nebulaUuid;
    }

    /**
     * The Minecraft profile the launcher named, or an empty string.
     *
     * <p>It is the profile the player chose to play and the only name this mod
     * asks the service about; it is never the Nebula Account's own name.</p>
     */
    public String minecraftNick() {
        return minecraftNick;
    }

    public String apiBase() {
        String named = apiBase;
        return named.isEmpty() ? DEFAULT_API_BASE : named;
    }

    /** Reads the file when it changed, and turns the catalogue off when it is gone. */
    public void reload() {
        if (!file.isFile()) {
            if (!nebulaUuid.isEmpty()) {
                Log.info("[nebula] cosmetics: {} is gone; the game's own skin is drawn", file.getAbsolutePath());
            }
            stamp = -1L;
            nebulaUuid = "";
            minecraftNick = "";
            apiBase = "";
            return;
        }

        long modified = file.lastModified();
        if (modified == stamp && modified != 0L) {
            return;
        }
        stamp = modified;

        try {
            String text = new String(Files.readAllBytes(file.toPath()), UTF8);
            JsonElement parsed = new JsonParser().parse(text);
            if (!parsed.isJsonObject()) {
                throw new IllegalStateException("the document is not an object");
            }
            JsonObject root = parsed.getAsJsonObject();
            String uuid = validUuid(root);
            if (uuid.isEmpty()) {
                Log.warn("[nebula] cosmetics: {} names no Nebula UUID; the catalogue stays off",
                        file.getAbsolutePath());
                nebulaUuid = "";
                minecraftNick = "";
                apiBase = "";
                return;
            }
            nebulaUuid = uuid;
            minecraftNick = validNick(root);
            apiBase = validBase(root);
            Log.info("[nebula] cosmetics: {} reads {} at {} (profile: {})",
                    file.getAbsolutePath(), uuid, apiBase(),
                    minecraftNick.isEmpty() ? "the running profile" : minecraftNick);
        } catch (Exception error) {
            // A file that cannot be read is not a reason to fail a launch: the
            // game keeps its own skins, and the log says why.
            Log.error("[nebula] cosmetics: " + file.getAbsolutePath()
                    + " could not be read; the catalogue stays off", error);
            nebulaUuid = "";
            minecraftNick = "";
            apiBase = "";
        }
    }

    /** The Nebula UUID of the file, or an empty string when it names none this build can use. */
    private static String validUuid(JsonObject root) {
        JsonElement element = root.get("nebulaUuid");
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        try {
            return UUID.fromString(element.getAsString().trim()).toString().toLowerCase(Locale.ROOT);
        } catch (RuntimeException error) {
            return "";
        }
    }

    /**
     * The Minecraft profile of the file, or an empty string when it is not a
     * Minecraft name.
     *
     * <p>A name the game cannot have is refused here rather than used as a
     * key: the service would answer a 400, and the game would draw its own
     * skin for a name the launcher wrote badly.</p>
     */
    private static String validNick(JsonObject root) {
        JsonElement element = root.get("minecraftNick");
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        String raw = element.getAsString().trim();
        if (raw.isEmpty() || raw.length() > NICK_MAX) {
            return "";
        }
        for (int index = 0; index < raw.length(); index++) {
            char character = raw.charAt(index);
            boolean letter = (character >= 'a' && character <= 'z')
                    || (character >= 'A' && character <= 'Z');
            boolean digit = character >= '0' && character <= '9';
            if (!letter && !digit && character != '_') {
                Log.warn("[nebula] cosmetics: {} is not a Minecraft name; the running profile is used",
                        raw);
                return "";
            }
        }
        return raw;
    }

    /** The API base of the file, or an empty string when it is not an https address. */
    private static String validBase(JsonObject root) {
        JsonElement element = root.get("apiBase");
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        String raw = element.getAsString().trim();
        if (raw.isEmpty()) {
            return "";
        }
        try {
            URI uri = new URI(raw);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getHost().isEmpty()) {
                Log.warn("[nebula] cosmetics: {} is not an https address; {} is used instead",
                        raw, DEFAULT_API_BASE);
                return "";
            }
            if (uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getUserInfo() != null) {
                Log.warn("[nebula] cosmetics: {} carries a query, a fragment or a user; {} is used instead",
                        raw, DEFAULT_API_BASE);
                return "";
            }
            return trimRight(raw);
        } catch (Exception error) {
            Log.warn("[nebula] cosmetics: {} is not an address; {} is used instead",
                    raw, DEFAULT_API_BASE);
            return "";
        }
    }

    private static String trimRight(String value) {
        String trimmed = value;
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
