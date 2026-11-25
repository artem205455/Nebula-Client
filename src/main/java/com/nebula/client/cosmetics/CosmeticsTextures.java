package com.nebula.client.cosmetics;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Log;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
 * <p>A legacy skin (64×32) is widened to 64×64 before the game sees it, with
 * the arm and the leg the modern layout keeps at the bottom. A cape stays
 * 64×32, which is the shape the game's own capes have.</p>
 *
 * <p>A failure is remembered for five minutes, so an address that does not
 * answer is not asked for every tick: the game keeps drawing what it drew, and
 * a later attempt is one request, not a loop.</p>
 */
public final class CosmeticsTextures {

    /** The side of one image, and the two heights (§4 of the contract). */
    private static final int SIDE = 64;
    private static final int LEGACY_HEIGHT = 32;
    private static final int CAPE_HEIGHT = 32;

    private static final long RETRY_MS = 5 * 60 * 1000L;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final CosmeticsCache cache;
    private final CosmeticsWorker worker;
    private final ImageSource source;

    private final Object lock = new Object();

    /** Registered textures, by digest. Only the game thread reads this map. */
    private final Map<String, ResourceLocation> loaded = new HashMap<String, ResourceLocation>();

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
     */
    public void request(final String sha256, final String url, final boolean cape) {
        String sha = sha256 == null ? "" : sha256.toLowerCase(Locale.ROOT);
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
        worker.submit(new Runnable() {
            @Override
            public void run() {
                load(sha, url, cape);
            }
        });
    }

    /**
     * Reads and decodes one image, on the worker. The disk is asked first, so
     * a restart draws the skins it drew last time without a request.
     */
    public void load(String sha256, String url, boolean cape) {
        try {
            byte[] bytes = cache.readTexture(sha256);
            if (bytes == null) {
                bytes = source.image(url);
                cache.writeTexture(sha256, bytes);
            }
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) {
                throw new IOException("the image could not be decoded");
            }
            BufferedImage ready = image;
            if (!cape && image.getWidth() == SIDE && image.getHeight() == LEGACY_HEIGHT) {
                ready = widen(image);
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

    private void register(String sha256, BufferedImage image) {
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
        } catch (Throwable error) {
            // A texture the driver refuses is not a reason to close the game:
            // the player keeps what the game draws.
            Log.error("[nebula] cosmetics: a texture could not be registered", error);
        }
    }

    /**
     * Widens a legacy 64×32 skin to 64×64. The arm and the leg are the two
     * regions the modern layout keeps at the bottom of the image, and the rest
     * of the new image stays transparent.
     */
    private static BufferedImage widen(BufferedImage legacy) {
        BufferedImage modern = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
        int[] top = legacy.getRGB(0, 0, SIDE, LEGACY_HEIGHT, null, 0, SIDE);
        modern.setRGB(0, 0, SIDE, LEGACY_HEIGHT, top, 0, SIDE);
        int[] leg = legacy.getRGB(0, 16, 16, 16, null, 0, 16);
        modern.setRGB(16, 48, 16, 16, leg, 0, 16);
        int[] arm = legacy.getRGB(40, 16, 16, 16, null, 0, 16);
        modern.setRGB(32, 48, 16, 16, arm, 0, 16);
        return modern;
    }
}
