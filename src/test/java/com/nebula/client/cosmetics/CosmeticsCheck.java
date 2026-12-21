package com.nebula.client.cosmetics;

import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

/**
 * What the build can check about the cosmetics package without the game.
 *
 * <p>Two things are checked, and neither needs a running client. The first is
 * the legacy skin conversion, which is plain {@link BufferedImage} work
 * ({@link LegacySkin}) and a wrong pixel would break visibly. The second is the
 * game's own classes: the fields and methods {@code SkinApplier} finds at
 * runtime are checked here against Minecraft 1.8.9's deobfuscated classes — by
 * what they are, not by name, because that is exactly how the applier finds
 * them.</p>
 *
 * <p>It reads class metadata only ({@code Class.forName(name, false, …)}): no
 * static initialiser runs, no game object is made, and no window is opened. A
 * class that is not on the classpath is a failure rather than a skip, so a
 * build whose classpath lost Minecraft cannot pretend the check passed.</p>
 *
 * <p>It is a main rather than a JUnit test because this project has no JUnit
 * harness and needs none for this: the build already compiles and runs Java.</p>
 */
public final class CosmeticsCheck {

    /** The game's classes, by the deobfuscated names this source compiles against. */
    private static final String INFO = "net.minecraft.client.network.NetworkPlayerInfo";
    private static final String PLAYER = "net.minecraft.client.entity.AbstractClientPlayer";
    private static final String IMAGE = "net.minecraft.util.ResourceLocation";
    private static final String PROFILE = "com.mojang.authlib.GameProfile";
    private static final String ENTITY_PLAYER = "net.minecraft.entity.player.EntityPlayer";

    private static final int FAILED = 1;

    private static int checks;

    private CosmeticsCheck() {
    }

    public static void main(String[] args) {
        checkTheBatchCapsAtTheContractSixtyFour();
        checkOnlyALegacySkinIsWidened();
        checkTheTopHalfIsKept();
        checkTheArmAndTheLegMoveToTheBottom();
        checkTheRestOfTheWidenedSkinIsEmpty();
        checkTheGameHasWhatTheApplierFinds();
        checkTheRetentionForgetsWhatTheGameReplaced();
        checkTheImageAddressIsThisAPIsOwnOrigin();
        checkTheDigestIsCheckedBeforeTheImageIsUsed();
        checkTheCacheEvictsStaleAnswers();
        checkTheManagerEvictsTheCache();
        checkTheWorkerReportsADroppedTask();
        checkTheTypeOfAnAnswerPicksItsCosmetics();
        checkTheTwoAccountTypesAreTwoDocuments();
        checkTheOfficialOriginIsATexture();
        System.out.println("nebula: " + checks + " cosmetics checks passed");
    }

    /**
     * An image is fetched from the API's own origin, and from Mojang's texture
     * host for an official skin: another domain, plain http, another port, a
     * lookalike, a user in the address and a path that is not one texture are
     * refused.
     */
    private static void checkTheOfficialOriginIsATexture() {
        final String hash = "1111111111111111111111111111111111111111111111111111111111111111";
        final String official = "https://textures.minecraft.net/texture/" + hash;
        equal("the Nebula origin is allowed", true,
                ImageOrigin.trusted(API_BASE,
                        API_BASE + "/v1/users/7c9e6679-7425-40de-944b-e07fc1f90ae7/skin.png"));
        equal("Mojang's texture host is allowed", true,
                ImageOrigin.trusted(API_BASE, official));
        equal("another domain is refused", false,
                ImageOrigin.trusted(API_BASE, "https://skins.example.test/texture/" + hash));
        equal("plain http on Mojang's host is refused", false,
                ImageOrigin.trusted(API_BASE, "http://textures.minecraft.net/texture/" + hash));
        equal("another port on Mojang's host is refused", false,
                ImageOrigin.trusted(API_BASE,
                        "https://textures.minecraft.net:8443/texture/" + hash));
        equal("a lookalike domain is refused", false,
                ImageOrigin.trusted(API_BASE,
                        "https://textures.minecraft.net.example.test/texture/" + hash));
        equal("a lookalike host is refused", false,
                ImageOrigin.trusted(API_BASE,
                        "https://textures.minecraft.net.example/texture/" + hash));
        equal("an official path that is not a texture is refused", false,
                ImageOrigin.trusted(API_BASE, "https://textures.minecraft.net/other/" + hash));
        equal("a texture without a hash is refused", false,
                ImageOrigin.trusted(API_BASE, "https://textures.minecraft.net/texture/"));
        equal("a texture with two segments is refused", false,
                ImageOrigin.trusted(API_BASE, "https://textures.minecraft.net/texture/aa/bb"));
        equal("a user in an official address is refused", false,
                ImageOrigin.trusted(API_BASE, "https://user@textures.minecraft.net/texture/" + hash));
    }

