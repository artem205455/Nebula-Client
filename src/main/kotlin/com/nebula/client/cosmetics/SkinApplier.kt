package com.nebula.client.cosmetics

import com.mojang.authlib.GameProfile
import com.nebula.client.core.Log
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.ArrayList
import java.util.HashMap
import java.util.Map
import java.util.UUID
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.network.NetworkPlayerInfo
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.ResourceLocation

/**
 * What the game is asked to draw for one player, and how it is put back.
 *
 * The game hands a player's skin, cape and model out through three getters
 * on [NetworkPlayerInfo], and it reads them back from three fields. The
 * fields are private, and their names are not the game's own in a release jar,
 * so they are found here by what the getters answer: the field that holds the
 * value `getLocationSkin()` returns is the skin's, the other one that holds a
 * [ResourceLocation] is the cape's, and the one that holds `getSkinType()`'s
 * value is the model's. That search runs once, from the game thread, and a
 * value that does not match leaves the game alone.
 *
 * Two rules keep the game's own rendering intact. The first is that a value
 * the game already shows is remembered before it is replaced ([Original]), so
 * a player who is no longer a Nebula user — or a link that is gone — gets the
 * game's own skin back instead of a stale one, and a cape or a skin that the
 * service stopped carrying is put back the moment the answer says so. The
 * second is that a cape is written only when this service has one for the
 * player: a Mojang cape is the game's own, and this mod never removes it.
 *
 * What is remembered belongs to one player object and to one tab-list entry,
 * and the game makes both again: a world is joined, a server is changed, a
 * player is re-added to the tab list. A record whose object or whose entry is
 * not the one in front of it is dropped, never applied to the new object —
 * otherwise a new world would inherit a restore that puts back the previous
 * world's values, or a skin this mod no longer has an answer for.
 *
 * The local player in a single player world is the one player the game does
 * not track: it has no entry in the tab list, so there is no field for the
 * game to read a skin from. Such an entry is made for it here (`install`),
 * and taking it away again is what a restore is — the game is then exactly
 * where it was. An entry the game made itself is never removed, only its
 * three values are put back.
 *
 * A write the game refuses switches this class off for the rest of the
 * session: one refused field must not be retried twenty times a second, and
 * the game keeps drawing what it drew.
 */
class SkinApplier {

    private val originals = HashMap<UUID, Original>()

    private var skinField: Field? = null
    private var capeField: Field? = null
    private var typeField: Field? = null

    private var searched = false
    private var usable = false

    /** The player's own tab-list field, found once, and whether it was looked for. */
    private var infoField: Field? = null
    private var infoFieldSearched = false

    /**
     * Asks the game to draw this skin, this cape and this model for one
     * player, and puts the game's own value back for whatever this answer no
     * longer carries — a cape cleared on the service, or a skin removed.
     *
     * A player the game does not track, which is the local player in a single
     * player world, gets an entry of its own here (`install`): without one
     * there is no field for the game to read a skin from.
     */
    fun apply(
        player: AbstractClientPlayer?,
        skin: ResourceLocation?,
        cape: ResourceLocation?,
        type: String?,
    ): Boolean {
        if (player == null) {
            return false
        }
        if (skin == null && cape == null) {
            restore(player)
            return false
        }
        var found = info(player)
        var created = false
        if (found == null) {
            found = install(player)
            if (found == null) {
                return false
            }
            created = true
        }
        val info = found
        if (!identify(info)) {
            return false
        }
        val id = player.getUniqueID()
        try {
            var record = originals[id]
            if (record != null && (record.player !== player || record.info !== info)) {
                // The game made a new player object or a new tab-list entry:
                // what was recorded belongs to the one that is gone, and its
                // values are not this object's.
                originals.remove(id)
                record = null
            }
            val original = record ?: Original(
                player, info,
                skinField!!.get(info) as ResourceLocation?,
                if (capeField == null) null else capeField!!.get(info) as ResourceLocation?,
                if (typeField == null) null else typeField!!.get(info) as String?,
                if (created) info else null,
            ).also { originals[id] = it }
            if (skin != null) {
                skinField!!.set(info, skin)
                original.skinWritten = true
                if (type != null && typeField != null) {
                    typeField!!.set(info, type)
                }
            } else if (original.skinWritten) {
                // The service has no skin for this player any more: the game's
                // own comes back, with the model it had.
                skinField!!.set(info, original.skin)
                if (typeField != null && original.type != null) {
                    typeField!!.set(info, original.type)
                }
                original.skinWritten = false
            }
            if (cape != null && capeField != null) {
                capeField!!.set(info, cape)
                original.capeWritten = true
            } else if (cape == null && capeField != null && original.capeWritten) {
                // A cape that was cleared on the service is the player's own
                // again: a Mojang cape is not this mod's to remove.
                capeField!!.set(info, original.cape)
                original.capeWritten = false
            }
            return true
        } catch (error: Exception) {
            // One refused field ends this session's work: the game keeps what
            // it drew, and the log says what was refused.
            Log.error("[nebula] cosmetics: the game refused a player's skin", error)
            usable = false
            return false
        }
    }

