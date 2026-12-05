package com.nebula.client.cosmetics;

import com.nebula.client.core.Log;
import com.nebula.client.net.Network;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * The game's cosmetics: who is a Nebula user, what they show, and what the game
 * draws for them.
 *
 * <p>One tick does four things, all on the game thread and all cheap:</p>
 *
 * <ol>
 *   <li>the launcher's file is re-read when it changed, and an image that
 *       arrived is registered as a texture;</li>
 *   <li>the players in the world are remembered, and a player who left is
 *       forgotten;</li>
 *   <li>what is known is asked of the game, and an image that is missing is
 *       asked for once;</li>
 *   <li>when something is still unknown and the last round is a minute old, one
 *       round is handed to the worker.</li>
 * </ol>
 *
 * <p>Nothing here waits on the network. The requests and the images are the
 * worker's ({@link CosmeticsWorker}), the round paces itself by the API's own
 * rule — a batch a minute per address (§5 of the contract) — and a service that
 * is down is a line in the log and a game that draws its own skins: a server
 * join is the game's own connection and this mod never delays it.</p>
 *
 * <p>Identities are never joined by name. A player is looked up by the
 * Minecraft UUID the game already knows (§2.4), and this mod asks the API which
 * Nebula UUID that is; a display name is data, never a key. The local player is
 * the one exception, and it is not one: the launcher proved that link and wrote
 * it down, so the game reads it instead of asking.</p>
 *
 * <p>A launch is one of two kinds, and neither is made from the other: a Nebula
 * Account's skin is the catalogue's, while a Microsoft profile's is Mojang's own
 * — the two addresses the answer carries, or the two the launcher recorded when
 * its owner signed in. No Nebula Account is made for a Microsoft player, and no
 * skin is ever guessed from a name.</p>
 */
public final class CosmeticsManager implements ImageSource {

    /** One resolve round a minute, which is the batch's own rule (§5). */
    private static final long RESOLVE_SPACING_MS = 61_000L;

    /** A round that failed is asked again after this, unless the answer named a wait. */
    private static final long FAILURE_SPACING_MS = 30_000L;

    /** How many images one tick asks for, so a tab list is not a burst. */
    private static final int MAX_TEXTURES_PER_TICK = 4;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final NebulaSettings settings;
    private final CosmeticsCache cache;
    private final CosmeticsWorker worker = new CosmeticsWorker();
    private final CosmeticsTextures textures;
    private final SkinApplier applier = new SkinApplier();

    private final Map<UUID, Applied> applied = new HashMap<UUID, Applied>();

    private volatile List<UUID> wanted = new ArrayList<UUID>();
    private volatile String selfMinecraft = "";
    private volatile String selfNebula = "";
    /** The Minecraft profile the launcher named, or an empty string. */
    private volatile String selfNick = "";
    /** When the profile's answer last arrived, so it is asked again a minute later. */
    private volatile long selfFetchedAt;
    private volatile long nextResolveAt;
    private volatile CosmeticsApi api;

    public CosmeticsManager() {
        File gameDirectory = mc.mcDataDir;
        this.settings = new NebulaSettings(gameDirectory);
        this.cache = new CosmeticsCache(new File(new File(new File(gameDirectory, "config"), "nebula"),
                "cosmetics"));
        this.textures = new CosmeticsTextures(cache, worker, this);
    }

    @Override
    public byte[] image(String key, String url, boolean verified) throws CosmeticsException {
        return api().image(key, url, verified);
    }

    /** The API at the address the launcher named, rebuilt when that address changes. */
    CosmeticsApi api() {
        String base = settings.apiBase();
        CosmeticsApi current = api;
        if (current == null || !current.base().equals(base)) {
            current = new CosmeticsApi(base);
            api = current;
        }
        return current;
    }

    /** The Nebula account the launcher named, or an empty string. */
    public String nebulaUuid() {
        return settings.nebulaUuid();
    }

    /**
     * Hands the launcher's network choice to the one network layer.
     *
     * <p>It runs every tick because the file is re-read every tick: a mode
     * changed in the launcher takes effect at the next one, without a restart,
     * and a mode this build cannot read refuses the network instead of being
     * quietly replaced by a direct route.</p>
     */
    private void applyNetwork() {
        String problem = settings.networkProblem();
        if (!problem.isEmpty()) {
            Network.refuse(problem);
            return;
        }
        Network.configure(settings.netMode(), settings.socks5());
    }

