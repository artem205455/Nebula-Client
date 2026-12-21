package com.nebula.client.cosmetics

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nebula.client.core.Log
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Arrays
import java.util.Comparator
import java.util.HashMap
import java.util.Locale
import java.util.Map

/**
 * What survives a restart: the answer for each Minecraft UUID, and each image.
 *
 * The contract's own numbers (§8): ten minutes in memory, a day on disk per
 * Minecraft UUID, and the digest of an image is what the texture cache is
 * keyed by — so a changed skin is a changed digest and a new texture, and a
 * skin that did not change costs no request.
 *
 * One file per Minecraft UUID, under
 * `config/nebula/cosmetics/players/{uuid}.json`:
 *
 * ```
 * {"schema":1,"readAt":1795000000000,"nebulaUuid":"7c9e6679-…","player":{…}}
 * ```
 *
 * `player` is the answer's own shape and is absent when only the link is
 * known. An image is a file named by its digest, under
 * `config/nebula/cosmetics/textures/{sha256}.png`, and the folder is kept
 * to a few hundred files: an old image is deleted, never left to grow.
 *
 * Every method here is called from the cosmetics worker except the two
 * reads — `player(String)` and `link(String)` — which only touch memory,
 * because the game thread must never wait for this disk. A write goes to a
 * temporary file and is then moved over the target, the same guarantee the
 * launcher's own files carry.
 */
