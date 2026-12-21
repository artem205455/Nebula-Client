package com.nebula.client.cosmetics

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.net.URI
import java.util.Locale

/**
 * One player's cosmetics: what the service says is shown, and what the game
 * draws.
 *
 * There are two answers and this class holds both.
 *
 * - `local` is the profile the launcher named — one Minecraft name, one skin
 *   address, one cape address and the cape's kind. It is the route the game
 *   asks every round, so a change in the Dashboard is drawn at the next one.
 * - `parse` is one entry of the batch for the players a client only sees: a
 *   Nebula UUID, the account's type, and the skin and cape the catalog holds.
 *
 * What this class keeps is exactly what the game draws, and it keeps nothing
 * else: no token, no email. Two players with one display name are two players,
 * and this class never joins them by name — the batch is keyed by the Nebula
 * UUID, and the name route is answered by the service, which refuses a name
 * two accounts hold.
 *
 * The answer's own type decides what is drawn, and it does so per player: a
 * Nebula Account shows the catalog's skin and cape, and a Microsoft account
 * shows Mojang's own, which is the two official addresses the answer or the
 * launcher carries (`shownSkin()`, `shownCape()`). There is no global mode,
 * and the type is never read from a name: two identities can play under one
 * name, and the launcher proves which one a launch is.
 *
 * An answer is believed only as far as it holds up: an address that is not
 * https is dropped, a digest that is not 64 lowercase hex characters is not
 * used as one, and a PNG of a shape the game cannot draw is refused after it
 * is decoded. Nothing here throws on a bad field: a shape this build cannot
 * read is simply absent.
 */