    /**
     * One client tick: draw what is known, and ask for what is missing.
     *
     * <p>The product is free: no ticket is checked here, so a launch never
     * waits for one, and nothing a player's own session proves stands between
     * the game and a skin.</p>
     */
    public void tick() {
        textures.poll();
        settings.reload();
        applyNetwork();
        if (!settings.isConfigured() || mc.theWorld == null) {
            restoreAll();
            // Nothing is applied any more, so the textures are released once
            // they are old enough: a world that was left frees its memory.
            retainTextures();
            return;
        }
        List<AbstractClientPlayer> players = players();
        remember(players);
        apply(players);
        retainTextures();
        resolve();
    }

    /**
     * The players in the world, at most one batch of them, and the local
     * player. The list is the game's own and it is read defensively: it is the
     * main thread's copy of what the server sent, and a player who left
     * between two reads is simply not seen.
     *
     * <p>The local player is in that list in a joined world, and it is added
     * here for the one case it is not: the tab list is the server's, and the
     * client's own skin must not depend on it. It is added by UUID, so it is
     * never asked for twice.</p>
     */
    private List<AbstractClientPlayer> players() {
        List<AbstractClientPlayer> players = new ArrayList<AbstractClientPlayer>();
        if (mc.theWorld == null) {
            return players;
        }
        try {
            List<EntityPlayer> entities = mc.theWorld.playerEntities;
            for (EntityPlayer entity : entities) {
                if (entity instanceof AbstractClientPlayer) {
                    players.add((AbstractClientPlayer) entity);
                    if (players.size() >= CosmeticsApi.MAX_UUIDS) {
                        break;
                    }
                }
            }
        } catch (RuntimeException changed) {
            // The list changed while it was read: what was read is enough for
            // one tick, and the next tick reads it again.
            Log.warn("[nebula] cosmetics: the player list changed while it was read");
        }
        EntityPlayer self = mc.thePlayer;
        if (self instanceof AbstractClientPlayer && players.size() < CosmeticsApi.MAX_UUIDS) {
            UUID id = self.getUniqueID();
            boolean present = false;
            for (AbstractClientPlayer player : players) {
                if (id.equals(player.getUniqueID())) {
                    present = true;
                    break;
                }
            }
            if (!present) {
                players.add((AbstractClientPlayer) self);
            }
        }
        return players;
    }

    /** Remembers the players of this tick, and forgets the ones who left. */
    private void remember(List<AbstractClientPlayer> players) {
        List<UUID> current = new ArrayList<UUID>(players.size());
        Map<UUID, Object> now = new HashMap<UUID, Object>();
        for (AbstractClientPlayer player : players) {
            UUID id = player.getUniqueID();
            current.add(id);
            now.put(id, player);
        }
        wanted = current;

        // The cache is the one map that outlives a player leaving the world:
        // without this, an evening on a busy server keeps every player ever
        // seen in memory. Entries are dropped by age, never by the players
        // in this tick: the worker may have just learned a link for a player
        // the game has not applied yet.
        cache.retain();

        // A player who left the world, and a player object the game made again
        // for the same identity, are both forgotten: what was applied belongs
        // to the object that is gone, and a new object starts from the game's
        // own values rather than from another world's.
        Map<UUID, Object> recorded = new HashMap<UUID, Object>(applied.size());
        for (Map.Entry<UUID, Applied> entry : applied.entrySet()) {
            recorded.put(entry.getKey(), entry.getValue().player);
        }
        for (UUID id : Retention.stale(recorded, now)) {
            applied.remove(id);
            applier.forget(id);
        }

        String self = mc.thePlayer == null ? "" : mc.thePlayer.getUniqueID().toString();
        if (!self.equals(selfMinecraft)) {
            selfMinecraft = self;
            if (!self.isEmpty()) {
                Log.info("[nebula] cosmetics: the local player is {}", self);
            }
        }
        selfNebula = settings.nebulaUuid();
        selfNick = settings.minecraftNick();
    }