    /** Puts back what the game showed before this mod replaced it. */
    fun restore(player: AbstractClientPlayer?) {
        if (player == null) {
            return
        }
        val original = originals[player.getUniqueID()] ?: return
        if (original.player !== player) {
            // Nothing was recorded for this object: the one in front of it is
            // a new world's, and the record belongs to a player that is gone.
            return
        }
        originals.remove(player.getUniqueID())
        if (original.made != null) {
            // This mod made the entry the game did not have, so taking it away
            // again is exactly the state the game was in — and only while the
            // game has not put an entry of its own there in the meantime,
            // which is what joining a server does.
            val field = infoField
            if (field != null) {
                try {
                    if (field.get(player) === original.made) {
                        field.set(player, null)
                        Log.info(
                            "[nebula] cosmetics: the made tab-list entry of {} was removed",
                            player.getUniqueID(),
                        )
                    }
                } catch (error: Exception) {
                    Log.error(
                        "[nebula] cosmetics: the made tab-list entry could not be removed",
                        error,
                    )
                }
            }
            return
        }
        if (!usable) {
            return
        }
        val info = info(player)
        if (info == null || info !== original.info) {
            return
        }
        try {
            if (original.skinWritten) {
                skinField!!.set(info, original.skin)
            }
            if (typeField != null && original.type != null) {
                typeField!!.set(info, original.type)
            }
            if (capeField != null && original.capeWritten) {
                capeField!!.set(info, original.cape)
            }
            Log.info(
                "[nebula] cosmetics: the game's own cosmetics are put back for {}",
                player.getUniqueID(),
            )
        } catch (error: Exception) {
            Log.error("[nebula] cosmetics: the game's own skin could not be put back", error)
        }
    }

    /** Forgets one player who left the world: their object is gone with them. */
    fun forget(player: UUID?) {
        if (player != null) {
            originals.remove(player)
        }
    }

    /**
     * The game's own tab-list entry for one player.
     *
     * The game's getter is protected, and its name in a release jar is not
     * the name this source has, so it is found by what it is: the one method
     * of the player that takes nothing and answers an entry of the tab list.
     */
    private fun info(player: AbstractClientPlayer): NetworkPlayerInfo? {
        try {
            var method = infoMethod
            if (method == null) {
                if (infoSearched) {
                    return null
                }
                infoSearched = true
                method = findInfoMethod(player.javaClass)
                if (method == null) {
                    Log.warn(
                        "[nebula] cosmetics: the game's tab-list entry was not found;" +
                            " the game's own skins are drawn",
                    )
                    return null
                }
                infoMethod = method
                Log.info(
                    "[nebula] cosmetics: the game's tab-list entry is read through {}",
                    method.getName(),
                )
            }
            return method.invoke(player) as NetworkPlayerInfo
        } catch (error: Exception) {
            return null
        }
    }

    private fun findInfoMethod(type: Class<*>): Method? {
        var current: Class<*>? = type
        while (current != null && current != Any::class.java) {
            for (method in current.getDeclaredMethods()) {
                if (Modifier.isStatic(method.modifiers) ||
                    method.getParameterTypes().size != 0 ||
                    method.getReturnType() != NetworkPlayerInfo::class.java
                ) {
                    continue
                }
                method.setAccessible(true)
                return method
            }
            current = current.getSuperclass()
        }
        return null
    }

    /**
     * Makes the tab-list entry the game did not: the local player in a single
     * player world has none, and a player without one has no field for the
     * game to read a skin from. The entry holds nothing of the game's own
     * skin, so the first call that reads it starts the game's own load, which
     * this mod then overwrites with the answer it holds.
     */
    private fun install(player: AbstractClientPlayer): NetworkPlayerInfo? {
        if (!infoFieldSearched) {
            infoFieldSearched = true
            infoField = findInfoField(player.javaClass)
            if (infoField == null) {
                // One line for the session, not one per tick: a field that is
                // not there is not going to appear.
                Log.warn(
                    "[nebula] cosmetics: the game's tab-list field was not found;" +
                        " a local player keeps the game's own skin",
                )
            }
        }
        val field = infoField ?: return null
        val info = create(player) ?: return null
        try {
            field.set(player, info)
            Log.info(
                "[nebula] cosmetics: the game had no tab-list entry for {}, so one was made",
                player.getUniqueID(),
            )
            return info
        } catch (error: Exception) {
            Log.error("[nebula] cosmetics: the game refused a made tab-list entry", error)
            return null
        }
    }

