package com.nebula.client.cosmetics

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.io.IOException
import java.util.HashMap
import java.util.LinkedHashSet
import java.util.Locale
import java.util.UUID

/**
 * The API the game itself uses, and the two images it names.
 *
 * Three calls of the batch contract, all public and none with a token (the mod
 * holds none, §7 of the contract):
 *
 * - `POST /v1/lookup/minecraft` — up to 64 Minecraft UUIDs, and the Nebula
 *   UUID each of them is linked to (§2.4);
 * - `POST /v1/cosmetics` — up to 64 Nebula UUIDs, and the skin, the cape and
 *   the version of each (§6.4);
 * - `GET` of the two image addresses that answer names
 *   (`/v1/users/{u}/skin.png`, `/v1/capes/{id}/image.png`).
 *
 * And the profile call, on the product's main domain:
 *
 * - `GET /api/client/cosmetics?nick=<minecraft name>` — the skin and the cape
 *   of the account that plays under that name. It is the profile the launcher
 *   named, so it is asked every round and never held on disk (`localPlayer`).
 *
 * Every call runs on the cosmetics worker, never on the game thread: a request
 * on the thread that draws the world would be a stutter, and a server list
 * would wait for it. Each call has a connect timeout of four seconds and a
 * read timeout of six, at most two attempts, and a pause between them: a
 * service that is down answers as a [CosmeticsException] within twelve
 * seconds, and the caller keeps drawing the game's own skins.
 *
 * A batch is never retried on a 4xx: the request itself was refused, so a
 * second copy would be refused too. A 429 carries the wait the answer names,
 * and the caller paces the next batch by it — the batch is one a minute per
 * address (§5), which the caller spends deliberately.
 *
 * Nothing is followed and nothing is guessed: a redirect is not followed (the
 * address of an image is the one the answer named, and a redirect could point
 * elsewhere), and an image that is not https is refused before a request is
 * made.
 */
class CosmeticsApi(base: String?) {

    /** The most UUIDs one batch may carry (§5), and the most a caller sends. */
    val normalizedBase: String

