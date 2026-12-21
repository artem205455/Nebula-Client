package com.nebula.client.cosmetics

import com.nebula.client.core.Log
import com.nebula.client.net.Network
import java.io.File
import java.util.ArrayList
import java.util.HashMap
import java.util.HashSet
import java.util.UUID
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.ResourceLocation

/**
 * The game's cosmetics: who is a Nebula user, what they show, and what the
 * game draws for them.
 *
 * One tick does four things, all on the game thread and all cheap:
 *
 * 1. the launcher's file is re-read when it changed, and an image that
 *    arrived is registered as a texture;
 * 2. the players in the world are remembered, and a player who left is
 *    forgotten;
 * 3. what is known is asked of the game, and an image that is missing is
 *    asked for once;
 * 4. when something is still unknown and the last round is a minute old, one
 *    round is handed to the worker.
 *
 * Nothing here waits on the network. The requests and the images are the
 * worker's ([CosmeticsWorker]), the round paces itself by the API's own rule
 * — a batch a minute per address (§5 of the contract) — and a service that
 * is down is a line in the log and a game that draws its own skins: a server
 * join is the game's own connection and this mod never delays it.
 *
 * Identities are never joined by name. A player is looked up by the Minecraft
 * UUID the game already knows (§2.4), and this mod asks the API which Nebula
 * UUID that is; a display name is data, never a key. The local player is the
 * one exception, and it is not one: the launcher proved that link and wrote
 * it down, so the game reads it instead of asking.
 *
 * A launch is one of two kinds, and neither is made from the other: a Nebula
 * Account's skin is the catalogue's, while a Microsoft profile's is Mojang's
 * own — the two addresses the answer carries, or the two the launcher
 * recorded when its owner signed in. No Nebula Account is made for a Microsoft
 * player, and no skin is ever guessed from a name.
 */
class CosmeticsManager : ImageSource {

    private val mc = Minecraft.getMinecraft()
    private val settings = NebulaSettings(mc.mcDataDir)
    private val cache = CosmeticsCache(
        File(File(File(mc.mcDataDir, "config"), "nebula"), "cosmetics"),
    )
    private val worker = CosmeticsWorker()
    private val textures = CosmeticsTextures(cache, worker, this)
    private val applier = SkinApplier()

    private val applied = HashMap<UUID, Applied>()

    @Volatile
    private var wanted: List<UUID> = ArrayList()

    @Volatile
    private var selfMinecraft = ""

    @Volatile
    private var selfNebula = ""

    /** The Minecraft profile the launcher named, or an empty string. */
    @Volatile
    private var selfNick = ""

    /** When the profile's answer last arrived, so it is asked again a minute later. */
    @Volatile
    private var selfFetchedAt = 0L

    @Volatile
    private var nextResolveAt = 0L

    @Volatile
    private var apiClient: CosmeticsApi? = null

    @Throws(CosmeticsException::class)
    override fun image(key: String, url: String, verified: Boolean): ByteArray {
        return api().image(key, url, verified)
    }

    /** The API at the address the launcher named, rebuilt when that address changes. */
    fun api(): CosmeticsApi {
        val base = settings.apiBase()
        val existing = apiClient
        if (existing != null && existing.base() == base) {
            return existing
        }
        val created = CosmeticsApi(base)
        apiClient = created
        return created
    }

    /** The Nebula account the launcher named, or an empty string. */
    fun nebulaUuid(): String = settings.nebulaUuid()

    /**
     * Hands the launcher's network choice to the one network layer.
     *
     * It runs every tick because the file is re-read every tick: a mode
     * changed in the launcher takes effect at the next one, without a restart,
     * and a mode this build cannot read refuses the network instead of being
     * quietly replaced by a direct route.
     */
    private fun applyNetwork() {
        val problem = settings.networkProblem()
        if (problem.isNotEmpty()) {
            Network.refuse(problem)
            return
        }
        Network.configure(settings.netMode(), settings.socks5())
    }

