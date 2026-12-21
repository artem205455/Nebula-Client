package com.nebula.client.cosmetics

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nebula.client.core.Log
import com.nebula.client.net.NetMode
import com.nebula.client.net.Network
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.util.Locale
import java.util.UUID

/**
 * What the launcher wrote for this game directory, and nothing else.
 *
 * The file is `<gamedir>/.nebula/nebula.json`, the one the launcher writes
 * when a player signs in and picks the Minecraft profile to play. A launch is
 * one of two kinds, and the two are never each other:
 *
 * ```
 * {"schema":2,"nebulaUuid":"7c9e6679-…","minecraftNick":"Notch",
 *  "apiBase":"https://nebula.xyz.ci/api/skins",
 *  "network":{"mode":"tor","socks5":"127.0.0.1:9050"}}
 *
 * {"schema":2,"accountType":"microsoft","minecraftUuid":"069a79f4-…",
 *  "minecraftNick":"Notch","officialSkin":"https://textures.minecraft.net/…",
 *  "officialCape":"https://textures.minecraft.net/…"}
 * ```
 *
 * A Nebula Account is named by its Nebula UUID, and the catalogue's skin and
 * cape are drawn for it. A Microsoft account is named by the Minecraft UUID
 * of the profile the launcher proved — never by its name, which two players
 * can hold — and that profile's own skin and cape are drawn for it, from the
 * two official addresses the answer carries or the two the launcher recorded.
 * Neither identity is made from the other: a launch that names the identity
 * of neither type turns the catalogue off rather than guessing one, and no
 * Nebula Account is made for a Microsoft player.
 *
 * It carries no token and no secret, because the mod reads public data only:
 * a skin and a cape are public, as a profile is, and nothing it sends is
 * believed. A missing file, a file this build cannot read and a file without
 * the identity of its own type all mean the same thing — the catalogue is
 * off, the game draws what it always drew, and nothing is retried in a loop.
 *
 * `minecraftNick` is the Minecraft profile the player chose, and it is a
 * separate name from the Nebula Account's: the cosmetics of that profile are
 * asked for by it. It is a name its owner may change, so it is never a key.
 * A file without one is still read — the game then asks for the profile it is
 * running under, which is the same one.
 *
 * `network` is the same Direct / Tor / Auto choice the launcher's own
 * settings have, written here so the game follows it. A mode this build does
 * not read refuses the network instead of quietly becoming direct, and the
 * log says which value it could not read.
 *
 * The file is re-read when its timestamp changes, so a profile switched in
 * the launcher takes effect without a restart. The check is one `isFile` and
 * one `lastModified` per tick, and the parse happens only on a change.
 */
class NebulaSettings(gameDirectory: File) {

    private val settingsFile = File(File(gameDirectory, ".nebula"), FILE_NAME)

    @Volatile
    private var nebulaId = ""

    @Volatile
    private var nick = ""

    @Volatile
    private var baseUrl = ""

    /** The identity this launch is: a Nebula Account, or a Microsoft account. */
    @Volatile
    private var type = PlayerCosmetics.ACCOUNT_NEBULA

    /** The Minecraft profile UUID of the launch, or an empty string. */
    @Volatile
    private var profileUuid = ""

    /** The official skin and cape the launcher recorded, or an empty string. */
    @Volatile
    private var officialSkinUrl = ""

    @Volatile
    private var officialCapeUrl = ""
    private val mode = ModeHolder()
    private val socksAddress = AddressHolder()
    private val problem = ProblemHolder()

    private var stamp = -1L

    fun file(): File = settingsFile

    /**
     * True when the launcher named the identity of this launch: a Nebula UUID
     * for a Nebula Account, a Minecraft profile UUID for a Microsoft one.
     *
     * A Microsoft launch is named by its Minecraft profile UUID and never by a
     * Nebula UUID of its own, and the catalogue of the players in the world
     * is drawn either way.
     */
    fun isConfigured(): Boolean {
        if (nebulaId.isNotEmpty()) {
            return true
        }
        return isMicrosoft() && profileUuid.isNotEmpty()
    }

    fun nebulaUuid(): String = nebulaId

    /**
     * The Minecraft profile the launcher named, or an empty string.
     *
     * It is the profile the player chose to play and the only name this mod
     * asks the service about; it is never the Nebula Account's own name.
     */
    fun minecraftNick(): String = nick

