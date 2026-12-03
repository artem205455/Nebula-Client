package com.nebula.client.cosmetics;

import com.mojang.authlib.GameProfile;
import com.nebula.client.core.Log;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * What the game is asked to draw for one player, and how it is put back.
 *
 * <p>The game hands a player's skin, cape and model out through three getters
 * on {@link NetworkPlayerInfo}, and it reads them back from three fields. The
 * fields are private, and their names are not the game's own in a release jar,
 * so they are found here by what the getters answer: the field that holds the
 * value {@code getLocationSkin()} returns is the skin's, the other one that
 * holds a {@link ResourceLocation} is the cape's, and the one that holds
 * {@code getSkinType()}'s value is the model's. That search runs once, from
 * the game thread, and a value that does not match leaves the game alone.</p>
 *
 * <p>Two rules keep the game's own rendering intact. The first is that a value
 * the game already shows is remembered before it is replaced ({@link Original}),
 * so a player who is no longer a Nebula user — or a link that is gone — gets
 * the game's own skin back instead of a stale one, and a cape or a skin that
 * the service stopped carrying is put back the moment the answer says so. The
 * second is that a cape is written only when this service has one for the
 * player: a Mojang cape is the game's own, and this mod never removes it.</p>
 *
 * <p>What is remembered belongs to one player object and to one tab-list entry,
 * and the game makes both again: a world is joined, a server is changed, a
 * player is re-added to the tab list. A record whose object or whose entry is
 * not the one in front of it is dropped, never applied to the new object —
 * otherwise a new world would inherit a restore that puts back the previous
 * world's values, or a skin this mod no longer has an answer for.</p>
 *
 * <p>The local player in a single player world is the one player the game does
 * not track: it has no entry in the tab list, so there is no field for the game
 * to read a skin from. Such an entry is made for it here ({@link #install}),
 * and taking it away again is what a restore is — the game is then exactly
 * where it was. An entry the game made itself is never removed, only its three
 * values are put back.</p>
 *
 * <p>A write the game refuses switches this class off for the rest of the
 * session: one refused field must not be retried twenty times a second, and
 * the game keeps drawing what it drew.</p>
 */
public final class SkinApplier {

    private final Map<UUID, Original> originals = new HashMap<UUID, Original>();

    private Field skinField;
    private Field capeField;
    private Field typeField;

    private boolean searched;
    private boolean usable;

    /** The game's tab-list getter, found once, and whether it was looked for. */
    private static Method infoMethod;
    private static boolean infoSearched;

    /** The player's own tab-list field, found once, and whether it was looked for. */
    private Field infoField;
    private boolean infoFieldSearched;

    /** Which of the game's constructors was used, said once. */
    private static String constructorName = "";

    /** Whether a failure to make an entry was already explained. */
    private static boolean createFailed;

    /**
     * Asks the game to draw this skin, this cape and this model for one
     * player, and puts the game's own value back for whatever this answer no
     * longer carries — a cape cleared on the service, or a skin removed.
     *
     * <p>A player the game does not track, which is the local player in a
     * single player world, gets an entry of its own here
     * ({@link #install}): without one there is no field for the game to read a
     * skin from.</p>
     */
    public boolean apply(AbstractClientPlayer player, ResourceLocation skin,
            ResourceLocation cape, String type) {
        if (player == null) {
            return false;
        }
        if (skin == null && cape == null) {
            restore(player);
            return false;
        }
        NetworkPlayerInfo info = info(player);
        boolean created = false;
        if (info == null) {
            info = install(player);
            if (info == null) {
                return false;
            }
            created = true;
        }
        if (!identify(info)) {
            return false;
        }
        UUID id = player.getUniqueID();
        try {
            Original original = originals.get(id);
            if (original != null && (original.player != player || original.info != info)) {
                // The game made a new player object or a new tab-list entry:
                // what was recorded belongs to the one that is gone, and its
                // values are not this object's.
                originals.remove(id);
                original = null;
            }
            if (original == null) {
                original = new Original(player, info,
                        (ResourceLocation) skinField.get(info),
                        capeField == null ? null : (ResourceLocation) capeField.get(info),
                        typeField == null ? null : (String) typeField.get(info),
                        created ? info : null);
                originals.put(id, original);
            }
            if (skin != null) {
                skinField.set(info, skin);
                original.skinWritten = true;
                if (type != null && typeField != null) {
                    typeField.set(info, type);
                }
            } else if (original.skinWritten) {
                // The service has no skin for this player any more: the game's
                // own comes back, with the model it had.
                skinField.set(info, original.skin);
                if (typeField != null && original.type != null) {
                    typeField.set(info, original.type);
                }
                original.skinWritten = false;
            }
            if (cape != null && capeField != null) {
                capeField.set(info, cape);
                original.capeWritten = true;
            } else if (cape == null && capeField != null && original.capeWritten) {
                // A cape that was cleared on the service is the player's own
                // again: a Mojang cape is not this mod's to remove.
                capeField.set(info, original.cape);
                original.capeWritten = false;
            }
            return true;
        } catch (Exception error) {
            // One refused field ends this session's work: the game keeps what
            // it drew, and the log says what was refused.
            Log.error("[nebula] cosmetics: the game refused a player's skin", error);
            usable = false;
            return false;
        }
    }

    /** Puts back what the game showed before this mod replaced it. */
    public void restore(AbstractClientPlayer player) {
        if (player == null) {
            return;
        }
        Original original = originals.get(player.getUniqueID());
        if (original == null || original.player != player) {
            // Nothing was recorded for this object: the one in front of it is
            // a new world's, and the record belongs to a player that is gone.
            return;
        }
        originals.remove(player.getUniqueID());
        if (original.made != null) {
            // This mod made the entry the game did not have, so taking it away
            // again is exactly the state the game was in — and only while the
            // game has not put an entry of its own there in the meantime, which
            // is what joining a server does.
            if (infoField != null) {
                try {
                    if (infoField.get(player) == original.made) {
                        infoField.set(player, null);
                        Log.info("[nebula] cosmetics: the made tab-list entry of {} was removed",
                                player.getUniqueID());
                    }
                } catch (Exception error) {
                    Log.error("[nebula] cosmetics: the made tab-list entry could not be removed",
                            error);
                }
            }
            return;
        }
        if (!usable) {
            return;
        }
        NetworkPlayerInfo info = info(player);
        if (info == null || info != original.info) {
            return;
        }
        try {
            if (original.skinWritten) {
                skinField.set(info, original.skin);
            }
            if (typeField != null && original.type != null) {
                typeField.set(info, original.type);
            }
            if (capeField != null && original.capeWritten) {
                capeField.set(info, original.cape);
            }
            Log.info("[nebula] cosmetics: the game's own cosmetics are put back for {}",
                    player.getUniqueID());
        } catch (Exception error) {
            Log.error("[nebula] cosmetics: the game's own skin could not be put back", error);
        }
    }

    /** Forgets one player who left the world: their object is gone with them. */
    public void forget(UUID player) {
        originals.remove(player);
    }

    /**
     * The game's own tab-list entry for one player.
     *
     * <p>The game's getter is protected, and its name in a release jar is not
     * the name this source has, so it is found by what it is: the one method
     * of the player that takes nothing and answers an entry of the tab
     * list.</p>
     */
    private static NetworkPlayerInfo info(AbstractClientPlayer player) {
        try {
            Method method = infoMethod;
            if (method == null) {
                if (infoSearched) {
                    return null;
                }
                infoSearched = true;
                method = findInfoMethod(player.getClass());
                if (method == null) {
                    Log.warn("[nebula] cosmetics: the game's tab-list entry was not found;"
                            + " the game's own skins are drawn");
                    return null;
                }
                infoMethod = method;
                Log.info("[nebula] cosmetics: the game's tab-list entry is read through {}",
                        method.getName());
            }
            return (NetworkPlayerInfo) method.invoke(player);
        } catch (Exception error) {
            return null;
        }
    }

    private static Method findInfoMethod(Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class;
                current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers())
                        || method.getParameterTypes().length != 0
                        || method.getReturnType() != NetworkPlayerInfo.class) {
                    continue;
                }
                method.setAccessible(true);
                return method;
            }
        }
        return null;
    }

    /**
     * Makes the tab-list entry the game did not: the local player in a single
     * player world has none, and a player without one has no field for the
     * game to read a skin from. The entry holds nothing of the game's own
     * skin, so the first call that reads it starts the game's own load, which
     * this mod then overwrites with the answer it holds.
     */
    private NetworkPlayerInfo install(AbstractClientPlayer player) {
        if (!infoFieldSearched) {
            infoFieldSearched = true;
            infoField = findInfoField(player.getClass());
            if (infoField == null) {
                // One line for the session, not one per tick: a field that is
                // not there is not going to appear.
                Log.warn("[nebula] cosmetics: the game's tab-list field was not found;"
                        + " a local player keeps the game's own skin");
            }
        }
        if (infoField == null) {
            return null;
        }
        NetworkPlayerInfo info = create(player);
        if (info == null) {
            return null;
        }
        try {
            infoField.set(player, info);
            Log.info("[nebula] cosmetics: the game had no tab-list entry for {}, so one was made",
                    player.getUniqueID());
            return info;
        } catch (Exception error) {
            Log.error("[nebula] cosmetics: the game refused a made tab-list entry", error);
            return null;
        }
    }

    /**
     * One tab-list entry for a player the game does not track.
     *
     * <p>The game has two ways to make one, and neither name is this source's
     * in a release jar, so both are tried and the one that exists answers.
     * The entry is then checked against the player: an entry that names
     * another profile is somebody else's, and this mod never draws a skin on a
     * player it does not belong to.</p>
     */
    private static NetworkPlayerInfo create(AbstractClientPlayer player) {
        NetworkPlayerInfo info = construct(EntityPlayer.class, player);
        if (info != null) {
            noteConstructor("NetworkPlayerInfo(EntityPlayer)");
        } else {
            info = construct(GameProfile.class, player.getGameProfile());
            if (info != null) {
                noteConstructor("NetworkPlayerInfo(GameProfile)");
            }
        }
        if (info == null) {
            if (!createFailed) {
                createFailed = true;
                Log.warn("[nebula] cosmetics: the game's tab-list entry could not be made;"
                        + " a local player keeps the game's own skin");
            }
            return null;
        }
        GameProfile profile = info.getGameProfile();
        if (profile == null || !player.getUniqueID().equals(profile.getId())) {
            if (!createFailed) {
                createFailed = true;
                Log.warn("[nebula] cosmetics: a made tab-list entry names another profile;"
                        + " a local player keeps the game's own skin");
            }
            return null;
        }
        return info;
    }

    /** Says once which of the game's two ways this build can make an entry with. */
    private static void noteConstructor(String name) {
        if (!name.equals(constructorName)) {
            constructorName = name;
            Log.info("[nebula] cosmetics: the tab-list entry is made with {}", name);
        }
    }

    private static NetworkPlayerInfo construct(Class<?> argument, Object value) {
        try {
            Constructor<NetworkPlayerInfo> constructor =
                    NetworkPlayerInfo.class.getDeclaredConstructor(argument);
            constructor.setAccessible(true);
            return constructor.newInstance(value);
        } catch (Exception missing) {
            return null;
        }
    }

    private static Field findInfoField(Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class;
                current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())
                        || field.getType() != NetworkPlayerInfo.class) {
                    continue;
                }
                field.setAccessible(true);
                return field;
            }
        }
        return null;
    }

    /**
     * Finds the three fields once, from the game's own answers. It returns
     * false when they cannot be found, and the game is then never touched.
     */
    private boolean identify(NetworkPlayerInfo info) {
        if (searched) {
            return usable;
        }
        try {
            ResourceLocation shown = info.getLocationSkin();
            String shownType = info.getSkinType();
            if (shown == null) {
                // The game has not loaded this entry's textures yet, so no field
                // can be recognised by the value it holds. The next call tries
                // again; marking the search done here would switch every skin
                // off for the rest of the session.
                return false;
            }
            searched = true;
            List<Field> images = new ArrayList<Field>();
            List<Field> text = new ArrayList<Field>();
            for (Field field : NetworkPlayerInfo.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                if (field.getType() == ResourceLocation.class) {
                    images.add(field);
                } else if (field.getType() == String.class) {
                    text.add(field);
                }
            }
            for (Field field : images) {
                field.setAccessible(true);
                Object value = field.get(info);
                if (shown != null && shown.equals(value)) {
                    skinField = field;
                    break;
                }
            }
            if (skinField == null) {
                Log.warn("[nebula] cosmetics: the game's skin field was not found;"
                        + " the game's own skins are drawn");
                return false;
            }
            for (Field field : images) {
                if (field != skinField) {
                    field.setAccessible(true);
                    capeField = field;
                    break;
                }
            }
            for (Field field : text) {
                field.setAccessible(true);
                Object value = field.get(info);
                if (shownType != null && shownType.equals(value)) {
                    typeField = field;
                    break;
                }
            }
            usable = true;
            Log.info("[nebula] cosmetics: {} is the skin, {} is the cape, {} is the model",
                    skinField.getName(),
                    capeField == null ? "no field" : capeField.getName(),
                    typeField == null ? "no field" : typeField.getName());
            return true;
        } catch (Exception error) {
            Log.error("[nebula] cosmetics: the game's skin fields could not be read", error);
            return false;
        }
    }

    /** What the game showed before this mod replaced it, and for which object. */
    private static final class Original {

        /** The player object this was recorded from, never another one. */
        private final AbstractClientPlayer player;
        /** The tab-list entry it was recorded from, never another one. */
        private final NetworkPlayerInfo info;
        /** This mod's own tab-list entry, or null when the game had one. */
        private final NetworkPlayerInfo made;
        private final ResourceLocation skin;
        private final ResourceLocation cape;
        private final String type;
        private boolean skinWritten;
        private boolean capeWritten;

        private Original(AbstractClientPlayer player, NetworkPlayerInfo info,
                ResourceLocation skin, ResourceLocation cape, String type,
                NetworkPlayerInfo made) {
            this.player = player;
            this.info = info;
            this.skin = skin;
            this.cape = cape;
            this.type = type;
            this.made = made;
        }
    }
}
