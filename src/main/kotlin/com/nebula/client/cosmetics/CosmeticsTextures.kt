package com.nebula.client.cosmetics

import com.nebula.client.core.Brand
import com.nebula.client.core.Log
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.HashMap
import java.util.Locale
import java.util.Map
import javax.imageio.ImageIO
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.util.ResourceLocation

/**
 * The game's textures for this service's images, one per digest.
 *
 * A texture is keyed by the digest the answer named and registered once, so a
 * tab list of twenty players costs twenty images and a frame costs none: the
 * game asks for a [ResourceLocation] it already holds (`location`). A skin
 * whose digest changed is a new texture, and the old one stays for the players
 * who still show it.
 *
 * The work is split in two threads. Bytes are read and decoded on the
 * cosmetics worker (`load`) — this disk first, the address the answer named
 * second — so nothing here waits on a network on the game thread. The texture
 * itself is created on the game thread, in `poll`: a `DynamicTexture` asks
 * the graphics driver for a texture name, which is the one call that must not
 * happen on a worker.
 *
 * A legacy skin (64×32) is widened to 64×64 before the game sees it
 * ([LegacySkin]), with the arm and the leg the modern layout keeps at the
 * bottom. A cape stays 64×32, which is the shape the game's own capes have.
 *
 * Nothing grows without a bound: `retain(Set)` is called by the manager with
 * the digests the game is drawing now, and the textures that are not among
 * them are deleted — oldest first — once the cache holds more than its limit.
 * A digest that was already registered is never registered again, which is
 * what would leak a texture per tick.
 *
 * A failure is remembered for five minutes, so an address that does not answer
 * is not asked for every tick: the game keeps drawing what it drew, and a
 * later attempt is one request, not a loop.
 */