    fun apiBase(): String {
        val named = baseUrl
        return if (named.isEmpty()) DEFAULT_API_BASE else named
    }

    /**
     * The identity this launch is, as the launcher proved it: a Nebula Account
     * ([PlayerCosmetics.ACCOUNT_NEBULA]) or a Microsoft account
     * ([PlayerCosmetics.ACCOUNT_MICROSOFT]).
     *
     * It is never guessed from a name: two identities can play under one
     * Minecraft name, so a file without one is a Nebula Account, which is
     * what every build before this one was.
     */
    fun accountType(): String = type

    /** True when this launch is a Microsoft account and Mojang draws the skin. */
    fun isMicrosoft(): Boolean = PlayerCosmetics.ACCOUNT_MICROSOFT == type

    /** The official skin the launcher recorded, or an empty string. */
    fun officialSkin(): String = officialSkinUrl

    /** The official cape the launcher recorded, or an empty string. */
    fun officialCape(): String = officialCapeUrl

    /**
     * The Minecraft profile UUID of this launch, or an empty string.
     *
     * It is the identity the launcher proved as the Minecraft profile, and
     * it is never a name: a name two accounts hold would be two players.
     */
    fun minecraftUuid(): String = profileUuid

    /**
     * The network mode the launcher chose, and [NetMode.DIRECT] when it named
     * none.
     */
    fun netMode(): NetMode = mode.value

    /** The SOCKS5 address, or the loopback default when the launcher named none. */
    fun socks5(): String {
        val address = socksAddress.value
        return if (address.isEmpty()) Network.DEFAULT_SOCKS5 else address
    }

    /**
     * Why this build refuses the network, or an empty string: a `network`
     * block this build cannot read is a refusal rather than a silent direct
     * route, which is exactly the leak the mode exists to prevent.
     */
    fun networkProblem(): String = problem.value

    /** Reads the file when it changed, and turns the catalogue off when it is gone. */
    fun reload() {
        if (!settingsFile.isFile) {
            if (isConfigured()) {
                Log.info(
                    "[nebula] cosmetics: {} is gone; the game's own skin is drawn",
                    settingsFile.absolutePath,
                )
            }
            stamp = -1L
            clearProfile()
            resetNetwork()
            return
        }

        val modified = settingsFile.lastModified()
        if (modified == stamp && modified != 0L) {
            return
        }
        stamp = modified

        try {
            val text = String(Files.readAllBytes(settingsFile.toPath()), UTF8)
            val parsed = JsonParser().parse(text)
            if (!parsed.isJsonObject) {
                throw IllegalStateException("the document is not an object")
            }
            val root = parsed.asJsonObject
            type = validAccountType(root)
            profileUuid = validProfileUuid(root)
            val uuid = validUuid(root)
            // The identity of this launch is the UUID of its own type: a
            // Nebula Account's Nebula UUID, or the Minecraft profile UUID a
            // Microsoft account was proved with. Neither is read as the other,
            // and a name is neither: a name two players hold would be two
            // players.
            if (uuid.isEmpty() && !(isMicrosoft() && profileUuid.isNotEmpty())) {
                Log.warn(
                    "[nebula] cosmetics: {} names no {}; the catalogue stays off",
                    settingsFile.absolutePath,
                    if (isMicrosoft()) "Minecraft profile UUID" else "Nebula UUID",
                )
                clearProfile()
                resetNetwork()
                return
            }
            nebulaId = uuid
            nick = validNick(root)
            baseUrl = validBase(root)
            officialSkinUrl = validOfficial(root, "officialSkin")
            officialCapeUrl = validOfficial(root, "officialCape")
            resetNetwork()
            parseNetwork(root)
            Log.info(
                "[nebula] cosmetics: {} reads {} at {} (profile: {}, network: {})",
                settingsFile.absolutePath,
                if (uuid.isEmpty()) "the Microsoft profile $profileUuid" else uuid,
                apiBase(),
                if (nick.isEmpty()) "the running profile" else nick,
                if (problem.value.isEmpty()) mode.value.label() else "refused: " + problem.value,
            )
        } catch (error: Exception) {
            // A file that cannot be read is not a reason to fail a launch:
            // the game keeps its own skins, and the log says why.
            Log.error(
                "[nebula] cosmetics: " + settingsFile.absolutePath +
                    " could not be read; the catalogue stays off",
                error,
            )
            nebulaId = ""
            nick = ""
            baseUrl = ""
            type = PlayerCosmetics.ACCOUNT_NEBULA
            profileUuid = ""
            officialSkinUrl = ""
            officialCapeUrl = ""
            resetNetwork()
        }
    }

