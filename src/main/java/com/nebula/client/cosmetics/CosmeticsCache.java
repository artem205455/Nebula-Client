package com.nebula.client.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Log;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/**
 * What survives a restart: the answer for each Minecraft UUID, and each image.
 *
 * <p>The contract's own numbers (§8): ten minutes in memory, a day on disk per
 * Minecraft UUID, and the digest of an image is what the texture cache is keyed
 * by — so a changed skin is a changed digest and a new texture, and a skin that
 * did not change costs no request.</p>
 *
 * <p>One file per Minecraft UUID, under
 * {@code config/nebula/cosmetics/players/{uuid}.json}:</p>
 *
 * <pre>
 * {"schema":1,"readAt":1795000000000,"nebulaUuid":"7c9e6679-…","player":{…}}
 * </pre>
 *
 * <p>{@code player} is the answer's own shape and is absent when only the link
 * is known. An image is a file named by its digest, under
 * {@code config/nebula/cosmetics/textures/{sha256}.png}, and the folder is kept
 * to a few hundred files: an old image is deleted, never left to grow.</p>
 *
 * <p>Every method here is called from the cosmetics worker except the two
 * reads — {@link #player(String)} and {@link #link(String)} — which only touch
 * memory, because the game thread must never wait for this disk. A write goes
 * to a temporary file and is then moved over the target, the same guarantee
 * the launcher's own files carry.</p>
 */
public final class CosmeticsCache {

    private static final Charset UTF8 = Charset.forName("UTF-8");

    private static final long MEMORY_TTL_MS = 10 * 60 * 1000L;
    private static final long DISK_TTL_MS = 24 * 60 * 60 * 1000L;
    private static final int MAX_TEXTURES = 256;
    private static final int SCHEMA = 1;

    private final File directory;
    private final File playersDirectory;
    private final File texturesDirectory;

    private final Map<String, Entry> entries = new HashMap<String, Entry>();
    private final Map<String, Link> links = new HashMap<String, Link>();

    /** The clock, which the build check replaces so eviction needs no waiting. */
    private final Clock clock;

    public CosmeticsCache(File directory) {
        this(directory, new Clock() {
            @Override
            public long now() {
                return System.currentTimeMillis();
            }
        });
    }

    CosmeticsCache(File directory, Clock clock) {
        this.directory = directory;
        this.playersDirectory = new File(directory, "players");
        this.texturesDirectory = new File(directory, "textures");
        this.clock = clock;
    }

    public File directory() {
        return directory;
    }

    /** One player's answer, when memory holds one that is younger than ten minutes. */
    public synchronized PlayerCosmetics player(String minecraft) {
        if (minecraft == null) {
            return null;
        }
        Entry entry = entries.get(minecraft);
        if (entry == null) {
            return null;
        }
        if (clock.now() - entry.readAt > MEMORY_TTL_MS) {
            return null;
        }
        return entry.player;
    }

    /** The Nebula UUID of one Minecraft UUID, when this cache already knows it. */
    public synchronized String link(String minecraft) {
        if (minecraft == null) {
            return null;
        }
        Link link = links.get(minecraft);
        if (link == null) {
            return null;
        }
        if (clock.now() - link.readAt > DISK_TTL_MS) {
            return null;
        }
        return link.nebulaUuid;
    }