class CosmeticsCache(
    private val rootDirectory: File,
    private val clock: Clock,
) {

    constructor(directory: File) : this(
        directory,
        object : Clock {
            override fun now(): Long = System.currentTimeMillis()
        },
    )

    private val playersDirectory = File(rootDirectory, "players")
    private val texturesDirectory = File(rootDirectory, "textures")

    private val entries = HashMap<String, Entry>()
    private val links = HashMap<String, Link>()

    fun directory(): File = rootDirectory

    /** One player's answer, when memory holds one that is younger than ten minutes. */
    @Synchronized
    fun player(minecraft: String?): PlayerCosmetics? {
        if (minecraft == null) {
            return null
        }
        val entry = entries[minecraft] ?: return null
        if (clock.now() - entry.readAt > MEMORY_TTL_MS) {
            return null
        }
        return entry.player
    }

    /** The Nebula UUID of one Minecraft UUID, when this cache already knows it. */
    @Synchronized
    fun link(minecraft: String?): String? {
        if (minecraft == null) {
            return null
        }
        val link = links[minecraft] ?: return null
        if (clock.now() - link.readAt > DISK_TTL_MS) {
            return null
        }
        return link.nebulaUuid
    }

    /** Reads one file into memory. It is called from the worker, once per round. */
    @Synchronized
    fun load(minecraft: String?) {
        if (minecraft == null || minecraft.isEmpty() || entries.containsKey(minecraft)) {
            return
        }
        val file = fileOf(minecraft)
        if (!file.isFile) {
            return
        }
        try {
            val text = String(Files.readAllBytes(file.toPath()), UTF8)
            val parsed = JsonParser().parse(text)
            if (!parsed.isJsonObject) {
                return
            }
            val document = parsed.asJsonObject
            val readAt = if (document.has("readAt")) document.get("readAt").asLong else 0L
            val now = clock.now()
            if (readAt <= 0L || now - readAt > DISK_TTL_MS) {
                return
            }
            val nebula = string(document, "nebulaUuid").lowercase(Locale.ROOT)
            if (nebula.isNotEmpty()) {
                links[minecraft] = Link(nebula, readAt)
            }
            val entry = document.get("player")
            if (entry != null && entry.isJsonObject) {
                val cosmetics = PlayerCosmetics.parse(entry.asJsonObject)
                if (cosmetics != null) {
                    entries[minecraft] = Entry(cosmetics, readAt)
                }
            }
        } catch (error: Exception) {
            // A file this build cannot read is not worth a failure: the player
            // is asked for again, and the log says which file it was.
            Log.warn(
                "[nebula] cosmetics: {} could not be read: {}",
                file.absolutePath, error.toString(),
            )
        }
    }

    /** Remembers the link of one player, in memory and on disk. */
    @Synchronized
    fun rememberLink(minecraft: String?, nebula: String?) {
        if (minecraft == null || minecraft.isEmpty() ||
            nebula == null || nebula.isEmpty()
        ) {
            return
        }
        val now = clock.now()
        val uuid = nebula.lowercase(Locale.ROOT)
        links[minecraft] = Link(uuid, now)
        write(minecraft, now, uuid, entries[minecraft])
    }

    /** Remembers one answer, in memory and on disk. */
    @Synchronized
    fun remember(minecraft: String?, cosmetics: PlayerCosmetics?) {
        if (minecraft == null || minecraft.isEmpty() || cosmetics == null) {
            return
        }
        val now = clock.now()
        val entry = Entry(cosmetics, now)
        entries[minecraft] = entry
        links[minecraft] = Link(cosmetics.nebulaUuid(), now)
        write(minecraft, now, cosmetics.nebulaUuid(), entry)
    }

    /**
     * Remembers one answer for this run only.
     *
     * It is the profile the launcher named: the game asks for it every round,
     * so a copy on this disk could only be a stale skin after a change in the
     * Dashboard. It is therefore never written, and a restart asks the service
     * again before it draws anything.
     */
    @Synchronized
    fun rememberOnly(minecraft: String?, cosmetics: PlayerCosmetics?) {
        if (minecraft == null || minecraft.isEmpty() || cosmetics == null) {
            return
        }
        entries[minecraft] = Entry(cosmetics, clock.now())
    }

    /** The bytes of one image, or null when this disk does not hold it. */
    fun readTexture(sha256: String?): ByteArray? {
        val file = textureFile(sha256)
        if (file == null || !file.isFile) {
            return null
        }
        return try {
            Files.readAllBytes(file.toPath())
        } catch (error: IOException) {
            null
        }
    }

    /** Keeps one image by its digest, and prunes the folder afterwards. */
    fun writeTexture(sha256: String?, bytes: ByteArray?) {
        val file = textureFile(sha256)
        if (file == null || bytes == null || bytes.isEmpty()) {
            return
        }
        try {
            writeAtomically(file, bytes)
            pruneTextures()
        } catch (error: IOException) {
            Log.warn(
                "[nebula] cosmetics: {} could not be written: {}",
                file.absolutePath, error.toString(),
            )
        }
    }

    /**
     * Removes one image this disk holds, for a file that is not the image it
     * was named as: a damaged or substituted file is dropped rather than read
     * again on the next launch.
     */
    fun removeTexture(sha256: String?) {
        val file = textureFile(sha256)
        if (file != null && file.isFile && !file.delete()) {
            Log.warn("[nebula] cosmetics: {} could not be removed", file.absolutePath)
        }
    }

    /**
     * Forgets entries that aged out of their own window.
     *
     * The manager calls this once a tick. A player who left the world is still
     * forgotten by the applier, but the cache itself was the one map that
     * never let go: an evening on a busy server kept one entry per player
     * ever seen for the life of the game. Only the age is used here, not the
     * list of players in this tick: the worker can learn a link for a player
     * who has not been applied yet, and removing by that list would drop the
     * link before its answer arrives.
     */
    @Synchronized
    fun retain() {
        val now = clock.now()
        val answers = entries.entries.iterator()
        while (answers.hasNext()) {
            if (now - answers.next().value.readAt > MEMORY_TTL_MS) {
                answers.remove()
            }
        }
        val remembered = links.entries.iterator()
        while (remembered.hasNext()) {
            if (now - remembered.next().value.readAt > DISK_TTL_MS) {
                remembered.remove()
            }
        }
    }

    /** Keeps the folder of images to a few hundred files, oldest deleted first. */
    fun pruneTextures() {
        val files = texturesDirectory.listFiles()
        if (files == null || files.size <= MAX_TEXTURES) {
            return
        }
        Arrays.sort(files, Comparator<File> { left, right ->
            val a = left.lastModified()
            val b = right.lastModified()
            if (a < b) -1 else if (a > b) 1 else 0
        })
        val remove = files.size - MAX_TEXTURES
        for (index in 0 until remove) {
            val file = files[index]
            if (file.isFile && !file.delete()) {
                Log.warn("[nebula] cosmetics: {} could not be removed", file.absolutePath)
            }
        }
    }

    private fun textureFile(sha256: String?): File? {
        if (sha256 == null || sha256.length != 64) {
            return null
        }
        for (index in sha256.indices) {
            val character = sha256[index]
            val hex = character in '0'..'9' || character in 'a'..'f'
            if (!hex) {
                return null
            }
        }
        return File(texturesDirectory, "$sha256.png")
    }

    private fun fileOf(minecraft: String): File {
        return File(playersDirectory, minecraft.lowercase(Locale.ROOT) + ".json")
    }

    private fun write(minecraft: String, readAt: Long, nebula: String, entry: Entry?) {
        val document = JsonObject()
        document.addProperty("schema", SCHEMA)
        document.addProperty("readAt", readAt)
        document.addProperty("nebulaUuid", nebula)
        // An answer that has already aged out is not written beside a fresh
        // link. The document carries one readAt for both, and the next launch
        // trusts it: keeping a stale answer here would hand it a new lifetime
        // and serve a skin or a cape that expired half an hour ago as fresh.
        if (entry != null && readAt - entry.readAt <= MEMORY_TTL_MS) {
            document.add("player", entry.player.toJson())
        }
        try {
            writeAtomically(fileOf(minecraft), document.toString().toByteArray(UTF8))
        } catch (error: IOException) {
            Log.warn(
                "[nebula] cosmetics: {} could not be written: {}",
                fileOf(minecraft).absolutePath, error.toString(),
            )
        }
    }

    @Throws(IOException::class)
    private fun writeAtomically(file: File, bytes: ByteArray) {
        val parent = file.parentFile
        if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
            throw IOException("cannot create $parent")
        }
        val temporary = File(file.absolutePath + ".tmp")
        Files.write(temporary.toPath(), bytes)
        try {
            Files.move(
                temporary.toPath(), file.toPath(),
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (notAtomic: AtomicMoveNotSupportedException) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun string(document: JsonObject, name: String): String {
        val element = document.get(name)
        if (element == null || !element.isJsonPrimitive) {
            return ""
        }
        return element.asString.trim()
    }

    /** One player's answer with the time it was read. */
    private class Entry(val player: PlayerCosmetics, val readAt: Long)

    /** One link with the time it was read. */
    private class Link(val nebulaUuid: String, val readAt: Long)

    /** The time this cache reads, so a check can advance it without sleeping. */
    interface Clock {
        fun now(): Long
    }

    private companion object {
        private val UTF8 = Charsets.UTF_8

        private const val MEMORY_TTL_MS = 10 * 60 * 1000L
        private const val DISK_TTL_MS = 24 * 60 * 60 * 1000L
        private const val MAX_TEXTURES = 256
        private const val SCHEMA = 1
    }
}