    /** Asks the game to draw what is known, and asks for the images of what is not. */
    private void apply(List<AbstractClientPlayer> players) {
        int requested = 0;
        for (AbstractClientPlayer player : players) {
            UUID id = player.getUniqueID();
            PlayerCosmetics data = cache.player(id.toString());
            if (data == null) {
                continue;
            }
            if (!data.showsCosmetics()) {
                // An answer with nothing for this player: the game's own skin
                // comes back if this mod replaced it.
                restore(player);
                continue;
            }
            PlayerCosmetics.Image skinImage = data.shownSkin();
            PlayerCosmetics.Image capeImage = data.shownCape();
            ResourceLocation skin = null;
            ResourceLocation cape = null;
            if (skinImage != null) {
                skin = textures.location(skinImage.key());
                if (skin == null && requested < MAX_TEXTURES_PER_TICK) {
                    textures.request(skinImage.key(), skinImage.url(), false, skinImage.verified());
                    requested++;
                }
            }
            if (capeImage != null) {
                cape = textures.location(capeImage.key());
                if (cape == null && requested < MAX_TEXTURES_PER_TICK) {
                    textures.request(capeImage.key(), capeImage.url(), true, capeImage.verified());
                    requested++;
                }
            }
            if (skin == null && cape == null) {
                continue;
            }
            String model = skinImage == null ? null : (skinImage.slim() ? "slim" : "default");
            if (!applier.apply(player, skin, cape, model)) {
                continue;
            }
            // What this player shows now is what the textures are kept for: a
            // digest the game is still drawing is never released, and a new
            // player object replaces the record of the one that is gone.
            String skinSha = skin != null && skinImage != null ? skinImage.key() : null;
            String capeSha = cape != null && capeImage != null ? capeImage.key() : null;
            Applied entry = applied.get(id);
            if (entry == null || entry.player != player || !entry.version.equals(data.version())
                    || !same(entry.skinSha, skinSha) || !same(entry.capeSha, capeSha)) {
                applied.put(id, new Applied(player, data.version(), skinSha, capeSha));
                Log.info("[nebula] cosmetics: drawing {} for {} (model: {})",
                        skinSha != null && capeSha != null ? "a skin and a cape"
                                : (skinSha != null ? "a skin" : "a cape"),
                        id,
                        model == null ? "the game's own" : model);
            }
        }
    }

    /** Keeps the textures the applied players show, and lets the rest age out. */
    private void retainTextures() {
        Set<String> inUse = new HashSet<String>();
        for (Applied entry : applied.values()) {
            if (entry.player == null) {
                continue;
            }
            if (entry.skinSha != null) {
                inUse.add(entry.skinSha);
            }
            if (entry.capeSha != null) {
                inUse.add(entry.capeSha);
            }
        }
        textures.retain(inUse);
    }

