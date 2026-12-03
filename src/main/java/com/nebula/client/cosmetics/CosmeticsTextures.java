package com.nebula.client.cosmetics;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Log;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

/**
 * The game's textures for this service's images, one per digest.
 *
 * <p>A texture is keyed by the digest the answer named and registered once, so
 * a tab list of twenty players costs twenty images and a frame costs none: the
 * game asks for a {@link ResourceLocation} it already holds
 * ({@link #location(String)}). A skin whose digest changed is a new texture,
 * and the old one stays for the players who still show it.</p>
 *
 * <p>The work is split in two threads. Bytes are read and decoded on the
 * cosmetics worker ({@link #load(String, String, boolean)}) — this disk first,
 * the address the answer named second — so nothing here waits on a network on
 * the game thread. The texture itself is created on the game thread, in
 * {@link #poll()}: a {@code DynamicTexture} asks the graphics driver for a
 * texture name, which is the one call that must not happen on a worker.</p>
 *
 * <p>A legacy skin (64×32) is widened to 64×64 before the game sees it
 * ({@link LegacySkin}), with the arm and the leg the modern layout keeps at
 * the bottom. A cape stays 64×32, which is the shape the game's own capes
 * have.</p>
 *
 * <p>Nothing grows without a bound: {@link #retain(Set)} is called by the
 * manager with the digests the game is drawing now, and the textures that are
 * not among them are deleted — oldest first — once the cache holds more than
 * its limit. A digest that was already registered is never registered again,
 * which is what would leak a texture per tick.</p>
 *
 * <p>A failure is remembered for five minutes, so an address that does not
 * answer is not asked for every tick: the game keeps drawing what it drew, and
 * a later attempt is one request, not a loop.</p>
 */
public final class CosmeticsTextures {

    /** The side of one image, and the height of a cape (§4 of the contract). */
    private static final int SIDE = LegacySkin.SIDE;
    private static final int CAPE_HEIGHT = 32;

    /** How many textures are kept: beyond this, the ones not drawn are deleted. */
    private static final int MAX_TEXTURES = 192;

    private static final long RETRY_MS = 5 * 60 * 1000L;

    /**
     * How long a texture that is not drawn stays anyway. A player can hold a
     * {@code ResourceLocation} this mod no longer has an answer for — the
     * answer expires before the next one arrives — so a texture is never taken
     * away while anyone could still bind it: ten minutes is longer than a round
     * and longer than the answer in memory.
     */
    private static final long RELEASE_AFTER_MS = 10 * 60 * 1000L;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final CosmeticsCache cache;
    private final CosmeticsWorker worker;
    private final ImageSource source;

    private final Object lock = new Object();

    /** Registered textures, by digest. Only the game thread reads this map. */
    private final Map<String, ResourceLocation> loaded = new HashMap<String, ResourceLocation>();

    /** When each texture was last drawn, by digest. Only the game thread. */
    private final Map<String, Long> usedAt = new HashMap<String, Long>();

    /** Decoded images waiting for the game thread, written by the worker. */
    private final Map<String, BufferedImage> decoded = new HashMap<String, BufferedImage>();

    /** Digests one request is already on its way for. */
    private final Map<String, Boolean> asked = new HashMap<String, Boolean>();

    /** Digests that failed, and when: an address is asked again later. */
    private final Map<String, Long> failedAt = new HashMap<String, Long>();

    public CosmeticsTextures(CosmeticsCache cache, CosmeticsWorker worker, ImageSource source) {
        this.cache = cache;
        this.worker = worker;
        this.source = source;
    }

    /** True when this digest is ready, which is what the game thread draws. */
    public boolean isLoaded(String sha256) {
        return loaded.containsKey(sha256);
    }

    /** The texture of one digest, or null while it is on its way. */
    public ResourceLocation location(String sha256) {
        return sha256 == null ? null : loaded.get(sha256);
    }

    /**
     * Asks the worker for one image, once. A digest that is ready, on its way
     * or recently failed costs nothing here, so a tick cannot repeat a request.
     *
     * <p>{@code key} names the cache file: the answer's digest when it named
     * one, and the digest of the address otherwise. {@code verified} is what
     * decides whether the bytes are checked against the key — an answer that
     * named an address and no digest is checked where it is decoded.</p>
     */
    public void request(final String key, final String url, final boolean cape,
            final boolean verified) {
        String sha = key == null ? "" : key.toLowerCase(Locale.ROOT);
        if (sha.isEmpty() || url == null || url.isEmpty() || loaded.containsKey(sha)) {
            return;
        }
        synchronized (lock) {
            if (asked.containsKey(sha) || decoded.containsKey(sha)) {
                return;
            }
            Long failed = failedAt.get(sha);
            if (failed != null && System.currentTimeMillis() - failed.longValue() < RETRY_MS) {
                return;
            }
            asked.put(sha, Boolean.TRUE);
        }
        boolean queued = worker.submit(new Runnable() {
            @Override
            public void run() {
                load(sha, url, cape, verified);
            }
        });
        if (!queued) {
            // The queue was full and the task was dropped: the digest is not on
            // its way, so the marker is cleared and a later tick asks again.
            // Leaving it set would keep the image from ever being fetched.
            synchronized (lock) {
                asked.remove(sha);
            }
        }
    }

