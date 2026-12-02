package com.nebula.client.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.net.URI;
import java.nio.charset.Charset;
import java.util.Locale;

/**
 * One player's cosmetics: what the service says is shown, and what the game
 * draws.
 *
 * <p>There are two answers and this class holds both.</p>
 *
 * <ul>
 *   <li>{@link #local} is the profile the launcher named — one Minecraft name,
 *       one skin address, one cape address and the cape's kind. It is the route
 *       the game asks every round, so a change in the Dashboard is drawn at the
 *       next one.</li>
 *   <li>{@link #parse} is one entry of the batch for the players a client only
 *       sees: a Nebula UUID, the account's type, and the skin and cape the
 *       catalog holds.</li>
 * </ul>
 *
 * <p>What this class keeps is exactly what the game draws, and it keeps nothing
 * else: no token, no email. Two players with one display name are two players,
 * and this class never joins them by name — the batch is keyed by the Nebula
 * UUID, and the name route is answered by the service, which refuses a name two
 * accounts hold.</p>
 *
 * <p>The answer's own type decides what is drawn, and it does so per player:
 * a Nebula Account shows the catalog's skin and cape, and a Microsoft account
 * shows Mojang's own, which is the two official addresses the answer or the
 * launcher carries ({@link #shownSkin()}, {@link #shownCape()}). There is no
 * global mode, and the type is never read from a name: two identities can play
 * under one name, and the launcher proves which one a launch is.</p>
 *
 * <p>An answer is believed only as far as it holds up: an address that is not
 * https is dropped, a digest that is not 64 lowercase hex characters is not
 * used as one, and a PNG of a shape the game cannot draw is refused after it is
 * decoded. Nothing here throws on a bad field: a shape this build cannot read
 * is simply absent.</p>
 */
public final class PlayerCosmetics {

    /** The account type of a Nebula identity, whose cosmetics are the catalog's. */
    public static final String ACCOUNT_NEBULA = "nebula";

    /** The account type of a Microsoft identity, whose cosmetics are Mojang's own. */
    public static final String ACCOUNT_MICROSOFT = "microsoft";

    /** The two models a skin may have (§4 of the contract). */
    public static final String MODEL_CLASSIC = "classic";
    public static final String MODEL_SLIM = "slim";

    /** The width a skin and a cape have, and the two heights a skin may have. */
    private static final int IMAGE_WIDTH = 64;
    private static final int SKIN_HEIGHT = 64;
    private static final int LEGACY_SKIN_HEIGHT = 32;
    private static final int CAPE_HEIGHT = 32;

    private static final Charset UTF8 = Charset.forName("UTF-8");

    private final String nebulaUuid;
    private final String accountType;
    private final String name;
    private final String version;
    private final Image skin;
    private final Image cape;
    /** The official skin and cape of a Microsoft account, or null for a Nebula one. */
    private final Image officialSkin;
    private final Image officialCape;

    private PlayerCosmetics(String nebulaUuid, String accountType, String name, String version,
            Image skin, Image cape, Image officialSkin, Image officialCape) {
        this.nebulaUuid = nebulaUuid;
        this.accountType = accountType;
        this.name = name;
        this.version = version;
        this.skin = skin;
        this.cape = cape;
        this.officialSkin = officialSkin;
        this.officialCape = officialCape;
    }

    /**
     * The answer for one Nebula UUID this service did not name: that link is
     * not an identity here, so the game's own skin is what is drawn for it, and
     * the answer is kept rather than asked for again every minute.
     */
    public static PlayerCosmetics none(String nebulaUuid) {
        String uuid = nebulaUuid == null ? "" : nebulaUuid.trim().toLowerCase(Locale.ROOT);
        return new PlayerCosmetics(uuid, "unknown", "", "", null, null, null, null);
    }

    /**
     * The answer for the profile the launcher named: the account type the
     * launcher wrote, the Minecraft name, and the images that type shows.
     *
     * <p>A Nebula Account shows the catalog's skin and cape, from
     * {@code GET /api/client/cosmetics?nick=…}; a Microsoft account shows
     * Mojang's own, either as the two addresses the answer carries or as the
     * two the launcher recorded when its owner signed in. The type is the one
     * the launcher proved for this launch, never a guess from the name: two
     * identities can play under one name.</p>
     */
    public static PlayerCosmetics local(String nick, String nebulaUuid, String accountType,
            JsonObject entry, String officialSkinUrl, String officialCapeUrl) {
        String name = nick == null ? "" : nick.trim();
        String identity = nebulaUuid == null ? "" : nebulaUuid.trim().toLowerCase(Locale.ROOT);
        String type = accountType == null ? "" : accountType.trim().toLowerCase(Locale.ROOT);
        if (!ACCOUNT_MICROSOFT.equals(type)) {
            type = ACCOUNT_NEBULA;
        }
        if (entry == null) {
            entry = new JsonObject();
        }
        if (ACCOUNT_MICROSOFT.equals(type)) {
            // The answer is drawn first, and the launcher's value only when it
            // carries none: a profile that changed its skin after the launcher
            // recorded one is drawn as Mojang draws it now, never as the copy
            // the launcher wrote.
            Image skin = Image.local(first(string(entry, "official_skin"), officialSkinUrl),
                    MODEL_CLASSIC, "", true);
            Image cape = Image.local(first(string(entry, "official_cape"), officialCapeUrl), "",
                    "", false);
            return new PlayerCosmetics(identity, type, name, string(entry, "version"), null, null,
                    skin, cape);
        }
        Image skin = Image.local(string(entry, "skin_url"), string(entry, "skin_model"),
                string(entry, "skin_sha256"), true);
        Image cape = Image.local(string(entry, "cape_url"), string(entry, "cape_kind"),
                string(entry, "cape_sha256"), false);
        return new PlayerCosmetics(identity, type, name, string(entry, "version"), skin, cape,
                null, null);
    }