    /**
     * One client tick: draw what is known, and ask for what is missing.
     *
     * The product is free: no ticket is checked here, so a launch never waits
     * for one, and nothing a player's own session proves stands between the
     * game and a skin.
     */
    fun tick() {
        textures.poll()
        settings.reload()
        applyNetwork()
        if (!settings.isConfigured() || mc.theWorld == null) {
            restoreAll()
            // Nothing is applied any more, so the textures are released once
            // they are old enough: a world that was left frees its memory.
            retainTextures()
            return
        }
        val players = players()
        remember(players)
        apply(players)
        retainTextures()
        resolve()
    }

    /**
     * The players in the world, at most one batch of them, and the local
     * player. The list is the game's own and it is read defensively: it is
     * the main thread's copy of what the server sent, and a player who left
     * between two reads is simply not seen.
     *
     * The local player is in that list in a joined world, and it is added
     * here for the one case it is not: the tab list is the server's, and the
     * client's own skin must not depend on it. It is added by UUID, so it is
     * never asked for twice.
     */
    private fun players(): List<AbstractClientPlayer> {
        val players = ArrayList<AbstractClientPlayer>()
        if (mc.theWorld == null) {
            return players
        }
        try {
            val entities = mc.theWorld.playerEntities
            for (entity in entities) {
                if (entity is AbstractClientPlayer) {
                    players.add(entity)
                    if (players.size >= CosmeticsApi.MAX_UUIDS) {
                        break
                    }
                }
            }
        } catch (changed: RuntimeException) {
            // The list changed while it was read: what was read is enough for
            // one tick, and the next tick reads it again.
            Log.warn("[nebula] cosmetics: the player list changed while it was read")
        }
        val self = mc.thePlayer
        if (self is AbstractClientPlayer && players.size < CosmeticsApi.MAX_UUIDS) {
            val id = self.getUniqueID()
            var present = false
            for (player in players) {
                if (id == player.getUniqueID()) {
                    present = true
                    break
                }
            }
            if (!present) {
                players.add(self)
            }
        }
        return players
    }

    /** Remembers the players of this tick, and forgets the ones who left. */
    private fun remember(players: List<AbstractClientPlayer>) {
        val current = ArrayList<UUID>(players.size)
        val now = HashMap<UUID, Any>()
        for (player in players) {
            val id = player.getUniqueID()
            current.add(id)
            now[id] = player
        }
        wanted = current

        // The cache is the one map that outlives a player leaving the world:
        // without this, an evening on a busy server keeps every player ever
        // seen in memory. Entries are dropped by age, never by the players in
        // this tick: the worker may have just learned a link for a player the
        // game has not applied yet.
        cache.retain()

        // A player who left the world, and a player object the game made again
        // for the same identity, are both forgotten: what was applied belongs
        // to the object that is gone, and a new object starts from the game's
        // own values rather than from another world's.
        val recorded = HashMap<UUID, Any>(applied.size)
        for ((key, value) in applied) {
            recorded[key] = value.player
        }
        for (id in Retention.stale(recorded, now)) {
            applied.remove(id)
            applier.forget(id)
        }

        val selfPlayer = mc.thePlayer
        val self = if (selfPlayer == null) "" else selfPlayer.getUniqueID().toString()
        if (self != selfMinecraft) {
            selfMinecraft = self
            if (self.isNotEmpty()) {
                Log.info("[nebula] cosmetics: the local player is {}", self)
            }
        }
        selfNebula = settings.nebulaUuid()
        selfNick = settings.minecraftNick()
    }