    /**
     * Reads and decodes one image, on the worker. The disk is asked first, so
     * a restart draws the skins it drew last time without a request.
     */
    public void load(String sha256, String url, boolean cape, boolean verified) {
        try {
            byte[] bytes = cache.readTexture(sha256);
            if (bytes != null && verified && !Digests.matches(bytes, sha256)) {
                // A file this disk holds is not the image the answer named:
                // the cache is damaged or was substituted, so it is removed
                // and the image is fetched again.
                Log.warn("[nebula] cosmetics: a cached image does not match its digest: {}",
                        sha256);
                cache.removeTexture(sha256);
                bytes = null;
            }
            if (bytes == null) {
                bytes = source.image(sha256, url, verified);
                cache.writeTexture(sha256, bytes);
            }
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) {
                throw new IOException("the image could not be decoded");
            }
            BufferedImage ready = image;
            if (!cape && LegacySkin.needsWidening(image.getWidth(), image.getHeight())) {
                ready = LegacySkin.widen(image);
            }
            boolean shape = ready.getWidth() == SIDE
                    && (cape ? ready.getHeight() == CAPE_HEIGHT : ready.getHeight() == SIDE);
            if (!shape) {
                throw new IOException("the image is " + ready.getWidth() + "x" + ready.getHeight());
            }
            synchronized (lock) {
                decoded.put(sha256, ready);
            }
        } catch (Exception error) {
            // An image that cannot be read is not a failure of the game: the
            // player keeps the skin the game draws, and the digest is asked
            // again after a while.
            Log.warn("[nebula] cosmetics: {} could not be loaded: {}", sha256, error.toString());
            synchronized (lock) {
                failedAt.put(sha256, Long.valueOf(System.currentTimeMillis()));
            }
        } finally {
            synchronized (lock) {
                asked.remove(sha256);
            }
        }
    }

    /**
     * Registers every decoded image, on the game thread. It is called once per
     * tick, and it does nothing when no image arrived.
     */
    public void poll() {
        List<Map.Entry<String, BufferedImage>> ready;
        synchronized (lock) {
            if (decoded.isEmpty()) {
                return;
            }
            ready = new ArrayList<Map.Entry<String, BufferedImage>>(decoded.entrySet());
            decoded.clear();
        }
        for (Map.Entry<String, BufferedImage> entry : ready) {
            register(entry.getKey(), entry.getValue());
        }
    }

    /**
     * Keeps the textures the game is drawing now and deletes the rest once the
     * cache is over its limit, oldest first. It is called once per tick, on the
     * game thread, with the digests the manager just applied.
     */
    public void retain(Set<String> inUse) {
        long now = System.currentTimeMillis();
        if (inUse != null) {
            for (String sha : inUse) {
                if (sha != null && loaded.containsKey(sha)) {
                    usedAt.put(sha, Long.valueOf(now));
                }
            }
        }
        if (loaded.size() <= MAX_TEXTURES) {
            return;
        }
        long stale = now - RELEASE_AFTER_MS;
        List<String> unused = new ArrayList<String>();
        for (String sha : loaded.keySet()) {
            if (inUse != null && inUse.contains(sha)) {
                continue;
            }
            if (ageOf(sha) >= stale) {
                // Drawn within the grace: a player may still hold it, and a
                // delete would leave the game with a missing texture.
                continue;
            }
            unused.add(sha);
        }
        Collections.sort(unused, new Comparator<String>() {
            @Override
            public int compare(String left, String right) {
                return Long.valueOf(ageOf(left)).compareTo(Long.valueOf(ageOf(right)));
            }
        });
        int remove = loaded.size() - MAX_TEXTURES;
        for (int index = 0; index < unused.size() && index < remove; index++) {
            drop(unused.get(index));
        }
    }

    private long ageOf(String sha256) {
        Long used = usedAt.get(sha256);
        return used == null ? 0L : used.longValue();
    }

    /** Deletes one texture the game is not drawing, and forgets it. */
    private void drop(String sha256) {
        ResourceLocation location = loaded.remove(sha256);
        usedAt.remove(sha256);
        if (location == null) {
            return;
        }
        try {
            mc.getTextureManager().deleteTexture(location);
            Log.info("[nebula] cosmetics: a texture was released ({} kept)",
                    Integer.valueOf(loaded.size()));
        } catch (Throwable error) {
            // A texture the driver refuses to release is the only thing lost:
            // the digest is forgotten here, and the game draws what it drew.
            Log.warn("[nebula] cosmetics: a texture could not be released: {}", sha256);
        }
    }

    private void register(String sha256, BufferedImage image) {
        if (loaded.containsKey(sha256)) {
            return;
        }
        try {
            int width = image.getWidth();
            int height = image.getHeight();
            DynamicTexture texture = new DynamicTexture(width, height);
            int[] pixels = texture.getTextureData();
            image.getRGB(0, 0, width, height, pixels, 0, width);
            texture.updateDynamicTexture();
            ResourceLocation location = new ResourceLocation(Brand.MOD_ID, "skins/" + sha256);
            mc.getTextureManager().loadTexture(location, texture);
            loaded.put(sha256, location);
            usedAt.put(sha256, Long.valueOf(System.currentTimeMillis()));
        } catch (Throwable error) {
            // A texture the driver refuses is not a reason to close the game:
            // the player keeps what the game draws.
            Log.error("[nebula] cosmetics: a texture could not be registered", error);
        }
    }
}