    private static String first(String left, String right) {
        String value = left == null ? "" : left.trim();
        return value.isEmpty() ? right : value;
    }

    /**
     * Reads one player of a batch answer, or null when the entry names no
     * identity.
     *
     * <p>The answer's own type says what is drawn for this player: a Nebula
     * Account's skin and cape come from the catalog, a Microsoft account's are
     * the two official addresses the answer carries. No global mode decides
     * this, and the answer never mixes the two.</p>
     */
    public static PlayerCosmetics parse(JsonObject entry) {
        if (entry == null) {
            return null;
        }
        String uuid = string(entry, "nebulaUuid").toLowerCase(Locale.ROOT);
        if (uuid.isEmpty()) {
            return null;
        }
        String type = string(entry, "accountType").toLowerCase(Locale.ROOT);
        if (ACCOUNT_MICROSOFT.equals(type)) {
            Image skin = Image.local(string(entry, "officialSkin"), MODEL_CLASSIC, "", true);
            Image cape = Image.local(string(entry, "officialCape"), "", "", false);
            return new PlayerCosmetics(uuid, type, string(entry, "name"),
                    string(entry, "version"), null, null, skin, cape);
        }
        Image skin = Image.parse(object(entry, "skin"), true);
        Image cape = Image.parse(object(entry, "cape"), false);
        return new PlayerCosmetics(uuid, type, string(entry, "name"),
                string(entry, "version"), skin, cape, null, null);
    }

    public String nebulaUuid() {
        return nebulaUuid;
    }

    public String accountType() {
        return accountType;
    }

    public String name() {
        return name;
    }

    /** The version the answer named: a client that holds it needs no new image. */
    public String version() {
        return version;
    }

    public Image skin() {
        return skin;
    }

    public Image cape() {
        return cape;
    }

    /** True when this account is a Nebula identity, whose cosmetics are the catalog's. */
    public boolean isNebula() {
        return ACCOUNT_NEBULA.equals(accountType);
    }

    /** True when this account is a Microsoft identity, whose cosmetics are Mojang's. */
    public boolean isMicrosoft() {
        return ACCOUNT_MICROSOFT.equals(accountType);
    }

    /**
     * The skin this player is drawn with: the catalog's for a Nebula Account,
     * Mojang's own for a Microsoft one, and null when this answer carries
     * neither and the game's own skin is drawn.
     */
    public Image shownSkin() {
        return isMicrosoft() ? officialSkin : skin;
    }

    /** The cape this player is drawn with, by the same rule as the skin. */
    public Image shownCape() {
        return isMicrosoft() ? officialCape : cape;
    }

    /** True when this answer carries something of the player's for the game to draw. */
    public boolean showsCosmetics() {
        return shownSkin() != null || shownCape() != null;
    }