class PlayerCosmetics private constructor(
    private val nebulaUuid: String,
    private val accountType: String,
    private val name: String,
    private val version: String,
    private val skin: Image?,
    private val cape: Image?,
    private val officialSkin: Image?,
    private val officialCape: Image?,
) {

    fun nebulaUuid(): String = nebulaUuid

    fun accountType(): String = accountType

    fun name(): String = name

    /** The version the answer named: a client that holds it needs no new image. */
    fun version(): String = version

    fun skin(): Image? = skin

    fun cape(): Image? = cape

    /** True when this account is a Nebula identity, whose cosmetics are the catalog's. */
    fun isNebula(): Boolean = ACCOUNT_NEBULA == accountType

    /** True when this account is a Microsoft identity, whose cosmetics are Mojang's. */
    fun isMicrosoft(): Boolean = ACCOUNT_MICROSOFT == accountType

    /**
     * The skin this player is drawn with: the catalog's for a Nebula Account,
     * Mojang's own for a Microsoft one, and null when this answer carries
     * neither and the game's own skin is drawn.
     */
    fun shownSkin(): Image? = if (isMicrosoft()) officialSkin else skin

    /** The cape this player is drawn with, by the same rule as the skin. */
    fun shownCape(): Image? = if (isMicrosoft()) officialCape else cape

    /** True when this answer carries something of the player's for the game to draw. */
    fun showsCosmetics(): Boolean = shownSkin() != null || shownCape() != null

    /** The document the disk cache keeps, which is the answer's own shape. */
    fun toJson(): JsonObject {
        val json = JsonObject()
        json.addProperty("nebulaUuid", nebulaUuid)
        json.addProperty("accountType", accountType)
        json.addProperty("name", name)
        json.addProperty("version", version)
        if (skin != null) {
            json.add("skin", skin.toJson(true))
        }
        if (cape != null) {
            json.add("cape", cape.toJson(false))
        }
        if (officialSkin != null) {
            json.addProperty("officialSkin", officialSkin.url())
        }
        if (officialCape != null) {
            json.addProperty("officialCape", officialCape.url())
        }
        return json
    }

    /**
     * One image of an answer: a skin or a cape.
     *
     * The address is the one the API named, and it must be https: the mod
     * fetches an image from nowhere else. Two shapes name one: the batch of
     * §6.4 names the digest, the width, the height and the model, and the
     * profile route names the address and its kind.
     *
     * An image with a digest is verified against it before a decoder reads the
     * bytes. An image without one is still checked where it is decoded — a
     * PNG signature, a 64-wide skin or cape, and the widening a 64×32 skin
     * needs — and it is cached under the digest of its own address, so the
     * same address is one file and a changed one is a new file.
     */
    class Image private constructor(
        private val url: String,
        private val sha256: String,
        private val key: String,
        private val verified: Boolean,
        private val slug: String,
        private val model: String,
        private val width: Int,
        private val height: Int,
    ) {

        /** The address the image is fetched from. */
        fun url(): String = url

        /** The digest the cache is keyed by, and the ETag the service answers with. */
        fun sha256(): String = sha256

        /** The name this image's file has: its digest, or the digest of its address. */
        fun key(): String = key

        /** True when the answer named the digest of these bytes. */
        fun verified(): Boolean = verified

        /** The catalogue slug of a cape, or an empty string for a skin. */
        fun slug(): String = slug

        fun model(): String = model

        fun width(): Int = width

        fun height(): Int = height

        /** True when the game has to draw this skin with the slim arms. */
        fun slim(): Boolean = PlayerCosmetics.MODEL_SLIM == model

        /** True when the PNG has to be widened before the game can draw it. */
        fun legacy(): Boolean = height == PlayerCosmetics.LEGACY_SKIN_HEIGHT

        fun toJson(skin: Boolean): JsonObject {
            val json = JsonObject()
            json.addProperty("url", url)
            json.addProperty("sha256", sha256)
            json.addProperty("width", width)
            json.addProperty("height", height)
            if (skin) {
                json.addProperty("model", model)
            } else {
                json.addProperty("slug", slug)
            }
            return json
        }

        companion object {
            /**
             * One image of the profile route: an address, a model for a skin
             * or a kind for a cape, and a digest when the answer named one.
             *
             * An answer this build cannot check is not one to refuse an image
             * for: the file is checked where it is decoded, and a digest that
             * is not one is simply not used as one.
             */
            @JvmStatic
            fun local(url: String?, hint: String?, sha256: String?, skin: Boolean): Image? {
                val address = url ?: return null
                if (!isHttps(address)) {
                    return null
                }
                val digest = (sha256 ?: "").lowercase(Locale.ROOT)
                val checked = validSha256(digest)
                val key = if (checked) digest
                else Digests.sha256(address.toByteArray(PlayerCosmetics.UTF8))
                if (key.isEmpty()) {
                    return null
                }
                val value = (hint ?: "").lowercase(Locale.ROOT)
                var model = ""
                if (skin) {
                    model = if (PlayerCosmetics.MODEL_SLIM == value) {
                        PlayerCosmetics.MODEL_SLIM
                    } else {
                        PlayerCosmetics.MODEL_CLASSIC
                    }
                }
                return Image(address, if (checked) digest else "", key, checked, "", model, 0, 0)
            }

            @JvmStatic
            fun parse(json: JsonObject?, skin: Boolean): Image? {
                if (json == null) {
                    return null
                }
                val url = string(json, "url")
                val sha256 = string(json, "sha256").lowercase(Locale.ROOT)
                val width = number(json, "width")
                val height = number(json, "height")
                if (!validSha256(sha256) || !isHttps(url)) {
                    return null
                }
                if (width != PlayerCosmetics.IMAGE_WIDTH) {
                    return null
                }
                if (skin) {
                    if (height != PlayerCosmetics.SKIN_HEIGHT &&
                        height != PlayerCosmetics.LEGACY_SKIN_HEIGHT
                    ) {
                        return null
                    }
                } else if (height != PlayerCosmetics.CAPE_HEIGHT) {
                    return null
                }
                var model = if (skin) string(json, "model").lowercase(Locale.ROOT) else ""
                if (skin && PlayerCosmetics.MODEL_SLIM != model) {
                    // Everything that is not slim is classic, which is the
                    // model the game draws by default.
                    model = PlayerCosmetics.MODEL_CLASSIC
                }
                return Image(
                    url, sha256, sha256, true,
                    if (skin) "" else string(json, "slug"), model, width, height,
                )
            }

            private fun number(parent: JsonObject, name: String): Int {
                val element = parent.get(name)
                if (element == null || !element.isJsonPrimitive) {
                    return 0
                }
                return try {
                    element.asInt
                } catch (error: RuntimeException) {
                    0
                }
            }

            private fun string(parent: JsonObject, name: String): String {
                val element = parent.get(name)
                if (element == null || !element.isJsonPrimitive) {
                    return ""
                }
                return element.asString.trim()
            }

            private fun validSha256(value: String): Boolean {
                if (value.length != 64) {
                    return false
                }
                for (index in value.indices) {
                    val character = value[index]
                    val hex = character in '0'..'9' || character in 'a'..'f'
                    if (!hex) {
                        return false
                    }
                }
                return true
            }

            private fun isHttps(value: String?): Boolean {
                if (value == null || value.isEmpty()) {
                    return false
                }
                return try {
                    val uri = URI(value)
                    val host = uri.host
                    "https".equals(uri.scheme, ignoreCase = true) &&
                        host != null && host.isNotEmpty()
                } catch (error: Exception) {
                    false
                }
            }
        }
    }

    companion object {
        /** The account type of a Nebula identity, whose cosmetics are the catalog's. */
        const val ACCOUNT_NEBULA = "nebula"

        /** The account type of a Microsoft identity, whose cosmetics are Mojang's. */
        const val ACCOUNT_MICROSOFT = "microsoft"

        /** The two models a skin may have (§4 of the contract). */
        const val MODEL_CLASSIC = "classic"
        const val MODEL_SLIM = "slim"

        /** The width a skin and a cape have, and the two heights a skin may have. */
        const val IMAGE_WIDTH = 64
        const val SKIN_HEIGHT = 64
        const val LEGACY_SKIN_HEIGHT = 32
        const val CAPE_HEIGHT = 32

        val UTF8 = Charsets.UTF_8

        /**
         * The answer for one Nebula UUID this service did not name: that link
         * is not an identity here, so the game's own skin is what is drawn for
         * it, and the answer is kept rather than asked for again every minute.
         */
        @JvmStatic
        fun none(nebulaUuid: String?): PlayerCosmetics {
            val uuid = (nebulaUuid ?: "").trim().lowercase(Locale.ROOT)
            return PlayerCosmetics(uuid, "unknown", "", "", null, null, null, null)
        }

        /**
         * The answer for the profile the launcher named: the account type the
         * launcher wrote, the Minecraft name, and the images that type shows.
         *
         * A Nebula Account shows the catalog's skin and cape, from
         * `GET /api/client/cosmetics?nick=…`; a Microsoft account shows
         * Mojang's own, either as the two addresses the answer carries or as
         * the two the launcher recorded when its owner signed in. The type is
         * the one the launcher proved for this launch, never a guess from the
         * name: two identities can play under one name.
         */
        @JvmStatic
        fun local(
            nick: String?,
            nebulaUuid: String?,
            accountType: String?,
            entry: JsonObject?,
            officialSkinUrl: String?,
            officialCapeUrl: String?,
        ): PlayerCosmetics {
            val name = (nick ?: "").trim()
            val identity = (nebulaUuid ?: "").trim().lowercase(Locale.ROOT)
            var type = (accountType ?: "").trim().lowercase(Locale.ROOT)
            if (ACCOUNT_MICROSOFT != type) {
                type = ACCOUNT_NEBULA
            }
            val document = entry ?: JsonObject()
            if (ACCOUNT_MICROSOFT == type) {
                // The answer is drawn first, and the launcher's value only
                // when it carries none: a profile that changed its skin after
                // the launcher recorded one is drawn as Mojang draws it now,
                // never as the copy the launcher wrote.
                val skin = Image.local(
                    first(string(document, "official_skin"), officialSkinUrl),
                    MODEL_CLASSIC, "", true,
                )
                val cape = Image.local(
                    first(string(document, "official_cape"), officialCapeUrl), "", "", false,
                )
                return PlayerCosmetics(
                    identity, type, name, string(document, "version"),
                    null, null, skin, cape,
                )
            }
            val skin = Image.local(
                string(document, "skin_url"), string(document, "skin_model"),
                string(document, "skin_sha256"), true,
            )
            val cape = Image.local(
                string(document, "cape_url"), string(document, "cape_kind"),
                string(document, "cape_sha256"), false,
            )
            return PlayerCosmetics(
                identity, type, name, string(document, "version"), skin, cape, null, null,
            )
        }

        /**
         * Reads one player of a batch answer, or null when the entry names no
         * identity.
         *
         * The answer's own type says what is drawn for this player: a Nebula
         * Account's skin and cape come from the catalog, a Microsoft account's
         * are the two official addresses the answer carries. No global mode
         * decides this, and the answer never mixes the two.
         */
        @JvmStatic
        fun parse(entry: JsonObject?): PlayerCosmetics? {
            if (entry == null) {
                return null
            }
            val uuid = string(entry, "nebulaUuid").lowercase(Locale.ROOT)
            if (uuid.isEmpty()) {
                return null
            }
            val type = string(entry, "accountType").lowercase(Locale.ROOT)
            if (ACCOUNT_MICROSOFT == type) {
                val skin = Image.local(
                    string(entry, "officialSkin"), MODEL_CLASSIC, "", true,
                )
                val cape = Image.local(string(entry, "officialCape"), "", "", false)
                return PlayerCosmetics(
                    uuid, type, string(entry, "name"), string(entry, "version"),
                    null, null, skin, cape,
                )
            }
            val skin = Image.parse(objectOf(entry, "skin"), true)
            val cape = Image.parse(objectOf(entry, "cape"), false)
            return PlayerCosmetics(
                uuid, type, string(entry, "name"), string(entry, "version"),
                skin, cape, null, null,
            )
        }

        private fun first(left: String?, right: String?): String? {
            val value = (left ?: "").trim()
            return if (value.isEmpty()) right else value
        }

        private fun objectOf(parent: JsonObject, name: String): JsonObject? {
            val element = parent.get(name)
            return if (element != null && element.isJsonObject) element.asJsonObject else null
        }

        private fun string(parent: JsonObject, name: String): String {
            val element: JsonElement? = parent.get(name)
            if (element == null || !element.isJsonPrimitive) {
                return ""
            }
            return element.asString.trim()
        }
    }
}
