package com.nebula.client.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Log;
import com.nebula.client.net.NetMode;
import com.nebula.client.net.Network;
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
 * writes when a player signs in and picks the Minecraft profile to play. A launch
 * is one of two kinds, and the two are never each other:</p>
 *
 * <pre>
 * {"schema":2,"nebulaUuid":"7c9e6679-…","minecraftNick":"Notch",
 *  "apiBase":"https://nebula.xyz.ci/api/skins",
 *  "network":{"mode":"tor","socks5":"127.0.0.1:9050"}}
 *
 * {"schema":2,"accountType":"microsoft","minecraftUuid":"069a79f4-…",
 *  "minecraftNick":"Notch","officialSkin":"https://textures.minecraft.net/…",
 *  "officialCape":"https://textures.minecraft.net/…"}
 * </pre>
 *
 * <p>A Nebula Account is named by its Nebula UUID, and the catalogue's skin and
 * cape are drawn for it. A Microsoft account is named by the Minecraft UUID of
 * the profile the launcher proved — never by its name, which two players can
 * hold — and that profile's own skin and cape are drawn for it, from the two
 * official addresses the answer carries or the two the launcher recorded.
 * Neither identity is made from the other: a launch that names the identity of
 * neither type turns the catalogue off rather than guessing one, and no Nebula
 * Account is made for a Microsoft player.</p>
 *
 * <p>It carries no token and no secret, because the mod reads public data only:
 * a skin and a cape are public, as a profile is, and nothing it sends is
 * believed. A missing file, a file this build cannot read and a file without
 * the identity of its own type all mean the same thing — the catalogue is off,
 * the game draws what it always drew, and nothing is retried in a loop.</p>
 *
 * <p>{@code minecraftNick} is the Minecraft profile the player chose, and it is
 * a separate name from the Nebula Account's: the cosmetics of that profile are
 * asked for by it. It is a name its owner may change, so it is never a key. A
 * file without one is still read — the game then asks for the profile it is
 * running under, which is the same one.</p>
 *
 * <p>{@code network} is the same Direct / Tor / Auto choice the launcher's own
 * settings have, written here so the game follows it. A mode this build does not
 * read refuses the network instead of quietly becoming direct, and the log says
 * which value it could not read.</p>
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
    /** The identity this launch is: a Nebula Account, or a Microsoft account. */
    private volatile String accountType = PlayerCosmetics.ACCOUNT_NEBULA;
    /** The Minecraft profile UUID of the launch, or an empty string. */
    private volatile String minecraftUuid = "";
    /** The official skin and cape the launcher recorded, or an empty string. */
    private volatile String officialSkin = "";
    private volatile String officialCape = "";
    private volatile NetMode netMode = NetMode.DIRECT;
    private volatile String socks5 = "";
    private volatile String networkProblem = "";

    private long stamp = -1L;

    public NebulaSettings(File gameDirectory) {
        this.file = new File(new File(gameDirectory, ".nebula"), FILE_NAME);
    }

    public File file() {
        return file;
    }

    /**
     * True when the launcher named the identity of this launch: a Nebula UUID
     * for a Nebula Account, a Minecraft profile UUID for a Microsoft one.
     *
     * <p>A Microsoft launch is named by its Minecraft profile UUID and never
     * by a Nebula UUID of its own, and the catalogue of the players in the
     * world is drawn either way.</p>
     */
    public boolean isConfigured() {
        if (!nebulaUuid.isEmpty()) {
            return true;
        }
        return isMicrosoft() && !minecraftUuid.isEmpty();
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

    /**
     * The identity this launch is, as the launcher proved it: a Nebula Account
     * ({@link PlayerCosmetics#ACCOUNT_NEBULA}) or a Microsoft account
     * ({@link PlayerCosmetics#ACCOUNT_MICROSOFT}).
     *
     * <p>It is never guessed from a name: two identities can play under one
     * Minecraft name, so a file without one is a Nebula Account, which is what
     * every build before this one was.</p>
     */
    public String accountType() {
        return accountType;
    }

    /** True when this launch is a Microsoft account and Mojang draws the skin. */
    public boolean isMicrosoft() {
        return PlayerCosmetics.ACCOUNT_MICROSOFT.equals(accountType);
    }

    /** The official skin the launcher recorded, or an empty string. */
    public String officialSkin() {
        return officialSkin;
    }

    /** The official cape the launcher recorded, or an empty string. */
    public String officialCape() {
        return officialCape;
    }

    /**
     * The Minecraft profile UUID of this launch, or an empty string.
     *
     * <p>It is the identity the launcher proved as the Minecraft profile, and
     * it is never a name: a name two accounts hold would be two players.</p>
     */
    public String minecraftUuid() {
        return minecraftUuid;
    }

    /**
     * The network mode the launcher chose, and {@link NetMode#DIRECT} when it
     * named none.
     */
    public NetMode netMode() {
        return netMode;
    }

    /** The SOCKS5 address, or the loopback default when the launcher named none. */
    public String socks5() {
        return socks5.isEmpty() ? Network.DEFAULT_SOCKS5 : socks5;
    }

    /**
     * Why this build refuses the network, or an empty string: a {@code network}
     * block this build cannot read is a refusal rather than a silent direct
     * route, which is exactly the leak the mode exists to prevent.
     */
    public String networkProblem() {
        return networkProblem;
    }

    /** Reads the file when it changed, and turns the catalogue off when it is gone. */
    public void reload() {
        if (!file.isFile()) {
            if (isConfigured()) {
                Log.info("[nebula] cosmetics: {} is gone; the game's own skin is drawn", file.getAbsolutePath());
            }
            stamp = -1L;
            clearProfile();
            resetNetwork();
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
            accountType = validAccountType(root);
            minecraftUuid = validProfileUuid(root);
            String uuid = validUuid(root);
            // The identity of this launch is the UUID of its own type: a Nebula
            // Account's Nebula UUID, or the Minecraft profile UUID a Microsoft
            // account was proved with. Neither is read as the other, and a name
            // is neither: a name two players hold would be two players.
            if (uuid.isEmpty() && !(isMicrosoft() && !minecraftUuid.isEmpty())) {
                Log.warn("[nebula] cosmetics: {} names no {}; the catalogue stays off",
                        file.getAbsolutePath(),
                        isMicrosoft() ? "Minecraft profile UUID" : "Nebula UUID");
                clearProfile();
                resetNetwork();
                return;
            }
            nebulaUuid = uuid;
            minecraftNick = validNick(root);
            apiBase = validBase(root);
            officialSkin = validOfficial(root, "officialSkin");
            officialCape = validOfficial(root, "officialCape");
            resetNetwork();
            parseNetwork(root);
            Log.info("[nebula] cosmetics: {} reads {} at {} (profile: {}, network: {})",
                    file.getAbsolutePath(),
                    uuid.isEmpty() ? "the Microsoft profile " + minecraftUuid : uuid,
                    apiBase(),
                    minecraftNick.isEmpty() ? "the running profile" : minecraftNick,
                    networkProblem.isEmpty() ? netMode.label() : "refused: " + networkProblem);
        } catch (Exception error) {
            // A file that cannot be read is not a reason to fail a launch: the
            // game keeps its own skins, and the log says why.
            Log.error("[nebula] cosmetics: " + file.getAbsolutePath()
                    + " could not be read; the catalogue stays off", error);
            nebulaUuid = "";
            minecraftNick = "";
            apiBase = "";
            accountType = PlayerCosmetics.ACCOUNT_NEBULA;
            minecraftUuid = "";
            officialSkin = "";
            officialCape = "";
            resetNetwork();
        }
    }

    /** Turns the catalogue off: a file that is gone is a game that draws its own. */
    private void clearProfile() {
        nebulaUuid = "";
        minecraftNick = "";
        apiBase = "";
        accountType = PlayerCosmetics.ACCOUNT_NEBULA;
        minecraftUuid = "";
        officialSkin = "";
        officialCape = "";
    }

    /**
     * The account type of the file: a value this build does not read is a
     * Nebula Account, and the log says which one it was, because a Microsoft
     * account whose type was lost would be drawn with the catalogue's skin.
     */
    private static String validAccountType(JsonObject root) {
        JsonElement element = root.get("accountType");
        if (element == null || !element.isJsonPrimitive()) {
            return PlayerCosmetics.ACCOUNT_NEBULA;
        }
        String raw = element.getAsString().trim().toLowerCase(Locale.ROOT);
        if (raw.isEmpty() || PlayerCosmetics.ACCOUNT_NEBULA.equals(raw)) {
            return PlayerCosmetics.ACCOUNT_NEBULA;
        }
        if (PlayerCosmetics.ACCOUNT_MICROSOFT.equals(raw)) {
            return PlayerCosmetics.ACCOUNT_MICROSOFT;
        }
        Log.warn("[nebula] cosmetics: {} is not an account type; a Nebula account is assumed", raw);
        return PlayerCosmetics.ACCOUNT_NEBULA;
    }

    /** The Minecraft profile UUID of the file, or an empty string when it is not one. */
    private static String validProfileUuid(JsonObject root) {
        JsonElement element = root.get("minecraftUuid");
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        try {
            return UUID.fromString(element.getAsString().trim()).toString().toLowerCase(Locale.ROOT);
        } catch (RuntimeException error) {
            Log.warn("[nebula] cosmetics: the Minecraft UUID is not a UUID; it is not used");
            return "";
        }
    }

    /** One official address the launcher recorded, if it is an https address. */
    private static String validOfficial(JsonObject root, String name) {
        JsonElement element = root.get(name);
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
                Log.warn("[nebula] cosmetics: {} is not an https address; it is not used", raw);
                return "";
            }
            return raw;
        } catch (Exception error) {
            Log.warn("[nebula] cosmetics: {} is not an address; it is not used", raw);
            return "";
        }
    }

    private void resetNetwork() {
        netMode = NetMode.DIRECT;
        socks5 = "";
        networkProblem = "";
    }

    /**
     * The network block of the file: the mode, and the SOCKS5 address when the
     * launcher names one. A block this build cannot read is recorded rather
     * than replaced by a default, and {@link #networkProblem()} then refuses
     * every request.
     */
    private void parseNetwork(JsonObject root) {
        JsonElement element = root.get("network");
        if (element == null) {
            return;
        }
        if (!element.isJsonObject()) {
            refuseNetwork("the network block is not an object");
            return;
        }
        JsonObject network = element.getAsJsonObject();
        JsonElement named = network.get("mode");
        if (named != null && named.isJsonPrimitive()) {
            try {
                netMode = NetMode.parse(named.getAsString());
            } catch (IllegalArgumentException unknown) {
                refuseNetwork(unknown.getMessage());
                return;
            }
        }
        JsonElement address = network.get("socks5");
        if (address != null && address.isJsonPrimitive()) {
            String raw = address.getAsString().trim();
            if (!raw.isEmpty() && !validAddress(raw)) {
                refuseNetwork(raw + " is not a host:port SOCKS5 address");
                return;
            }
            socks5 = raw;
        }
    }

    private void refuseNetwork(String why) {
        netMode = NetMode.DIRECT;
        socks5 = "";
        networkProblem = why;
        Log.warn("[nebula] net: {}; the catalogue stays off", why);
    }

    /** True when a value is a {@code host:port} a SOCKS5 client can use. */
    private static boolean validAddress(String raw) {
        int colon = raw.lastIndexOf(':');
        if (colon <= 0 || colon == raw.length() - 1) {
            return false;
        }
        String host = raw.substring(0, colon);
        if (host.isEmpty()) {
            return false;
        }
        for (int index = 0; index < host.length(); index++) {
            char character = host.charAt(index);
            boolean allowed = (character >= 'a' && character <= 'z')
                    || (character >= 'A' && character <= 'Z')
                    || (character >= '0' && character <= '9')
                    || character == '.' || character == '-' || character == '_' || character == ':';
            if (!allowed) {
                return false;
            }
        }
        String port = raw.substring(colon + 1);
        if (port.isEmpty() || port.length() > 5) {
            return false;
        }
        for (int index = 0; index < port.length(); index++) {
            char character = port.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
        }
        int number;
        try {
            number = Integer.parseInt(port);
        } catch (NumberFormatException notAPort) {
            return false;
        }
        return number >= 1 && number <= 65535;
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