    /** Asks the game to draw what is known, and asks for the images of what is not. */
    private fun apply(players: List<AbstractClientPlayer>) {
        var requested = 0
        for (player in players) {
            val id = player.getUniqueID()
            val data = cache.player(id.toString()) ?: continue
            if (!data.showsCosmetics()) {
                // An answer with nothing for this player: the game's own skin
                // comes back if this mod replaced it.
                restore(player)
                continue
            }
            val skinImage = data.shownSkin()
            val capeImage = data.shownCape()
            var skin: ResourceLocation? = null
            var cape: ResourceLocation? = null
            if (skinImage != null) {
                skin = textures.location(skinImage.key())
                if (skin == null && requested < MAX_TEXTURES_PER_TICK) {
                    textures.request(skinImage.key(), skinImage.url(), false, skinImage.verified())
                    requested++
                }
            }
            if (capeImage != null) {
                cape = textures.location(capeImage.key())
                if (cape == null && requested < MAX_TEXTURES_PER_TICK) {
                    textures.request(capeImage.key(), capeImage.url(), true, capeImage.verified())
                    requested++
                }
            }
            if (skin == null && cape == null) {
                continue
            }
            val model = if (skinImage == null) {
                null
            } else if (skinImage.slim()) {
                "slim"
            } else {
                "default"
            }
            if (!applier.apply(player, skin, cape, model)) {
                continue
            }
            // What this player shows now is what the textures are kept for: a
            // digest the game is still drawing is never released, and a new
            // player object replaces the record of the one that is gone.
            val skinSha = if (skin != null && skinImage != null) skinImage.key() else null
            val capeSha = if (cape != null && capeImage != null) capeImage.key() else null
            val entry = applied[id]
            if (entry == null || entry.player !== player ||
                entry.version != data.version() ||
                !same(entry.skinSha, skinSha) || !same(entry.capeSha, capeSha)
            ) {
                applied[id] = Applied(player, data.version(), skinSha, capeSha)
                Log.info(
                    "[nebula] cosmetics: drawing {} for {} (model: {})",
                    if (skinSha != null && capeSha != null) {
                        "a skin and a cape"
                    } else if (skinSha != null) {
                        "a skin"
                    } else {
                        "a cape"
                    },
                    id,
                    model ?: "the game's own",
                )
            }
        }
    }

    /** Keeps the textures the applied players show, and lets the rest age out. */
    private fun retainTextures() {
        val inUse = HashSet<String>()
        for (entry in applied.values) {
            if (entry.skinSha != null) {
                inUse.add(entry.skinSha)
            }
            if (entry.capeSha != null) {
                inUse.add(entry.capeSha)
            }
        }
        textures.retain(inUse)
    }

    private fun same(left: String?, right: String?): Boolean {
        return left == right
    }

    /** Hands one round to the worker when something is unknown and a minute has passed. */
    private fun resolve() {
        if (worker.busy()) {
            return
        }
        val now = System.currentTimeMillis()
        if (now < nextResolveAt) {
            return
        }
        val missing = ArrayList<UUID>()
        for (id in wanted) {
            if (cache.player(id.toString()) == null) {
                missing.add(id)
            }
        }
        // The profile the launcher named is asked again every round. A copy
        // held for longer — on this disk, or in this map — is exactly the
        // stale skin a change in the Dashboard must not leave on a player.
        val refresh = selfNick.isNotEmpty() && selfMinecraft.isNotEmpty() &&
            now - selfFetchedAt >= RESOLVE_SPACING_MS
        if (missing.isEmpty() && !refresh) {
            return
        }
        nextResolveAt = now + RESOLVE_SPACING_MS
        val round = missing
        val self = selfMinecraft
        val nebula = selfNebula
        val nick = selfNick
        val type = settings.accountType()
        val officialSkin = settings.officialSkin()
        val officialCape = settings.officialCape()
        val refetch = refresh
        worker.submit(Runnable {
            resolveRound(
                round, self, nebula, nick, type, officialSkin, officialCape, refetch,
            )
        })
    }