    /**
     * One tab-list entry for a player the game does not track.
     *
     * The game has two ways to make one, and neither name is this source's in
     * a release jar, so both are tried and the one that exists answers. The
     * entry is then checked against the player: an entry that names another
     * profile is somebody else's, and this mod never draws a skin on a player
     * it does not belong to.
     */
    private fun create(player: AbstractClientPlayer): NetworkPlayerInfo? {
        var info = construct(EntityPlayer::class.java, player)
        if (info != null) {
            noteConstructor("NetworkPlayerInfo(EntityPlayer)")
        } else {
            info = construct(GameProfile::class.java, player.getGameProfile())
            if (info != null) {
                noteConstructor("NetworkPlayerInfo(GameProfile)")
            }
        }
        if (info == null) {
            if (!createFailed) {
                createFailed = true
                Log.warn(
                    "[nebula] cosmetics: the game's tab-list entry could not be made;" +
                        " a local player keeps the game's own skin",
                )
            }
            return null
        }
        val profile = info.getGameProfile()
        if (profile == null || player.getUniqueID() != profile.id) {
            if (!createFailed) {
                createFailed = true
                Log.warn(
                    "[nebula] cosmetics: a made tab-list entry names another profile;" +
                        " a local player keeps the game's own skin",
                )
            }
            return null
        }
        return info
    }

    /** Says once which of the game's two ways this build can make an entry with. */
    private fun noteConstructor(name: String) {
        if (name != constructorName) {
            constructorName = name
            Log.info("[nebula] cosmetics: the tab-list entry is made with {}", name)
        }
    }

    private fun construct(argument: Class<*>, value: Any?): NetworkPlayerInfo? {
        return try {
            val constructor: Constructor<NetworkPlayerInfo> =
                NetworkPlayerInfo::class.java.getDeclaredConstructor(argument)
            constructor.setAccessible(true)
            constructor.newInstance(value) as? NetworkPlayerInfo
        } catch (missing: Exception) {
            null
        }
    }

    private fun findInfoField(type: Class<*>): Field? {
        var current: Class<*>? = type
        while (current != null && current != Any::class.java) {
            for (field in current.getDeclaredFields()) {
                if (Modifier.isStatic(field.modifiers) ||
                    field.getType() != NetworkPlayerInfo::class.java
                ) {
                    continue
                }
                field.setAccessible(true)
                return field
            }
            current = current.getSuperclass()
        }
        return null
    }

    /**
     * Finds the three fields once, from the game's own answers. It returns
     * false when they cannot be found, and the game is then never touched.
     */
    private fun identify(info: NetworkPlayerInfo): Boolean {
        if (searched) {
            return usable
        }
        try {
            val shown = info.getLocationSkin()
            val shownType = info.getSkinType()
            if (shown == null) {
                // The game has not loaded this entry's textures yet, so no
                // field can be recognised by the value it holds. The next call
                // tries again; marking the search done here would switch every
                // skin off for the rest of the session.
                return false
            }
            searched = true
            val images = ArrayList<Field>()
            val text = ArrayList<Field>()
            for (field in NetworkPlayerInfo::class.java.getDeclaredFields()) {
                if (Modifier.isStatic(field.modifiers)) {
                    continue
                }
                if (field.getType() == ResourceLocation::class.java) {
                    images.add(field)
                } else if (field.getType() == String::class.java) {
                    text.add(field)
                }
            }
            for (field in images) {
                field.setAccessible(true)
                val value = field.get(info)
                if (shown == value) {
                    skinField = field
                    break
                }
            }
            if (skinField == null) {
                Log.warn(
                    "[nebula] cosmetics: the game's skin field was not found;" +
                        " the game's own skins are drawn",
                )
                return false
            }
            for (field in images) {
                if (field !== skinField) {
                    field.setAccessible(true)
                    capeField = field
                    break
                }
            }
            for (field in text) {
                field.setAccessible(true)
                val value = field.get(info)
                if (shownType != null && shownType == value) {
                    typeField = field
                    break
                }
            }
            usable = true
            Log.info(
                "[nebula] cosmetics: {} is the skin, {} is the cape, {} is the model",
                skinField!!.getName(),
                if (capeField == null) "no field" else capeField!!.getName(),
                if (typeField == null) "no field" else typeField!!.getName(),
            )
            return true
        } catch (error: Exception) {
            Log.error("[nebula] cosmetics: the game's skin fields could not be read", error)
            return false
        }
    }

    /** What the game showed before this mod replaced it, and for which object. */
    private class Original(
        /** The player object this was recorded from, never another one. */
        val player: AbstractClientPlayer,
        /** The tab-list entry it was recorded from, never another one. */
        val info: NetworkPlayerInfo,
        val skin: ResourceLocation?,
        val cape: ResourceLocation?,
        val type: String?,
        /** This mod's own tab-list entry, or null when the game had one. */
        val made: NetworkPlayerInfo?,
    ) {
        var skinWritten = false
        var capeWritten = false
    }

    private companion object {
        /** The game's tab-list getter, found once, and whether it was looked for. */
        private var infoMethod: Method? = null
        private var infoSearched = false

        /** Which of the game's constructors was used, said once. */
        private var constructorName = ""

        /** Whether a failure to make an entry was already explained. */
        private var createFailed = false
    }
}
