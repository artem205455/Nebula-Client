package com.nebula.client.cosmetics;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Which remembered identities the game no longer has.
 *
 * <p>The game makes a player object and its tab-list entry again when a world
 * is joined, a server is changed or a player is re-added to the list, and the
 * mod must not keep the one that is gone: what it recorded belongs to that
 * object, and applying it to the new one would put back the previous world's
 * values. An identity is therefore stale when the game does not have it any
 * more <em>or</em> when the object behind it is not the one that was recorded
 * — compared by identity, because two objects for one identity are two
 * different players to the game.</p>
 *
 * <p>Nothing here knows about Minecraft: it is a map and an identity, so the
 * check can run it without the game ({@code nebulaCosmeticsCheck}).</p>
 */
final class Retention {

    private Retention() {
    }

    /** The identities to forget: gone, or replaced by another object. */
    static List<UUID> stale(Map<UUID, Object> recorded, Map<UUID, Object> current) {
        List<UUID> gone = new ArrayList<UUID>();
        if (recorded == null) {
            return gone;
        }
        for (Map.Entry<UUID, Object> entry : recorded.entrySet()) {
            UUID id = entry.getKey();
            if (current == null || !current.containsKey(id) || current.get(id) != entry.getValue()) {
                gone.add(id);
            }
        }
        return gone;
    }
}
