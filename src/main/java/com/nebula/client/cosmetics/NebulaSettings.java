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
 * writes when a link finishes (docs/CONTRACT-SKINS.md §2.2, step 5):</p>
 *
 * <pre>
 * {"schema":1,"nebulaUuid":"7c9e6679-…","apiBase":"https://installer.nebula.xyz.ci:39079/api/skins"}
 * </pre>
 *
 * <p>It carries no token and no secret, because the mod reads public data only:
 * a skin and a cape are public, as a profile is, and nothing it sends is
 * believed (§6.4 of the contract). A missing file, a file this build cannot
 * read and a file without a Nebula UUID all mean the same thing — the catalogue
 * is off, the game draws what it always drew, and nothing is retried in a
 * loop.</p>
 *
 * <p>The file is re-read when its timestamp changes, so a link that finishes
 * while the game runs takes effect without a restart. The check is one
 * {@code isFile} and one {@code lastModified} per tick, and the parse happens
 * only on a change.</p>
 */
public final class NebulaSettings {

    /** The file the launcher writes, inside the game directory's {@code .nebula}. */
    public static final String FILE_NAME = "nebula.json";

    /**
     * The address a build uses when the launcher names none. It is the same
     * address the launcher's own build carries
     * ({@code internal/config.SkinsBaseURL}) — the distribution server's
     * gateway port and the API's prefix. The port is part of the origin: the
     * service renders image addresses from its own public base, and an image
     * from a different origin is refused before a request is made.
     */
    public static final String DEFAULT_API_BASE = "https://installer.nebula.xyz.ci:39079/api/skins";

    private static final Charset UTF8 = Charset.forName("UTF-8");

    private final File file;

    private volatile String nebulaUuid = "";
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
                apiBase = "";
                return;
            }
            nebulaUuid = uuid;
            apiBase = validBase(root);
            Log.info("[nebula] cosmetics: {} reads {} at {}", file.getAbsolutePath(), uuid, apiBase());
        } catch (Exception error) {
            // A file that cannot be read is not a reason to fail a launch: the
            // game keeps its own skins, and the log says why.
            Log.error("[nebula] cosmetics: " + file.getAbsolutePath()
                    + " could not be read; the catalogue stays off", error);
            nebulaUuid = "";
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