    /**
     * One round, on the worker: the disk first, then the profile the launcher
     * named, then the lookup, then the cosmetics. Nothing here touches the
     * game.
     */
    private fun resolveRound(
        players: List<UUID>,
        selfMinecraftUuid: String,
        selfNebulaUuid: String,
        selfNick: String,
        accountType: String,
        officialSkin: String,
        officialCape: String,
        refresh: Boolean,
    ) {
        try {
            for (id in players) {
                cache.load(id.toString())
            }

            // The launcher proved the link of this player and wrote it down,
            // so the game uses it instead of asking the API for it. It is
            // written before the profile's answer, so the answer itself is
            // never part of the document: a copy there could only be a stale
            // skin after a change in the Dashboard.
            if (selfMinecraftUuid.isNotEmpty() && selfNebulaUuid.isNotEmpty() &&
                cache.link(selfMinecraftUuid) == null
            ) {
                cache.rememberLink(selfMinecraftUuid, selfNebulaUuid)
            }

            // The profile the player chose: its own route, its own Minecraft
            // name, and the account type the launcher proved for this launch.
            // An answer is never written to this disk, and a Microsoft profile
            // is drawn from the answer's own two official addresses, so a skin
            // changed on Mojang's site is the one drawn at the next round.
            if (refresh && selfNick.isNotEmpty() && selfMinecraftUuid.isNotEmpty()) {
                val local = api().localPlayer(
                    selfNick, selfNebulaUuid, accountType, officialSkin, officialCape,
                )
                cache.rememberOnly(selfMinecraftUuid, local)
                selfFetchedAt = System.currentTimeMillis()
            }

            val unlinked = ArrayList<UUID>()
            for (id in players) {
                if (cache.link(id.toString()) == null) {
                    unlinked.add(id)
                }
            }
            if (unlinked.isNotEmpty()) {
                val links = api().lookup(unlinked)
                for ((id, nebula) in links) {
                    cache.rememberLink(id.toString(), nebula)
                }
            }

            val owner = HashMap<String, UUID>()
            val needed = ArrayList<String>()
            for (id in players) {
                val key = id.toString()
                val nebula = cache.link(key)
                if (nebula == null || cache.player(key) != null) {
                    continue
                }
                owner[nebula] = id
                needed.add(nebula)
            }
            if (needed.isNotEmpty()) {
                val answer = api().cosmetics(needed)
                for (nebula in needed) {
                    val id = owner[nebula] ?: continue
                    var cosmetics = answer[nebula]
                    if (cosmetics == null) {
                        // The batch did not name this UUID: the link is not
                        // one this service knows, so nothing is shown for it,
                        // and that answer is kept rather than asked again.
                        cosmetics = PlayerCosmetics.none(nebula)
                    }
                    cache.remember(id.toString(), cosmetics)
                }
            }
            nextResolveAt = System.currentTimeMillis() + RESOLVE_SPACING_MS
        } catch (error: CosmeticsException) {
            val wait = if (error.retryAfterMs() > 0L) {
                error.retryAfterMs()
            } else {
                FAILURE_SPACING_MS
            }
            nextResolveAt = System.currentTimeMillis() + wait
            Log.warn(
                "[nebula] cosmetics: {} (the next attempt is in {} s)",
                error.message, wait / 1000L,
            )
        }
    }

    private fun restore(player: AbstractClientPlayer) {
        val id = player.getUniqueID()
        if (applied.remove(id) != null) {
            applier.restore(player)
        }
    }

    private fun restoreAll() {
        if (applied.isEmpty()) {
            return
        }
        val entries = ArrayList<Applied>(applied.values)
        applied.clear()
        for (entry in entries) {
            applier.restore(entry.player)
        }
    }

    /** One player this mod replaced the game's skin for, and what the game draws. */
    private class Applied(
        val player: AbstractClientPlayer,
        val version: String,
        val skinSha: String?,
        val capeSha: String?,
    )

    private companion object {
        /** One resolve round a minute, which is the batch's own rule (§5). */
        private const val RESOLVE_SPACING_MS = 61_000L

        /** A round that failed is asked again after this, unless the answer named a wait. */
        private const val FAILURE_SPACING_MS = 30_000L

        /** How many images one tick asks for, so a tab list is not a burst. */
        private const val MAX_TEXTURES_PER_TICK = 4
    }
}
