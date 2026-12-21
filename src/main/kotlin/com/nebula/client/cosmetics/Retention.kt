package com.nebula.client.cosmetics

import java.util.ArrayList
import java.util.UUID

/**
 * Which remembered identities the game no longer has.
 *
 * The game makes a player object and its tab-list entry again when a world is
 * joined, a server is changed or a player is re-added to the list, and the mod
 * must not keep the one that is gone: what it recorded belongs to that object,
 * and applying it to the new one would put back the previous world's values.
 * An identity is therefore stale when the game does not have it any more *or*
 * when the object behind it is not the one that was recorded — compared by
 * identity, because two objects for one identity are two different players to
 * the game.
 *
 * Nothing here knows about Minecraft: it is a map and an identity, so the
 * check can run it without the game (`nebulaCosmeticsCheck`).
 */
object Retention {

    /** The identities to forget: gone, or replaced by another object. */
    @JvmStatic
    fun stale(recorded: Map<UUID, Any?>?, current: Map<UUID, Any?>?): List<UUID> {
        val gone = ArrayList<UUID>()
        if (recorded == null) {
            return gone
        }
        for (entry in recorded.entries) {
            val id = entry.key
            if (current == null || !current.containsKey(id) || current[id] !== entry.value) {
                gone.add(id)
            }
        }
        return gone
    }
}