    /** The document the disk cache keeps, which is the answer's own shape. */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("nebulaUuid", nebulaUuid);
        json.addProperty("accountType", accountType);
        json.addProperty("name", name);
        json.addProperty("version", version);
        if (skin != null) {
            json.add("skin", skin.toJson(true));
        }
        if (cape != null) {
            json.add("cape", cape.toJson(false));
        }
        if (officialSkin != null) {
            json.addProperty("officialSkin", officialSkin.url());
        }
        if (officialCape != null) {
            json.addProperty("officialCape", officialCape.url());
        }
        return json;
    }

    private static JsonObject object(JsonObject parent, String name) {
        JsonElement element = parent.get(name);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static String string(JsonObject parent, String name) {
        JsonElement element = parent.get(name);
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        return element.getAsString().trim();
    }

    /**
     * One image of an answer: a skin or a cape.
     *
     * <p>The address is the one the API named, and it must be https: the mod
     * fetches an image from nowhere else. Two shapes name one: the batch of
     * §6.4 names the digest, the width, the height and the model, and the
     * profile route names the address and its kind.</p>
     *
     * <p>An image with a digest is verified against it before a decoder reads
     * the bytes. An image without one is still checked where it is decoded — a
     * PNG signature, a 64-wide skin or cape, and the widening a 64×32 skin
     * needs — and it is cached under the digest of its own address, so the same
     * address is one file and a changed one is a new file.</p>
     */
    public static final class Image {

        private final String url;
        private final String sha256;
        private final String slug;
        private final String model;
        private final int width;
        private final int height;
        /** The name of the cached file: the digest, or the digest of the address. */
        private final String key;
        /** True when the answer named the digest of these bytes. */
        private final boolean verified;

        private Image(String url, String sha256, String key, boolean verified, String slug,
                String model, int width, int height) {
            this.url = url;
            this.sha256 = sha256;
            this.key = key;
            this.verified = verified;
            this.slug = slug;
            this.model = model;
            this.width = width;
            this.height = height;
        }

        /**
         * One image of the profile route: an address, a model for a skin or a
         * kind for a cape, and a digest when the answer named one.
         *
         * <p>An answer this build cannot check is not one to refuse an image
         * for: the file is checked where it is decoded, and a digest that is
         * not one is simply not used as one.</p>
         */
        static Image local(String url, String hint, String sha256, boolean skin) {
            if (!isHttps(url)) {
                return null;
            }
            String digest = (sha256 == null ? "" : sha256).toLowerCase(Locale.ROOT);
            boolean checked = validSha256(digest);
            String key = checked ? digest : Digests.sha256(url.getBytes(UTF8));
            if (key.isEmpty()) {
                return null;
            }
            String value = (hint == null ? "" : hint).toLowerCase(Locale.ROOT);
            String model = "";
            if (skin) {
                model = MODEL_SLIM.equals(value) ? MODEL_SLIM : MODEL_CLASSIC;
            }
            return new Image(url, checked ? digest : "", key, checked, "", model, 0, 0);
        }

        static Image parse(JsonObject json, boolean skin) {
            if (json == null) {
                return null;
            }
            String url = string(json, "url");
            String sha256 = string(json, "sha256").toLowerCase(Locale.ROOT);
            int width = number(json, "width");
            int height = number(json, "height");
            if (!validSha256(sha256) || !isHttps(url)) {
                return null;
            }
            if (width != IMAGE_WIDTH) {
                return null;
            }
            if (skin) {
                if (height != SKIN_HEIGHT && height != LEGACY_SKIN_HEIGHT) {
                    return null;
                }
            } else if (height != CAPE_HEIGHT) {
                return null;
            }
            String model = skin ? string(json, "model").toLowerCase(Locale.ROOT) : "";
            if (skin && !MODEL_SLIM.equals(model)) {
                // Everything that is not slim is classic, which is the model
                // the game draws by default.
                model = MODEL_CLASSIC;
            }
            return new Image(url, sha256, sha256, true, skin ? "" : string(json, "slug"), model,
                    width, height);
        }

        JsonObject toJson(boolean skin) {
            JsonObject json = new JsonObject();
            json.addProperty("url", url);
            json.addProperty("sha256", sha256);
            json.addProperty("width", Integer.valueOf(width));
            json.addProperty("height", Integer.valueOf(height));
            if (skin) {
                json.addProperty("model", model);
            } else {
                json.addProperty("slug", slug);
            }
            return json;
        }

        /** The address the image is fetched from. */
        public String url() {
            return url;
        }

        /** The digest the cache is keyed by, and the ETag the service answers with. */
        public String sha256() {
            return sha256;
        }

        /** The name this image's file has: its digest, or the digest of its address. */
        public String key() {
            return key;
        }

        /** True when the answer named the digest of these bytes. */
        public boolean verified() {
            return verified;
        }

        /** The catalogue slug of a cape, or an empty string for a skin. */
        public String slug() {
            return slug;
        }

        public String model() {
            return model;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }

        /** True when the game has to draw this skin with the slim arms. */
        public boolean slim() {
            return MODEL_SLIM.equals(model);
        }

        /** True when the PNG has to be widened before the game can draw it. */
        public boolean legacy() {
            return height == LEGACY_SKIN_HEIGHT;
        }

        private static int number(JsonObject parent, String name) {
            JsonElement element = parent.get(name);
            if (element == null || !element.isJsonPrimitive()) {
                return 0;
            }
            try {
                return element.getAsInt();
            } catch (RuntimeException error) {
                return 0;
            }
        }

        private static String string(JsonObject parent, String name) {
            JsonElement element = parent.get(name);
            if (element == null || !element.isJsonPrimitive()) {
                return "";
            }
            return element.getAsString().trim();
        }

        private static boolean validSha256(String value) {
            if (value.length() != 64) {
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

        private static boolean isHttps(String value) {
            if (value.isEmpty()) {
                return false;
            }
            try {
                URI uri = new URI(value);
                return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                        && !uri.getHost().isEmpty();
            } catch (Exception error) {
                return false;
            }
        }
    }
}