    /** Reads one file into memory. It is called from the worker, once per round. */
    public synchronized void load(String minecraft) {
        if (minecraft == null || minecraft.isEmpty() || entries.containsKey(minecraft)) {
            return;
        }
        File file = fileOf(minecraft);
        if (!file.isFile()) {
            return;
        }
        try {
            String text = new String(Files.readAllBytes(file.toPath()), UTF8);
            JsonElement parsed = new JsonParser().parse(text);
            if (!parsed.isJsonObject()) {
                return;
            }
            JsonObject document = parsed.getAsJsonObject();
            long readAt = document.has("readAt") ? document.get("readAt").getAsLong() : 0L;
            long now = clock.now();
            if (readAt <= 0L || now - readAt > DISK_TTL_MS) {
                return;
            }
            String nebula = string(document, "nebulaUuid").toLowerCase(Locale.ROOT);
            if (!nebula.isEmpty()) {
                links.put(minecraft, new Link(nebula, readAt));
            }
            JsonElement entry = document.get("player");
            if (entry != null && entry.isJsonObject()) {
                PlayerCosmetics cosmetics = PlayerCosmetics.parse(entry.getAsJsonObject());
                if (cosmetics != null) {
                    entries.put(minecraft, new Entry(cosmetics, readAt));
                }
            }
        } catch (Exception error) {
            // A file this build cannot read is not worth a failure: the player
            // is asked for again, and the log says which file it was.
            Log.warn("[nebula] cosmetics: {} could not be read: {}",
                    file.getAbsolutePath(), error.toString());
        }
    }

    /** Remembers the link of one player, in memory and on disk. */
    public synchronized void rememberLink(String minecraft, String nebula) {
        if (minecraft == null || minecraft.isEmpty() || nebula == null || nebula.isEmpty()) {
            return;
        }
        long now = clock.now();
        String uuid = nebula.toLowerCase(Locale.ROOT);
        links.put(minecraft, new Link(uuid, now));
        write(minecraft, now, uuid, entries.get(minecraft));
    }

    /** Remembers one answer, in memory and on disk. */
    public synchronized void remember(String minecraft, PlayerCosmetics cosmetics) {
        if (minecraft == null || minecraft.isEmpty() || cosmetics == null) {
            return;
        }
        long now = clock.now();
        Entry entry = new Entry(cosmetics, now);
        entries.put(minecraft, entry);
        links.put(minecraft, new Link(cosmetics.nebulaUuid(), now));
        write(minecraft, now, cosmetics.nebulaUuid(), entry);
    }

    /**
     * Remembers one answer for this run only.
     *
     * <p>It is the profile the launcher named: the game asks for it every
     * round, so a copy on this disk could only be a stale skin after a change
     * in the Dashboard. It is therefore never written, and a restart asks the
     * service again before it draws anything.</p>
     */
    public synchronized void rememberOnly(String minecraft, PlayerCosmetics cosmetics) {
        if (minecraft == null || minecraft.isEmpty() || cosmetics == null) {
            return;
        }
        entries.put(minecraft, new Entry(cosmetics, clock.now()));
    }

    /** The bytes of one image, or null when this disk does not hold it. */
    public byte[] readTexture(String sha256) {
        File file = textureFile(sha256);
        if (file == null || !file.isFile()) {
            return null;
        }
        try {
            return Files.readAllBytes(file.toPath());
        } catch (IOException error) {
            return null;
        }
    }

    /** Keeps one image by its digest, and prunes the folder afterwards. */
    public void writeTexture(String sha256, byte[] bytes) {
        File file = textureFile(sha256);
        if (file == null || bytes == null || bytes.length == 0) {
            return;
        }
        try {
            writeAtomically(file, bytes);
            pruneTextures();
        } catch (IOException error) {
            Log.warn("[nebula] cosmetics: {} could not be written: {}",
                    file.getAbsolutePath(), error.toString());
        }
    }

    /**
     * Removes one image this disk holds, for a file that is not the image it
     * was named as: a damaged or substituted file is dropped rather than read
     * again on the next launch.
     */
    public void removeTexture(String sha256) {
        File file = textureFile(sha256);
        if (file != null && file.isFile() && !file.delete()) {
            Log.warn("[nebula] cosmetics: {} could not be removed", file.getAbsolutePath());
        }
    }