    /**
     * The type of an answer picks the cosmetics, one player at a time: a Nebula
     * Account is drawn with the catalog's skin, a Microsoft account with
     * Mojang's own, and the two answers are two players even under one name.
     */
    private static void checkTheTypeOfAnAnswerPicksItsCosmetics() {
        com.google.gson.JsonObject nebula = new com.google.gson.JsonObject();
        nebula.addProperty("nebulaUuid", NEBULA_UUID);
        nebula.addProperty("accountType", "nebula");
        nebula.addProperty("name", "Notch");
        com.google.gson.JsonObject skin = new com.google.gson.JsonObject();
        skin.addProperty("url", API_BASE + "/v1/users/" + NEBULA_UUID + "/skin.png");
        skin.addProperty("sha256", DIGEST_A);
        skin.addProperty("width", 64);
        skin.addProperty("height", 64);
        skin.addProperty("model", "slim");
        nebula.add("skin", skin);

        PlayerCosmetics catalog = PlayerCosmetics.parse(nebula);
        equal("a Nebula answer is read", true, catalog != null);
        if (catalog == null) {
            return;
        }
        equal("a Nebula answer is a Nebula Account", "nebula", catalog.accountType());
        equal("a Nebula account shows the catalog's skin",
                API_BASE + "/v1/users/" + NEBULA_UUID + "/skin.png",
                catalog.shownSkin() == null ? "" : catalog.shownSkin().url());

        com.google.gson.JsonObject microsoft = new com.google.gson.JsonObject();
        microsoft.addProperty("nebulaUuid", NEBULA_UUID);
        microsoft.addProperty("accountType", "microsoft");
        microsoft.addProperty("name", "Notch");
        microsoft.addProperty("officialSkin", OFFICIAL_SKIN);
        microsoft.addProperty("officialCape", OFFICIAL_CAPE);

        PlayerCosmetics official = PlayerCosmetics.parse(microsoft);
        equal("a Microsoft answer is read", true, official != null);
        if (official == null) {
            return;
        }
        equal("a Microsoft answer is a Microsoft account", "microsoft", official.accountType());
        equal("a Microsoft account shows Mojang's skin", OFFICIAL_SKIN,
                official.shownSkin() == null ? "" : official.shownSkin().url());
        equal("a Microsoft account shows Mojang's cape", OFFICIAL_CAPE,
                official.shownCape() == null ? "" : official.shownCape().url());
        equal("the catalog's skin is not drawn for a Microsoft account", true,
                official.skin() == null && official.cape() == null);
        equal("one name, two players, two types", true,
                catalog.nebulaUuid().equals(official.nebulaUuid()) && catalog.isNebula()
                        && official.isMicrosoft());
    }

