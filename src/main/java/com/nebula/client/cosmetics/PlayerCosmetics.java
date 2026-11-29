package com.nebula.client.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.net.URI;
import java.util.Locale;

/**
 * One player's cosmetics, as {@code POST /v1/cosmetics} answers them.
 *
 * <p>The answer names, for one Nebula UUID, the type of the account, the name,
 * one skin, one cape and a version (§6.4 of the contract). What this class
 * keeps is exactly what the game draws, and it keeps nothing else: no token, no
 * Minecraft UUID, no email. Two players with one display name are two players,
 * and this class never joins them — the key is the Nebula UUID, and the mod
 * reaches it only through the Minecraft UUID the game already knows (§2.4).</p>
 *
 * <p>A Microsoft account carries Mojang's own cosmetics, so this class shows
 * nothing for it even when the answer carries something
 * ({@link #showsNebulaCosmetics()}). A type this build does not know is not an
 * identity either, and the same is true of it.</p>
 *
 * <p>An answer is believed only as far as it holds up: a skin or a cape with
 * something other than a 64-wide PNG, a digest that is not 64 lowercase hex
 * characters, or an address that is not https is dropped, and the game keeps
 * what it draws. Nothing here throws on a bad field: a shape this build cannot
 * read is simply absent.</p>
 */
public final class PlayerCosmetics {

    /** The account type of a Nebula identity, which is the only one shown here. */
    public static final String ACCOUNT_NEBULA = "nebula";

    /** The two models a skin may have (§4 of the contract). */
    public static final String MODEL_CLASSIC = "classic";
    public static final String MODEL_SLIM = "slim";

    /** The width a skin and a cape have, and the two heights a skin may have. */
    private static final int IMAGE_WIDTH = 64;
    private static final int SKIN_HEIGHT = 64;
    private static final int LEGACY_SKIN_HEIGHT = 32;
    private static final int CAPE_HEIGHT = 32;

    private final String nebulaUuid;
    private final String accountType;
    private final String name;
    private final String version;
    private final Image skin;
    private final Image cape;

    private PlayerCosmetics(String nebulaUuid, String accountType, String name, String version,
            Image skin, Image cape) {
        this.nebulaUuid = nebulaUuid;
        this.accountType = accountType;
        this.name = name;
        this.version = version;
        this.skin = skin;
        this.cape = cape;
    }

    /**
     * The answer for one Nebula UUID this service did not name: that link is
     * not an identity here, so the game's own skin is what is drawn for it, and
     * the answer is kept rather than asked for again every minute.
     */
    public static PlayerCosmetics none(String nebulaUuid) {
        String uuid = nebulaUuid == null ? "" : nebulaUuid.trim().toLowerCase(Locale.ROOT);
        return new PlayerCosmetics(uuid, "unknown", "", "", null, null);
    }

    /** Reads one player of an answer, or null when the entry names no identity. */
    public static PlayerCosmetics parse(JsonObject entry) {
        if (entry == null) {
            return null;
        }
        String uuid = string(entry, "nebulaUuid").toLowerCase(Locale.ROOT);
        if (uuid.isEmpty()) {
            return null;
        }
        Image skin = Image.parse(object(entry, "skin"), true);
        Image cape = Image.parse(object(entry, "cape"), false);
        return new PlayerCosmetics(uuid, string(entry, "accountType"), string(entry, "name"),
                string(entry, "version"), skin, cape);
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

    /** True when this account is a Nebula identity, which is the only one drawn here. */
    public boolean isNebula() {
        return ACCOUNT_NEBULA.equals(accountType);
    }

    /** True when this answer carries something of this service for the game to draw. */
    public boolean showsNebulaCosmetics() {
        return isNebula() && (skin != null || cape != null);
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
     * One image of the answer: a skin or a cape.
     *
     * <p>A skin is 64×64 or 64×32 and has a model; a cape is 64×32 and has
     * none. The address is the one the API named, and it must be https: the mod
     * fetches an image from nowhere else.</p>
     */
    public static final class Image {

        private final String url;
        private final String sha256;
        private final String slug;
        private final String model;
        private final int width;
        private final int height;

        private Image(String url, String sha256, String slug, String model, int width, int height) {
            this.url = url;
            this.sha256 = sha256;
            this.slug = slug;
            this.model = model;
            this.width = width;
            this.height = height;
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
            return new Image(url, sha256, skin ? "" : string(json, "slug"), model, width, height);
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