    /**
     * Forgets entries that aged out of their own window.
     *
     * <p>The manager calls this once a tick. A player who left the world is
     * still forgotten by the applier, but the cache itself was the one map
     * that never let go: an evening on a busy server kept one entry per
     * player ever seen for the life of the game. Only the age is used here,
     * not the list of players in this tick: the worker can learn a link for
     * a player who has not been applied yet, and removing by that list would
     * drop the link before its answer arrives.</p>
     */
    public synchronized void retain() {
        long now = clock.now();
        Iterator<Map.Entry<String, Entry>> answers = entries.entrySet().iterator();
        while (answers.hasNext()) {
            if (now - answers.next().getValue().readAt > MEMORY_TTL_MS) {
                answers.remove();
            }
        }
        Iterator<Map.Entry<String, Link>> remembered = links.entrySet().iterator();
        while (remembered.hasNext()) {
            if (now - remembered.next().getValue().readAt > DISK_TTL_MS) {
                remembered.remove();
            }
        }
    }

    /** Keeps the folder of images to a few hundred files, oldest deleted first. */
    public void pruneTextures() {
        File[] files = texturesDirectory.listFiles();
        if (files == null || files.length <= MAX_TEXTURES) {
            return;
        }
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                long a = left.lastModified();
                long b = right.lastModified();
                return a < b ? -1 : (a > b ? 1 : 0);
            }
        });
        int remove = files.length - MAX_TEXTURES;
        for (int index = 0; index < remove; index++) {
            File file = files[index];
            if (file.isFile() && !file.delete()) {
                Log.warn("[nebula] cosmetics: {} could not be removed", file.getAbsolutePath());
            }
        }
    }

    private File textureFile(String sha256) {
        if (sha256 == null || sha256.length() != 64) {
            return null;
        }
        for (int index = 0; index < sha256.length(); index++) {
            char character = sha256.charAt(index);
            boolean hex = (character >= '0' && character <= '9')
                    || (character >= 'a' && character <= 'f');
            if (!hex) {
                return null;
            }
        }
        return new File(texturesDirectory, sha256 + ".png");
    }

    private File fileOf(String minecraft) {
        return new File(playersDirectory, minecraft.toLowerCase(Locale.ROOT) + ".json");
    }

    private void write(String minecraft, long readAt, String nebula, Entry entry) {
        JsonObject document = new JsonObject();
        document.addProperty("schema", Integer.valueOf(SCHEMA));
        document.addProperty("readAt", Long.valueOf(readAt));
        document.addProperty("nebulaUuid", nebula);
        // An answer that has already aged out is not written beside a fresh
        // link. The document carries one readAt for both, and the next launch
        // trusts it: keeping a stale answer here would hand it a new lifetime
        // and serve a skin or a cape that expired half an hour ago as fresh.
        if (entry != null && readAt - entry.readAt <= MEMORY_TTL_MS) {
            document.add("player", entry.player.toJson());
        }
        try {
            writeAtomically(fileOf(minecraft), document.toString().getBytes(UTF8));
        } catch (IOException error) {
            Log.warn("[nebula] cosmetics: {} could not be written: {}",
                    fileOf(minecraft).getAbsolutePath(), error.toString());
        }
    }

    private static void writeAtomically(File file, byte[] bytes) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("cannot create " + parent);
        }
        File temporary = new File(file.getAbsolutePath() + ".tmp");
        Files.write(temporary.toPath(), bytes);
        try {
            Files.move(temporary.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException notAtomic) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String string(JsonObject document, String name) {
        JsonElement element = document.get(name);
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        return element.getAsString().trim();
    }

    /** One player's answer with the time it was read. */
    private static final class Entry {

        private final PlayerCosmetics player;
        private final long readAt;

        private Entry(PlayerCosmetics player, long readAt) {
            this.player = player;
            this.readAt = readAt;
        }
    }

    /** One link with the time it was read. */
    private static final class Link {

        private final String nebulaUuid;
        private final long readAt;

        private Link(String nebulaUuid, long readAt) {
            this.nebulaUuid = nebulaUuid;
            this.readAt = readAt;
        }
    }

    /** The time this cache reads, so a check can advance it without sleeping. */
    interface Clock {
        long now();
    }
}