class CosmeticsTextures(
    private val cache: CosmeticsCache,
    private val worker: CosmeticsWorker,
    private val source: ImageSource,
) {

    private val mc = Minecraft.getMinecraft()

    private val lock = Any()

    /** Registered textures, by digest. Only the game thread reads this map. */
    private val loaded = HashMap<String, ResourceLocation>()

    /** When each texture was last drawn, by digest. Only the game thread. */
    private val usedAt = HashMap<String, Long>()

    /** Decoded images waiting for the game thread, written by the worker. */
    private val decoded = HashMap<String, BufferedImage>()

    /** Digests one request is already on its way for. */
    private val asked = HashMap<String, Boolean>()

    /** Digests that failed, and when: an address is asked again later. */
    private val failedAt = HashMap<String, Long>()

    /** True when this digest is ready, which is what the game thread draws. */
    fun isLoaded(sha256: String?): Boolean {
        return sha256 != null && loaded.containsKey(sha256)
    }

    /** The texture of one digest, or null while it is on its way. */
    fun location(sha256: String?): ResourceLocation? {
        return if (sha256 == null) null else loaded[sha256]
    }

    /**
     * Asks the worker for one image, once. A digest that is ready, on its way
     * or recently failed costs nothing here, so a tick cannot repeat a request.
     *
     * `key` names the cache file: the answer's digest when it named one, and
     * the digest of the address otherwise. `verified` is what decides whether
     * the bytes are checked against the key — an answer that named an address
     * and no digest is checked where it is decoded.
     */
    fun request(key: String?, url: String?, cape: Boolean, verified: Boolean) {
        val sha = (key ?: "").lowercase(Locale.ROOT)
        if (sha.isEmpty() || url == null || url.isEmpty() || loaded.containsKey(sha)) {
            return
        }
        synchronized(lock) {
            if (asked.containsKey(sha) || decoded.containsKey(sha)) {
                return
            }
            val failed = failedAt[sha]
            if (failed != null && System.currentTimeMillis() - failed < RETRY_MS) {
                return
            }
            asked[sha] = true
        }
        val queued = worker.submit(Runnable { load(sha, url, cape, verified) })
        if (!queued) {
            // The queue was full and the task was dropped: the digest is not
            // on its way, so the marker is cleared and a later tick asks
            // again. Leaving it set would keep the image from ever being
            // fetched.
            synchronized(lock) {
                asked.remove(sha)
            }
        }
    }

    /**
     * Reads and decodes one image, on the worker. The disk is asked first, so
     * a restart draws the skins it drew last time without a request.
     */
    fun load(sha256: String, url: String, cape: Boolean, verified: Boolean) {
        try {
            var bytes: ByteArray? = cache.readTexture(sha256)
            if (bytes != null && verified && !Digests.matches(bytes, sha256)) {
                // A file this disk holds is not the image the answer named:
                // the cache is damaged or was substituted, so it is removed
                // and the image is fetched again.
                Log.warn(
                    "[nebula] cosmetics: a cached image does not match its digest: {}",
                    sha256,
                )
                cache.removeTexture(sha256)
                bytes = null
            }
            val data = bytes ?: source.image(sha256, url, verified).also {
                cache.writeTexture(sha256, it)
            }
            val image = ImageIO.read(ByteArrayInputStream(data))
            if (image == null) {
                throw IOException("the image could not be decoded")
            }
            var ready = image
            if (!cape && LegacySkin.needsWidening(image.width, image.height)) {
                ready = LegacySkin.widen(image)
            }
            val shape = ready.width == SIDE &&
                (if (cape) ready.height == CAPE_HEIGHT else ready.height == SIDE)
            if (!shape) {
                throw IOException("the image is " + ready.width + "x" + ready.height)
            }
            synchronized(lock) {
                decoded[sha256] = ready
            }
        } catch (error: Exception) {
            // An image that cannot be read is not a failure of the game: the
            // player keeps the skin the game draws, and the digest is asked
            // again after a while.
            Log.warn(
                "[nebula] cosmetics: {} could not be loaded: {}",
                sha256, error.toString(),
            )
            synchronized(lock) {
                failedAt[sha256] = System.currentTimeMillis()
            }
        } finally {
            synchronized(lock) {
                asked.remove(sha256)
            }
        }
    }

    /**
     * Registers every decoded image, on the game thread. It is called once
     * per tick, and it does nothing when no image arrived.
     */
    fun poll() {
        val ready: List<Pair<String, BufferedImage>> = synchronized(lock) {
            if (decoded.isEmpty()) {
                return
            }
            val copy = decoded.entries.map { Pair(it.key, it.value) }
            decoded.clear()
            copy
        }
        for ((sha256, image) in ready) {
            register(sha256, image)
        }
    }

    /**
     * Keeps the textures the game is drawing now and deletes the rest once
     * the cache is over its limit, oldest first. It is called once per tick,
     * on the game thread, with the digests the manager just applied.
     */
    fun retain(inUse: Set<String?>?) {
        val now = System.currentTimeMillis()
        if (inUse != null) {
            for (sha in inUse) {
                if (sha != null && loaded.containsKey(sha)) {
                    usedAt[sha] = now
                }
            }
        }
        if (loaded.size <= MAX_TEXTURES) {
            return
        }
        val stale = now - RELEASE_AFTER_MS
        val unused = ArrayList<String>()
        for (sha in loaded.keys) {
            if (inUse != null && inUse.contains(sha)) {
                continue
            }
            if (ageOf(sha) >= stale) {
                // Drawn within the grace: a player may still hold it, and a
                // delete would leave the game with a missing texture.
                continue
            }
            unused.add(sha)
        }
        Collections.sort(unused, Comparator<String> { left, right ->
            ageOf(left).compareTo(ageOf(right))
        })
        val remove = loaded.size - MAX_TEXTURES
        for (index in 0 until minOf(unused.size, remove)) {
            drop(unused[index])
        }
    }

    private fun ageOf(sha256: String): Long {
        return usedAt[sha256] ?: 0L
    }

    /** Deletes one texture the game is not drawing, and forgets it. */
    private fun drop(sha256: String) {
        val location = loaded.remove(sha256)
        usedAt.remove(sha256)
        if (location == null) {
            return
        }
        try {
            mc.getTextureManager().deleteTexture(location)
            Log.info(
                "[nebula] cosmetics: a texture was released ({} kept)",
                loaded.size,
            )
        } catch (error: Throwable) {
            // A texture the driver refuses to release is the only thing lost:
            // the digest is forgotten here, and the game draws what it drew.
            Log.warn("[nebula] cosmetics: a texture could not be released: {}", sha256)
        }
    }

    private fun register(sha256: String, image: BufferedImage) {
        if (loaded.containsKey(sha256)) {
            return
        }
        try {
            val width = image.width
            val height = image.height
            val texture = DynamicTexture(width, height)
            val pixels = texture.getTextureData()
            image.getRGB(0, 0, width, height, pixels, 0, width)
            texture.updateDynamicTexture()
            val location = ResourceLocation(Brand.MOD_ID, "skins/$sha256")
            mc.getTextureManager().loadTexture(location, texture)
            loaded[sha256] = location
            usedAt[sha256] = System.currentTimeMillis()
        } catch (error: Throwable) {
            // A texture the driver refuses is not a reason to close the game:
            // the player keeps what the game draws.
            Log.error("[nebula] cosmetics: a texture could not be registered", error)
        }
    }

    private companion object {
        /** The side of one image, and the height of a cape (§4 of the contract). */
        private const val SIDE = LegacySkin.SIDE
        private const val CAPE_HEIGHT = 32

        /** How many textures are kept: beyond this, the ones not drawn are deleted. */
        private const val MAX_TEXTURES = 192

        private const val RETRY_MS = 5 * 60 * 1000L

        /**
         * How long a texture that is not drawn stays anyway. A player can hold
         * a `ResourceLocation` this mod no longer has an answer for — the
         * answer expires before the next one arrives — so a texture is never
         * taken away while anyone could still bind it: ten minutes is longer
         * than a round and longer than the answer in memory.
         */
        private const val RELEASE_AFTER_MS = 10 * 60 * 1000L
    }
}