    /** Turns the catalogue off: a file that is gone is a game that draws its own. */
    private fun clearProfile() {
        nebulaId = ""
        nick = ""
        baseUrl = ""
        type = PlayerCosmetics.ACCOUNT_NEBULA
        profileUuid = ""
        officialSkinUrl = ""
        officialCapeUrl = ""
    }

    /**
     * The account type of the file: a value this build does not read is a
     * Nebula Account, and the log says which one it was, because a Microsoft
     * account whose type was lost would be drawn with the catalogue's skin.
     */
    private fun validAccountType(root: JsonObject): String {
        val element: JsonElement? = root.get("accountType")
        if (element == null || !element.isJsonPrimitive) {
            return PlayerCosmetics.ACCOUNT_NEBULA
        }
        val raw = element.asString.trim().lowercase(Locale.ROOT)
        if (raw.isEmpty() || PlayerCosmetics.ACCOUNT_NEBULA == raw) {
            return PlayerCosmetics.ACCOUNT_NEBULA
        }
        if (PlayerCosmetics.ACCOUNT_MICROSOFT == raw) {
            return PlayerCosmetics.ACCOUNT_MICROSOFT
        }
        Log.warn(
            "[nebula] cosmetics: {} is not an account type; a Nebula account is assumed",
            raw,
        )
        return PlayerCosmetics.ACCOUNT_NEBULA
    }

    /** The Minecraft profile UUID of the file, or an empty string when it is not one. */
    private fun validProfileUuid(root: JsonObject): String {
        val element: JsonElement? = root.get("minecraftUuid")
        if (element == null || !element.isJsonPrimitive) {
            return ""
        }
        return try {
            UUID.fromString(element.asString.trim()).toString().lowercase(Locale.ROOT)
        } catch (error: RuntimeException) {
            Log.warn("[nebula] cosmetics: the Minecraft UUID is not a UUID; it is not used")
            ""
        }
    }

    /** One official address the launcher recorded, if it is an https address. */
    private fun validOfficial(root: JsonObject, name: String): String {
        val element: JsonElement? = root.get(name)
        if (element == null || !element.isJsonPrimitive) {
            return ""
        }
        val raw = element.asString.trim()
        if (raw.isEmpty()) {
            return ""
        }
        return try {
            val uri = URI(raw)
            val host = uri.host
            if (!"https".equals(uri.scheme, ignoreCase = true) ||
                host == null || host.isEmpty()
            ) {
                Log.warn(
                    "[nebula] cosmetics: {} is not an https address; it is not used", raw,
                )
                ""
            } else {
                raw
            }
        } catch (error: Exception) {
            Log.warn("[nebula] cosmetics: {} is not an address; it is not used", raw)
            ""
        }
    }

    private fun resetNetwork() {
        mode.value = NetMode.DIRECT
        socksAddress.value = ""
        problem.value = ""
    }

    /**
     * The network block of the file: the mode, and the SOCKS5 address when
     * the launcher names one. A block this build cannot read is recorded
     * rather than replaced by a default, and `networkProblem()` then refuses
     * every request.
     */
    private fun parseNetwork(root: JsonObject) {
        val element = root.get("network") ?: return
        if (!element.isJsonObject) {
            refuseNetwork("the network block is not an object")
            return
        }
        val network = element.asJsonObject
        val named = network.get("mode")
        if (named != null && named.isJsonPrimitive) {
            try {
                mode.value = NetMode.parse(named.asString)
            } catch (unknown: IllegalArgumentException) {
                refuseNetwork(unknown.message ?: "the network mode could not be read")
                return
            }
        }
        val address = network.get("socks5")
        if (address != null && address.isJsonPrimitive) {
            val raw = address.asString.trim()
            if (raw.isNotEmpty() && !validAddress(raw)) {
                refuseNetwork("$raw is not a host:port SOCKS5 address")
                return
            }
            socksAddress.value = raw
        }
    }

    private fun refuseNetwork(why: String) {
        mode.value = NetMode.DIRECT
        socksAddress.value = ""
        problem.value = why
        Log.warn("[nebula] net: {}; the catalogue stays off", why)
    }