    private static boolean same(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    /** Hands one round to the worker when something is unknown and a minute has passed. */
    private void resolve() {
        if (worker.busy()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextResolveAt) {
            return;
        }
        List<UUID> missing = new ArrayList<UUID>();
        for (UUID id : wanted) {
            if (cache.player(id.toString()) == null) {
                missing.add(id);
            }
        }
        // The profile the launcher named is asked again every round. A copy
        // held for longer — on this disk, or in this map — is exactly the
        // stale skin a change in the Dashboard must not leave on a player.
        boolean refresh = !selfNick.isEmpty() && !selfMinecraft.isEmpty()
                && now - selfFetchedAt >= RESOLVE_SPACING_MS;
        if (missing.isEmpty() && !refresh) {
            return;
        }
        nextResolveAt = now + RESOLVE_SPACING_MS;
        final List<UUID> round = missing;
        final String self = selfMinecraft;
        final String nebula = selfNebula;
        final String nick = selfNick;
        final String type = settings.accountType();
        final String officialSkin = settings.officialSkin();
        final String officialCape = settings.officialCape();
        final boolean refetch = refresh;
        worker.submit(new Runnable() {
            @Override
            public void run() {
                resolveRound(round, self, nebula, nick, type, officialSkin, officialCape, refetch);
            }
        });
    }

    /**
     * One round, on the worker: the disk first, then the profile the launcher
     * named, then the lookup, then the cosmetics. Nothing here touches the
     * game.
     */
    private void resolveRound(List<UUID> players, String selfMinecraftUuid, String selfNebulaUuid,
            String selfNick, String accountType, String officialSkin, String officialCape,
            boolean refresh) {
        try {
            for (UUID id : players) {
                cache.load(id.toString());
            }

            // The launcher proved the link of this player and wrote it down,
            // so the game uses it instead of asking the API for it. It is
            // written before the profile's answer, so the answer itself is
            // never part of the document: a copy there could only be a stale
            // skin after a change in the Dashboard.
            if (!selfMinecraftUuid.isEmpty() && !selfNebulaUuid.isEmpty()
                    && cache.link(selfMinecraftUuid) == null) {
                cache.rememberLink(selfMinecraftUuid, selfNebulaUuid);
            }

            // The profile the player chose: its own route, its own Minecraft
            // name, and the account type the launcher proved for this launch.
            // An answer is never written to this disk, and a Microsoft profile
            // is drawn from the answer's own two official addresses, so a skin
            // changed on Mojang's site is the one drawn at the next round.
            if (refresh && !selfNick.isEmpty() && !selfMinecraftUuid.isEmpty()) {
                PlayerCosmetics local = api().localPlayer(selfNick, selfNebulaUuid, accountType,
                        officialSkin, officialCape);
                cache.rememberOnly(selfMinecraftUuid, local);
                selfFetchedAt = System.currentTimeMillis();
            }

            List<UUID> unlinked = new ArrayList<UUID>();
            for (UUID id : players) {
                if (cache.link(id.toString()) == null) {
                    unlinked.add(id);
                }
            }
            if (!unlinked.isEmpty()) {
                Map<UUID, String> links = api().lookup(unlinked);
                for (Map.Entry<UUID, String> entry : links.entrySet()) {
                    cache.rememberLink(entry.getKey().toString(), entry.getValue());
                }
            }

            Map<String, UUID> owner = new HashMap<String, UUID>();
            List<String> needed = new ArrayList<String>();
            for (UUID id : players) {
                String key = id.toString();
                String nebula = cache.link(key);
                if (nebula == null || cache.player(key) != null) {
                    continue;
                }
                owner.put(nebula, id);
                needed.add(nebula);
            }
            if (!needed.isEmpty()) {
                Map<String, PlayerCosmetics> answer = api().cosmetics(needed);
                for (String nebula : needed) {
                    UUID id = owner.get(nebula);
                    if (id == null) {
                        continue;
                    }
                    PlayerCosmetics cosmetics = answer.get(nebula);
                    if (cosmetics == null) {
                        // The batch did not name this UUID: the link is not
                        // one this service knows, so nothing is shown for it,
                        // and that answer is kept rather than asked again.
                        cosmetics = PlayerCosmetics.none(nebula);
                    }
                    cache.remember(id.toString(), cosmetics);
                }
            }
            nextResolveAt = System.currentTimeMillis() + RESOLVE_SPACING_MS;
        } catch (CosmeticsException error) {
            long wait = error.retryAfterMs() > 0L ? error.retryAfterMs() : FAILURE_SPACING_MS;
            nextResolveAt = System.currentTimeMillis() + wait;
            Log.warn("[nebula] cosmetics: {} (the next attempt is in {} s)",
                    error.getMessage(), Long.valueOf(wait / 1000L));
        }
    }

    private void restore(AbstractClientPlayer player) {
        UUID id = player.getUniqueID();
        if (applied.remove(id) != null) {
            applier.restore(player);
        }
    }

    private void restoreAll() {
        if (applied.isEmpty()) {
            return;
        }
        List<Applied> entries = new ArrayList<Applied>(applied.values());
        applied.clear();
        for (Applied entry : entries) {
            applier.restore(entry.player);
        }
    }

    /** One player this mod replaced the game's skin for, and what the game draws. */
    private static final class Applied {

        private final AbstractClientPlayer player;
        private final String version;
        private final String skinSha;
        private final String capeSha;

        private Applied(AbstractClientPlayer player, String version, String skinSha,
                String capeSha) {
            this.player = player;
            this.version = version;
            this.skinSha = skinSha;
            this.capeSha = capeSha;
        }
    }
}