    init {
        var trimmed = (base ?: "").trim()
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length - 1)
        }
        normalizedBase = trimmed
    }

    fun base(): String = normalizedBase

    /**
     * The Nebula UUID of each Minecraft UUID that is linked, and nothing for
     * the others: a tab list with one player who has no Nebula profile gets
     * the rest (§2.4).
     */
    @Throws(CosmeticsException::class)
    fun lookup(minecraft: Collection<UUID>?): Map<UUID, String> {
        val linked = HashMap<UUID, String>()
        val asked = distinctMinecraft(minecraft)
        if (asked.isEmpty()) {
            return linked
        }
        val request = JsonObject()
        val uuids = JsonArray()
        for (uuid in asked) {
            uuids.add(JsonPrimitive(uuid.toString()))
        }
        request.add("minecraftUuids", uuids)

        val answer = post("/v1/lookup/minecraft", request.toString())
        val results = answer.get("results")
        if (results == null || !results.isJsonArray) {
            throw unexpected("the lookup answer has no results")
        }
        for (element in results.asJsonArray) {
            if (!element.isJsonObject) {
                continue
            }
            val entry = element.asJsonObject
            val owner = parseUuid(string(entry, "minecraftUuid"))
            val nebula = string(entry, "nebulaUuid").lowercase(Locale.ROOT)
            if (owner == null || !isUuid(nebula)) {
                continue
            }
            linked[owner] = nebula
        }
        return linked
    }

    /** The cosmetics of each Nebula UUID the answer names, keyed by that UUID. */
    @Throws(CosmeticsException::class)
    fun cosmetics(nebulaUuids: Collection<String?>): Map<String, PlayerCosmetics> {
        val players = HashMap<String, PlayerCosmetics>()
        val asked = LinkedHashSet<String>()
        for (raw in nebulaUuids) {
            val uuid = (raw ?: "").trim().lowercase(Locale.ROOT)
            if (isUuid(uuid)) {
                asked.add(uuid)
            }
            if (asked.size >= MAX_UUIDS) {
                break
            }
        }
        if (asked.isEmpty()) {
            return players
        }
        val request = JsonObject()
        val uuids = JsonArray()
        for (uuid in asked) {
            uuids.add(JsonPrimitive(uuid))
        }
        request.add("nebulaUuids", uuids)

        val answer = post("/v1/cosmetics", request.toString())
        val entries = answer.get("players")
        if (entries == null || !entries.isJsonArray) {
            throw unexpected("the cosmetics answer has no players")
        }
        for (element in entries.asJsonArray) {
            if (!element.isJsonObject) {
                continue
            }
            val player = PlayerCosmetics.parse(element.asJsonObject)
            if (player != null) {
                players[player.nebulaUuid()] = player
            }
        }
        return players
    }

    /**
     * One PNG: a skin or a cape, and the bytes must be the image the answer
     * named when the answer named a digest.
     *
     * The address is checked against this API's own origin — an address in an
     * answer is data, not a permission — and a body that named a digest is
     * checked against it, so a substituted or a damaged file is refused before
     * a decoder or the game sees it. An answer that named an address and no
     * digest is checked as a PNG and by its shape where it is decoded. A
     * redirect is not followed either: the only image fetched is the one the
     * answer named.
     */
    @Throws(CosmeticsException::class)
    fun image(key: String?, address: String?, verified: Boolean): ByteArray {
        if (key == null || key.isEmpty()) {
            throw CosmeticsException("an image was asked for without its name", 0, 0L, null)
        }
        if (!ImageOrigin.trusted(normalizedBase, address)) {
            throw CosmeticsException("a cosmetic image is not on this API's origin", 0, 0L, null)
        }
        var last: IOException? = null
        for (attempt in 1..ATTEMPTS) {
            try {
                val answer = exchange("GET", address ?: "", null, MAX_IMAGE_BYTES)
                if (answer.status in 300..399) {
                    // A redirect is never followed: the address of an image
                    // is the one the answer named.
                    throw unexpected("a cosmetic image answered a redirect: " + answer.status)
                }
                if (answer.status == 200) {
                    if (!isPNG(answer.body)) {
                        throw unexpected("an image is not a PNG")
                    }
                    if (verified && !Digests.matches(answer.body, key)) {
                        // The file is not the image the answer named: a
                        // substituted or damaged file is refused here.
                        throw unexpected("an image does not match its digest")
                    }
                    return answer.body
                }
                if (answer.status >= 500) {
                    if (attempt < ATTEMPTS) {
                        pause(BACKOFF_MS * attempt)
                        continue
                    }
                    throw refused(answer, "the image answered " + answer.status)
                }
                throw refused(answer, "the image answered " + answer.status)
            } catch (error: IOException) {
                last = error
                if (attempt < ATTEMPTS) {
                    pause(BACKOFF_MS * attempt)
                }
            }
        }
        throw CosmeticsException("the cosmetic image could not be fetched", 0, 0L, last)
    }

    /**
     * The cosmetics of the profile the launcher named: one Minecraft name, and
     * the skin and cape the account that holds it shows now.
     *
     * It is the product's main domain, not the distribution host: the game
     * asks the address a player already has, and the releases keep theirs. The
     * answer is asked for every round and never held on this disk, so a change
     * in the Dashboard is drawn at the next one; a name the service does not
     * know, or a name two accounts hold, is nothing drawn — the game keeps
     * its own skin, and the log says which of the two it was.
     */
    @Throws(CosmeticsException::class)
    fun localPlayer(
        nick: String?,
        nebulaUuid: String?,
        accountType: String?,
        officialSkin: String?,
        officialCape: String?,
    ): PlayerCosmetics {
        val name = (nick ?: "").trim()
        if (!validNick(name)) {
            throw unexpected("a Minecraft name is 1 to 16 letters, digits or underscores")
        }
        var address = origin() + "/api/client/cosmetics?nick=" + name
        // The identity this launch is: a name is held by one account of each
        // type, so the service is told which one the launcher proved, and a
        // request without it is a Microsoft account's own.
        val kind = (accountType ?: "").trim().lowercase(Locale.ROOT)
        if (kind.isNotEmpty()) {
            address += "&type=" + kind
        }
        var last: IOException? = null
        for (attempt in 1..ATTEMPTS) {
            try {
                val answer = exchange("GET", address, null, MAX_ANSWER_BYTES)
                if (answer.status == 200) {
                    return PlayerCosmetics.local(
                        name, nebulaUuid, accountType,
                        readObject(answer, "GET /api/client/cosmetics"),
                        officialSkin, officialCape,
                    )
                }
                if (answer.status == 404 || answer.status == 409) {
                    // No profile under that name, or one name two accounts
                    // hold: neither is an account to draw, and both are the
                    // same answer here.
                    return PlayerCosmetics.none(name)
                }
                if (answer.status >= 500) {
                    if (attempt < ATTEMPTS) {
                        pause(BACKOFF_MS * attempt)
                        continue
                    }
                    throw refused(answer, "the profile answered " + answer.status)
                }
                throw refused(answer, "the profile answered " + answer.status)
            } catch (error: IOException) {
                last = error
                if (attempt < ATTEMPTS) {
                    pause(BACKOFF_MS * attempt)
                }
            }
        }
        throw CosmeticsException(
            "the cosmetics API could not be reached: " + origin(), 0, 0L, last,
        )
    }

    /**
     * The product's own address: the API base without its own prefix.
     *
     * The profile route is a second path on the same process, so a build that
     * names the API base names the profile's host as well and no second
     * address is a setting.
     */
    fun origin(): String {
        val cut = normalizedBase.indexOf("/api/")
        return if (cut > 0) normalizedBase.substring(0, cut) else normalizedBase
    }

    @Throws(CosmeticsException::class)
    private fun post(path: String, body: String): JsonObject {
        var last: IOException? = null
        for (attempt in 1..ATTEMPTS) {
            try {
                val answer = exchange(
                    "POST", normalizedBase + path, body.toByteArray(UTF8), MAX_ANSWER_BYTES,
                )
                if (answer.status == 200) {
                    try {
                        val parsed = JsonParser().parse(String(answer.body, UTF8))
                        if (!parsed.isJsonObject) {
                            throw unexpected("the answer is not an object: $path")
                        }
                        return parsed.asJsonObject
                    } catch (broken: RuntimeException) {
                        // A page that answered instead of JSON is a refused
                        // answer, not a crash of the worker.
                        throw unexpected("the answer is not JSON: $path")
                    }
                }
                if (answer.status >= 500) {
                    if (attempt < ATTEMPTS) {
                        pause(BACKOFF_MS * attempt)
                        continue
                    }
                    throw refused(answer, "$path answered " + answer.status)
                }
                // A 4xx is the request's own refusal: a second copy of it
                // would be refused too, so it is not sent.
                throw refused(answer, "$path answered " + answer.status)
            } catch (error: IOException) {
                last = error
                if (attempt < ATTEMPTS) {
                    pause(BACKOFF_MS * attempt)
                }
            }
        }
        throw CosmeticsException(
            "the cosmetics API could not be reached: $normalizedBase", 0, 0L, last,
        )
    }

    @Throws(IOException::class, CosmeticsException::class)
    private fun exchange(
        method: String,
        address: String,
        body: ByteArray?,
        cap: Int,
    ): Answer {
        // Every request goes through the one network layer, so the mode the
        // launcher wrote is the mode of every call this class makes: the batch,
        // the profile and the images alike.
        val answer = com.nebula.client.net.Network.request(
            method, address, body, cap, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS,
        )
        return Answer(answer.status(), answer.body())
    }

    private fun refused(answer: Answer, what: String): CosmeticsException {
        var wait = 0L
        var message = ""
        var code = ""
        try {
            val parsed = JsonParser().parse(String(answer.body, UTF8))
            if (parsed.isJsonObject) {
                val body = parsed.asJsonObject
                message = string(body, "message")
                code = string(body, "error")
                val retry = body.get("retryAfter")
                if (retry != null && retry.isJsonPrimitive) {
                    wait = retry.asLong * 1000L
                }
            }
        } catch (ignored: RuntimeException) {
            // A refusal that is not JSON is still a refusal: the status is
            // what the caller acts on.
        }
        if (answer.status == 429 && wait <= 0L) {
            wait = DEFAULT_RETRY_MS
        }
        val text = StringBuilder(what)
        if (code.isNotEmpty()) {
            text.append(" (").append(code).append(')')
        }
        if (message.isNotEmpty()) {
            text.append(": ").append(message)
        }
        return CosmeticsException(text.toString(), answer.status, wait, null)
    }

    private fun unexpected(what: String): CosmeticsException {
        return CosmeticsException(what, 0, 0L, null)
    }

    /** One answer body, or a refusal when it is not one JSON object. */
    @Throws(CosmeticsException::class)
    private fun readObject(answer: Answer, what: String): JsonObject {
        try {
            val parsed = JsonParser().parse(String(answer.body, UTF8))
            if (!parsed.isJsonObject) {
                throw unexpected("the answer is not an object: $what")
            }
            return parsed.asJsonObject
        } catch (broken: RuntimeException) {
            // A page that answered instead of JSON is a refused answer, not a
            // crash of the worker.
            throw unexpected("the answer is not JSON: $what")
        }
    }

    /** True when a value is a Minecraft display name. */
    private fun validNick(nick: String?): Boolean {
        if (nick == null || nick.isEmpty() || nick.length > MAX_NICK) {
            return false
        }
        for (index in nick.indices) {
            val character = nick[index]
            val letter = character in 'a'..'z' || character in 'A'..'Z'
            val digit = character in '0'..'9'
            if (!letter && !digit && character != '_') {
                return false
            }
        }
        return true
    }

    private fun pause(milliseconds: Long) {
        if (milliseconds <= 0L) {
            return
        }
        try {
            Thread.sleep(milliseconds)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun distinctMinecraft(minecraft: Collection<UUID>?): List<UUID> {
        val asked = ArrayList<UUID>()
        if (minecraft == null) {
            return asked
        }
        val seen = LinkedHashSet<UUID>()
        for (uuid in minecraft) {
            if (uuid != null) {
                seen.add(uuid)
            }
            if (seen.size >= MAX_UUIDS) {
                break
            }
        }
        asked.addAll(seen)
        return asked
    }

    private fun parseUuid(value: String?): UUID? {
        if (value == null) {
            return null
        }
        try {
            return UUID.fromString(value.trim())
        } catch (error: RuntimeException) {
            return null
        }
    }

    private fun isUuid(value: String?): Boolean = parseUuid(value) != null

    private fun isPNG(body: ByteArray?): Boolean {
        if (body == null || body.size < PNG_SIGNATURE.size) {
            return false
        }
        for (index in PNG_SIGNATURE.indices) {
            if (body[index] != PNG_SIGNATURE[index]) {
                return false
            }
        }
        return true
    }

    private fun string(body: JsonObject, name: String): String {
        val element = body.get(name)
        if (element == null || !element.isJsonPrimitive) {
            return ""
        }
        return element.asString.trim()
    }

    /** One answer, with its status and its body. */
    private class Answer(val status: Int, val body: ByteArray)

    companion object {
        /** The most UUIDs one batch may carry (§5), and the most a caller sends. */
        const val MAX_UUIDS = 64

        /** The length of a Minecraft display name. */
        private const val MAX_NICK = 16

        private const val CONNECT_TIMEOUT_MS = 4000
        private const val READ_TIMEOUT_MS = 6000
        private const val ATTEMPTS = 2
        private const val BACKOFF_MS = 800L
        private const val MAX_ANSWER_BYTES = 1_048_576
        private const val MAX_IMAGE_BYTES = 65_536
        private const val DEFAULT_RETRY_MS = 60_000L
        private val UTF8 = Charsets.UTF_8
        private val PNG_SIGNATURE = byteArrayOf(
            0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
            0x0D, 0x0A, 0x1A, 0x0A,
        )
    }
}