    /**
     * The launcher writes one document for a Nebula Account and another for a
     * Microsoft one, and this build reads both. A Nebula document is named by
     * its Nebula UUID and a Microsoft one by the Minecraft profile UUID, and
     * neither is read as the other: a document without the identity of its own
     * type turns the catalogue off rather than guessing one from a name.
     */
    private static void checkTheTwoAccountTypesAreTwoDocuments() {
        java.io.File folder = new java.io.File(System.getProperty("java.io.tmpdir"),
                "nebula-settings-check-" + System.nanoTime());
        java.io.File file = new java.io.File(new java.io.File(folder, ".nebula"), "nebula.json");
        if (!file.getParentFile().mkdirs() && !file.getParentFile().isDirectory()) {
            fail("the check's folder cannot be made: " + folder);
        }
        NebulaSettings settings = new NebulaSettings(folder);
        equal("no document is no profile", false, settings.isConfigured());

        write(file, "{\"schema\":2,\"nebulaUuid\":\"" + NEBULA_UUID
                + "\",\"minecraftNick\":\"Notch\",\"accountType\":\"nebula\"}");
        settings.reload();
        equal("a Nebula document is configured", true, settings.isConfigured());
        equal("a Nebula document is a Nebula Account", false, settings.isMicrosoft());
        equal("a Nebula document names its Nebula UUID", NEBULA_UUID, settings.nebulaUuid());
        equal("a Nebula document names its profile", "Notch", settings.minecraftNick());

        write(file, "{\"schema\":2,\"minecraftNick\":\"Notch\",\"accountType\":\"microsoft\","
                + "\"minecraftUuid\":\"" + MINECRAFT_UUID + "\",\"officialSkin\":\""
                + OFFICIAL_SKIN + "\",\"officialCape\":\"" + OFFICIAL_CAPE + "\"}");
        settings.reload();
        equal("a Microsoft document is configured", true, settings.isConfigured());
        equal("a Microsoft document is a Microsoft account", true, settings.isMicrosoft());
        equal("a Microsoft document makes no Nebula Account", "", settings.nebulaUuid());
        equal("a Microsoft document names its profile", MINECRAFT_UUID,
                settings.minecraftUuid());
        equal("a Microsoft document names its official skin", OFFICIAL_SKIN,
                settings.officialSkin());
        equal("a Microsoft document names its official cape", OFFICIAL_CAPE,
                settings.officialCape());

        // Neither identity stands in for the other: a Microsoft document with
        // no profile UUID is not a launch this build can draw, and a name is
        // not a UUID — while a Nebula document with a Minecraft UUID only is
        // no Nebula Account.
        write(file, "{\"schema\":2,\"minecraftNick\":\"Notch\",\"accountType\":\"microsoft\"}");
        settings.reload();
        equal("a Microsoft document without a UUID", false, settings.isConfigured());
        write(file, "{\"schema\":2,\"accountType\":\"nebula\",\"minecraftUuid\":\""
                + MINECRAFT_UUID + "\"}");
        settings.reload();
        equal("a Nebula document without a Nebula UUID", false, settings.isConfigured());

        // The document is the launcher's: one removed while the game runs is a
        // game that draws its own skin again.
        if (!file.delete()) {
            fail("the check's document cannot be removed");
        }
        settings.reload();
        equal("a removed document turns the catalogue off", false, settings.isConfigured());
    }

    /** How many documents this check wrote, so each one has a timestamp of its own. */
    private static int written;

    /**
     * One document of the launcher's, written where the mod reads it. The file
     * is re-read when its timestamp changes, so each one written here carries
     * a timestamp no earlier document had.
     */
    private static void write(java.io.File file, String text) {
        try {
            java.nio.file.Files.write(file.toPath(),
                    text.getBytes(Charset.forName("UTF-8")));
            written++;
            if (!file.setLastModified(1_000_000_000_000L + written * 1_000L)) {
                fail("the document's timestamp cannot be set: " + file);
            }
        } catch (java.io.IOException error) {
            fail("the document cannot be written: " + error);
        }
    }

    private static final String NEBULA_UUID = "7c9e6679-7425-40de-944b-e07fc1f90ae7";
    /** The Minecraft profile UUID of the same name, which is a separate identity. */
    private static final String MINECRAFT_UUID = "069a79f4-44e9-4726-a5be-fca90e38aaf5";
    private static final String DIGEST_A =
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String OFFICIAL_SKIN =
            "https://textures.minecraft.net/texture/1111111111111111111111111111111111111111111111"
                    + "1111111111111111";
    private static final String OFFICIAL_CAPE =
            "https://textures.minecraft.net/texture/2222222222222222222222222222222222222222222222"
                    + "2222222222222222";