    /** True when a value is a `host:port` a SOCKS5 client can use. */
    private fun validAddress(raw: String): Boolean {
        val colon = raw.lastIndexOf(':')
        if (colon <= 0 || colon == raw.length - 1) {
            return false
        }
        val host = raw.substring(0, colon)
        if (host.isEmpty()) {
            return false
        }
        for (index in host.indices) {
            val character = host[index]
            val allowed = character in 'a'..'z' || character in 'A'..'Z' ||
                character in '0'..'9' ||
                character == '.' || character == '-' || character == '_' || character == ':'
            if (!allowed) {
                return false
            }
        }
        val port = raw.substring(colon + 1)
        if (port.isEmpty() || port.length > 5) {
            return false
        }
        for (index in port.indices) {
            val character = port[index]
            if (character !in '0'..'9') {
                return false
            }
        }
        val number = try {
            port.toInt()
        } catch (notAPort: NumberFormatException) {
            return false
        }
        return number in 1..65535
    }

    /** The Nebula UUID of the file, or an empty string when it names none this build can use. */
    private fun validUuid(root: JsonObject): String {
        val element: JsonElement? = root.get("nebulaUuid")
        if (element == null || !element.isJsonPrimitive) {
            return ""
        }
        return try {
            UUID.fromString(element.asString.trim()).toString().lowercase(Locale.ROOT)
        } catch (error: RuntimeException) {
            ""
        }
    }

    /**
     * The Minecraft profile of the file, or an empty string when it is not a
     * Minecraft name.
     *
     * A name the game cannot have is refused here rather than used as a key:
     * the service would answer a 400, and the game would draw its own skin
     * for a name the launcher wrote badly.
     */
    private fun validNick(root: JsonObject): String {
        val element: JsonElement? = root.get("minecraftNick")
        if (element == null || !element.isJsonPrimitive) {
            return ""
        }
        val raw = element.asString.trim()
        if (raw.isEmpty() || raw.length > NICK_MAX) {
            return ""
        }
        for (index in raw.indices) {
            val character = raw[index]
            val letter = character in 'a'..'z' || character in 'A'..'Z'
            val digit = character in '0'..'9'
            if (!letter && !digit && character != '_') {
                Log.warn(
                    "[nebula] cosmetics: {} is not a Minecraft name; the running profile is used",
                    raw,
                )
                return ""
            }
        }
        return raw
    }

    /** The API base of the file, or an empty string when it is not an https address. */
    private fun validBase(root: JsonObject): String {
        val element: JsonElement? = root.get("apiBase")
        if (element == null || !element.isJsonPrimitive) {
            return ""
        }
        val raw = element.asString.trim()
        if (raw.isEmpty()) {
            return ""
        }
        return try {
            val uri = URI(raw)
            val host = uri.host
            if (!"https".equals(uri.scheme, ignoreCase = true) ||
                host == null || host.isEmpty()
            ) {
                Log.warn(
                    "[nebula] cosmetics: {} is not an https address; {} is used instead",
                    raw, DEFAULT_API_BASE,
                )
                ""
            } else if (uri.rawQuery != null || uri.rawFragment != null ||
                uri.userInfo != null
            ) {
                Log.warn(
                    "[nebula] cosmetics: {} carries a query, a fragment or a user;" +
                        " {} is used instead",
                    raw, DEFAULT_API_BASE,
                )
                ""
            } else {
                trimRight(raw)
            }
        } catch (error: Exception) {
            Log.warn(
                "[nebula] cosmetics: {} is not an address; {} is used instead",
                raw, DEFAULT_API_BASE,
            )
            ""
        }
    }

    private fun trimRight(value: String): String {
        var trimmed = value
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length - 1)
        }
        return trimmed
    }

    private class ModeHolder {
        @Volatile
        var value: NetMode = NetMode.DIRECT
    }

    private class AddressHolder {
        @Volatile
        var value: String = ""
    }

    private class ProblemHolder {
        @Volatile
        var value: String = ""
    }

    companion object {
        /** The file the launcher writes, inside the game directory's `.nebula`. */
        const val FILE_NAME = "nebula.json"

        /**
         * The address a build uses when the launcher names none: the product's
         * main domain and the prefix the same server publishes the API under.
         * The distribution host keeps the releases, and no cosmetics read goes
         * there.
         */
        const val DEFAULT_API_BASE = "https://nebula.xyz.ci/api/skins"

        private val UTF8 = Charsets.UTF_8

        /** The length of a Minecraft display name. */
        private const val NICK_MAX = 16
    }
}