    /**
     * An address in an answer is data, not a permission: an image is fetched
     * from the Nebula origin this build was made for, and from nowhere else.
     */
    private static final String API_BASE = "https://nebula.xyz.ci/api/skins";

    private static void checkTheImageAddressIsThisAPIsOwnOrigin() {
        String base = API_BASE;
        equal("the build's default API base", API_BASE, NebulaSettings.DEFAULT_API_BASE);
        equal("the API's own skin image", true, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci/api/skins/v1/users/7c9e6679/skin.png"));
        equal("the API's own cape image", true, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci/api/skins/v1/capes/3/image.png"));
        equal("the API's own image with a query", true, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci/api/skins/v1/capes/3/image.png?v=2"));
        // The default port of https is the base's own port, so an address that
        // names it is the same origin.
        equal("the default port named", true, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci:443/api/skins/v1/users/7c9e6679/skin.png"));

        equal("another host", false, ImageOrigin.trusted(base,
                "https://evil.example/api/skins/v1/users/7c9e6679/skin.png"));
        equal("a host that merely ends the same", false, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci.evil.example/api/skins/skin.png"));
        // The distribution host serves the releases, and no cosmetics read is
        // on it: an answer that named it is refused like any other origin.
        equal("the distribution host", false, ImageOrigin.trusted(base,
                "https://installer.nebula.xyz.ci:39079/api/skins/v1/users/7c9e6679/skin.png"));
        equal("the distribution host on 443", false, ImageOrigin.trusted(base,
                "https://installer.nebula.xyz.ci/api/skins/v1/users/7c9e6679/skin.png"));
        equal("plain http", false, ImageOrigin.trusted(base,
                "http://nebula.xyz.ci/api/skins/skin.png"));
        equal("another port", false, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci:8443/api/skins/skin.png"));
        equal("a path outside the API", false, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci/other/skin.png"));
        equal("a path that only shares the prefix's letters", false, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci/api/skinsX/skin.png"));
        // A dot segment starts with the prefix and still leaves it: the raw
        // path of "/api/skins/../admin" begins with "/api/skins/".
        equal("a path that walks out of the API's prefix", false, ImageOrigin.trusted(base,
                base + "/../admin"));
        equal("an encoded path that walks out of the prefix", false, ImageOrigin.trusted(base,
                base + "/%2e%2e/admin"));
        equal("an upper-case encoded dot", false, ImageOrigin.trusted(base,
                base + "/%2E%2E/admin"));
        // An encoded separator is decoded by the server before it routes, so a
        // dot segment with "%2f" or "%5c" in it leaves the prefix even though
        // no segment of the raw path equals "..".
        equal("an encoded slash after a dot segment", false, ImageOrigin.trusted(base,
                base + "/..%2fadmin"));
        equal("an encoded upper-case slash after a dot segment", false, ImageOrigin.trusted(base,
                base + "/%2e%2e%2Fadmin"));
        equal("an encoded backslash after a dot segment", false, ImageOrigin.trusted(base,
                base + "/..%5cadmin"));
        equal("a single dot segment", false, ImageOrigin.trusted(base,
                base + "/./x"));
        equal("a plain path under the prefix", true, ImageOrigin.trusted(base,
                base + "/v1/users/7c9e6679/skin.png"));
        equal("a user in the address", false, ImageOrigin.trusted(base,
                "https://user@nebula.xyz.ci/api/skins/skin.png"));
        equal("a fragment", false, ImageOrigin.trusted(base,
                "https://nebula.xyz.ci/api/skins/skin.png#x"));
        equal("no address", false, ImageOrigin.trusted(base, ""));
        equal("no base", false, ImageOrigin.trusted("", base + "/v1/users/x/skin.png"));
        equal("no base with an address", false, ImageOrigin.trusted("", base));
    }

    /**
     * A full queue drops a task, and the caller is told. A dropped image request
     * that was reported as queued would leave its digest marked "on its way"
     * for the rest of the session, so that image would never be fetched.
     */
    private static void checkTheWorkerReportsADroppedTask() {
        CosmeticsWorker worker = new CosmeticsWorker();
        final CountDownLatch release = new CountDownLatch(1);
        int accepted = 0;
        for (int index = 0; index < 400; index++) {
            if (worker.submit(new Runnable() {
                @Override
                public void run() {
                    try {
                        release.await();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                }
            })) {
                accepted++;
            }
        }
        equal("a full queue drops a task", true, accepted < 400);
        equal("a queue that is not full accepts a task", true, accepted > 0);
        release.countDown();
    }

    /**
     * A cache that only grows is a leak on a long-lived server. Age-based
     * eviction is checked with an injected clock so no test waits for a day.
     */
    private static void checkTheCacheEvictsStaleAnswers() {
        final long[] now = {1_000_000L};
        CosmeticsCache.Clock clock = new CosmeticsCache.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        };
        CosmeticsCache cache = new CosmeticsCache(new java.io.File(System.getProperty("java.io.tmpdir"),
                "nebula-cache-check-" + System.nanoTime()), clock);
        String player = "7c9e6679-7425-40de-944b-e07fc1f90ae7";
        String other = "2f8c3db0-3c9e-4fb0-8b67-2e4f3d47a9c1";
        String nebula = "3c4e5f60-7a8b-49cd-9012-3456789abcde";

        cache.rememberLink(player, nebula);
        cache.remember(other, PlayerCosmetics.none("4d5f6a71-8b9c-4ade-a123-456789abcdef"));
        equal("a fresh link is held", true, cache.link(player) != null);
        equal("a fresh answer is held", true, cache.player(other) != null);

        // The public getters hide an expired entry by design, so the maps
        // themselves are read here: that is what retain() must empty.
        try {
            Field links = CosmeticsCache.class.getDeclaredField("links");
            Field entries = CosmeticsCache.class.getDeclaredField("entries");
            links.setAccessible(true);
            entries.setAccessible(true);
            Map<?, ?> linkMap = (Map<?, ?>) links.get(cache);
            Map<?, ?> entryMap = (Map<?, ?>) entries.get(cache);

            cache.retain();
            equal("fresh entries survive", true, linkMap.containsKey(player)
                    && entryMap.containsKey(other));

            // An hour later the answer is past its ten minutes, while a
            // refreshed link is still inside its day.
            now[0] += 60 * 60 * 1000L;
            cache.rememberLink(player, nebula);
            cache.retain();
            equal("an old answer is removed by retain()", true, !entryMap.containsKey(other));
            equal("a refreshed link is kept", true, linkMap.containsKey(player));

            now[0] += 25 * 60 * 60 * 1000L;
            cache.retain();
            equal("an old link is removed by retain()", true, !linkMap.containsKey(player));
        } catch (Exception error) {
            fail("the cache's maps could not be read: " + error);
        }
    }

    /**
     * The manager owns the tick, so a cache method nobody calls is dead code.
     * The source is read as text: the check runs without the game on the
     * classpath.
     */
    private static void checkTheManagerEvictsTheCache() {
        try {
            java.io.File source = new java.io.File("src/main/kotlin/com/nebula/client/cosmetics/"
                    + "CosmeticsManager.kt");
            String text = new String(java.nio.file.Files.readAllBytes(source.toPath()),
                    Charset.forName("UTF-8"));
            equal("the manager calls cache.retain()", true, text.contains("cache.retain()"));
        } catch (java.io.IOException error) {
            fail("CosmeticsManager.java could not be read: " + error);
        }
    }

    /**
     * A digest in an answer is not a promise: the file is hashed and compared
     * with it before a decoder, and therefore the game, sees the file.
     */
    private static void checkTheDigestIsCheckedBeforeTheImageIsUsed() {
        Charset utf8 = Charset.forName("UTF-8");
        byte[] bytes = "abc".getBytes(utf8);
        String digest = Digests.sha256(bytes);
        equal("the digest's length", 64, digest.length());
        equal("the digest of abc",
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                digest);
        equal("a matching file", true, Digests.matches(bytes, digest));
        equal("a matching file in upper case", true,
                Digests.matches(bytes, digest.toUpperCase(Locale.ROOT)));
        equal("another file", false, Digests.matches("abd".getBytes(utf8), digest));
        equal("no digest", false, Digests.matches(bytes, ""));
        equal("no bytes", false, Digests.matches(new byte[0], digest));
        equal("a truncated file", false, Digests.matches("ab".getBytes(utf8), digest));
    }

    /**
     * The cleanup the manager does every tick: a player who left the world is
     * forgotten, and so is one whose object the game made again for the same
     * identity — the record belongs to the object that is gone.
     */
    private static void checkTheRetentionForgetsWhatTheGameReplaced() {
        UUID left = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID replaced = UUID.fromString("00000000-0000-4000-8000-000000000002");
        UUID kept = UUID.fromString("00000000-0000-4000-8000-000000000003");
        Object oldObject = new Object();
        Object newObject = new Object();

        Map<UUID, Object> recorded = new HashMap<UUID, Object>();
        recorded.put(left, oldObject);
        recorded.put(replaced, oldObject);
        recorded.put(kept, newObject);

        Map<UUID, Object> now = new HashMap<UUID, Object>();
        now.put(replaced, newObject);
        now.put(kept, newObject);

        List<UUID> stale = Retention.stale(recorded, now);
        equal("the player who left", true, stale.contains(left));
        equal("the player the game made again", true, stale.contains(replaced));
        equal("the player who is still here", false, stale.contains(kept));
        equal("the number of forgotten players", 2, stale.size());
        equal("an empty record keeps nothing", 0, Retention.stale(
                new HashMap<UUID, Object>(), now).size());
    }

    /** §5 of the contract: one batch carries at most 64 UUIDs. */
    private static void checkTheBatchCapsAtTheContractSixtyFour() {
        equal("CosmeticsApi.MAX_UUIDS", 64, CosmeticsApi.MAX_UUIDS);
    }

    private static void checkOnlyALegacySkinIsWidened() {
        equal("needsWidening(64, 32)", true, LegacySkin.needsWidening(64, 32));
        equal("needsWidening(64, 64)", false, LegacySkin.needsWidening(64, 64));
        equal("needsWidening(32, 64)", false, LegacySkin.needsWidening(32, 64));
        equal("needsWidening(64, 48)", false, LegacySkin.needsWidening(64, 48));
    }

    private static void checkTheTopHalfIsKept() {
        BufferedImage legacy = legacySkin();
        BufferedImage modern = LegacySkin.widen(legacy);
        equal("the widened width", 64, modern.getWidth());
        equal("the widened height", 64, modern.getHeight());
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                if (modern.getRGB(x, y) != legacy.getRGB(x, y)) {
                    fail("the top half changed at " + x + "," + y);
                }
            }
        }
        checks++;
    }

    private static void checkTheArmAndTheLegMoveToTheBottom() {
        BufferedImage legacy = legacySkin();
        BufferedImage modern = LegacySkin.widen(legacy);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int leg = legacy.getRGB(x, 16 + y);
                if (modern.getRGB(16 + x, 48 + y) != leg) {
                    fail("the leg did not move to 16,48 at " + x + "," + y);
                }
                int arm = legacy.getRGB(40 + x, 16 + y);
                if (modern.getRGB(32 + x, 48 + y) != arm) {
                    fail("the arm did not move to 32,48 at " + x + "," + y);
                }
            }
        }
        checks++;
    }

    private static void checkTheRestOfTheWidenedSkinIsEmpty() {
        BufferedImage modern = LegacySkin.widen(legacySkin());
        // Only the region the old image did not have at all: below the top
        // half, beside the leg the copy left at 16,48, and past the arm.
        int[] empty = {0, 48, 48, 48, 0, 63, 63, 63, 63, 32};
        for (int index = 0; index < empty.length; index += 2) {
            int pixel = modern.getRGB(empty[index], empty[index + 1]);
            if (pixel != 0) {
                fail("the image is not empty at " + empty[index] + "," + empty[index + 1]);
            }
        }
        checks++;
    }

    /**
     * The fields and methods the applier finds at runtime, against the game's
     * own classes: two image fields and their getters, one model field and its
     * getter, the player's profile, the player's own tab-list field and getter,
     * and at least one of the two ways to make an entry.
     */
    private static void checkTheGameHasWhatTheApplierFinds() {
        Class<?> info = load(INFO);
        Class<?> player = load(PLAYER);

        int images = 0;
        int texts = 0;
        int profiles = 0;
        for (Field field : info.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (is(field.getType(), IMAGE)) {
                images++;
            } else if (field.getType() == String.class) {
                texts++;
            } else if (is(field.getType(), PROFILE)) {
                profiles++;
            }
        }
        atLeast(INFO + " image fields", 2, images);
        atLeast(INFO + " model fields", 1, texts);
        atLeast(INFO + " profile fields", 1, profiles);

        int imageGetters = 0;
        int textGetters = 0;
        int profileGetters = 0;
        for (Method method : info.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers())
                    || method.getParameterTypes().length != 0) {
                continue;
            }
            if (is(method.getReturnType(), IMAGE)) {
                imageGetters++;
            } else if (method.getReturnType() == String.class) {
                textGetters++;
            } else if (is(method.getReturnType(), PROFILE)) {
                profileGetters++;
            }
        }
        atLeast(INFO + " image getters", 2, imageGetters);
        atLeast(INFO + " model getter", 1, textGetters);
        atLeast(INFO + " profile getter", 1, profileGetters);

        boolean fromPlayer = false;
        boolean fromProfile = false;
        for (Constructor<?> constructor : info.getDeclaredConstructors()) {
            Class<?>[] parameters = constructor.getParameterTypes();
            if (parameters.length == 1 && is(parameters[0], ENTITY_PLAYER)) {
                fromPlayer = true;
            } else if (parameters.length == 1 && is(parameters[0], PROFILE)) {
                fromProfile = true;
            }
        }
        if (!fromPlayer && !fromProfile) {
            fail(INFO + " has neither constructor the applier tries");
        }
        checks++;

        int infoFields = 0;
        int infoGetters = 0;
        for (Class<?> type = player; type != null && type != Object.class;
                type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && is(field.getType(), INFO)) {
                    infoFields++;
                }
            }
            for (Method method : type.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers())
                        || method.getParameterTypes().length != 0
                        || !is(method.getReturnType(), INFO)) {
                    continue;
                }
                infoGetters++;
                if (!Modifier.isPublic(method.getModifiers())
                        && !Modifier.isProtected(method.getModifiers())) {
                    fail(PLAYER + "'s tab-list getter is neither public nor protected");
                }
            }
        }
        atLeast(PLAYER + " tab-list fields", 1, infoFields);
        atLeast(PLAYER + " tab-list getters", 1, infoGetters);
    }

    /** One 64×32 skin where every pixel is its own colour, so a copy is visible. */
    private static BufferedImage legacySkin() {
        BufferedImage legacy = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                legacy.setRGB(x, y, 0xFF000000 | (x << 8) | y);
            }
        }
        return legacy;
    }

    /**
     * One of the game's classes, read without initialising it. A class the
     * classpath does not have is a failure: a check that quietly skips itself
     * proves nothing.
     */
    private static Class<?> load(String name) {
        try {
            return Class.forName(name, false, CosmeticsCheck.class.getClassLoader());
        } catch (ClassNotFoundException missing) {
            fail("the game's class " + name + " is not on the check's classpath");
            return Object.class;
        }
    }

    private static boolean is(Class<?> type, String name) {
        return type != null && type.getName().equals(name);
    }

    private static void equal(String what, int want, int actual) {
        if (want != actual) {
            fail(what + " is " + actual + ", want " + want);
        }
        checks++;
    }

    private static void equal(String what, boolean want, boolean actual) {
        if (want != actual) {
            fail(what + " is " + actual + ", want " + want);
        }
        checks++;
    }

    private static void equal(String what, String want, String actual) {
        if (!want.equals(actual)) {
            fail(what + " is " + actual + ", want " + want);
        }
        checks++;
    }

    private static void atLeast(String what, int want, int actual) {
        if (actual < want) {
            fail(what + ": " + actual + ", want at least " + want);
        }
        checks++;
    }

    private static void fail(String message) {
        System.out.println("nebula: " + message);
        System.exit(FAILED);
    }
}
