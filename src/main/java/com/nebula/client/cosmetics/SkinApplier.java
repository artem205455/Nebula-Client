package com.nebula.client.cosmetics;

import com.nebula.client.core.Log;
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
 * the game's own skin back instead of a stale one. The second is that a cape is
 * written only when this service has one for the player: a Mojang cape is the
 * game's own, and this mod never removes it.</p>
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

    /**
     * Asks the game to draw this skin, this cape and this model for one
     * player. A null skin keeps the game's own, and a null cape keeps it too.
     */
    public boolean apply(AbstractClientPlayer player, ResourceLocation skin,
            ResourceLocation cape, String type) {
        if (player == null || (skin == null && cape == null)) {
            return false;
        }
        NetworkPlayerInfo info = info(player);
        if (info == null || !identify(info)) {
            return false;
        }
        UUID id = player.getUniqueID();
        try {
            Original original = originals.get(id);
            if (original == null) {
                original = new Original((ResourceLocation) skinField.get(info),
                        capeField == null ? null : (ResourceLocation) capeField.get(info),
                        typeField == null ? null : (String) typeField.get(info));
                originals.put(id, original);
            }
            if (skin != null) {
                skinField.set(info, skin);
            }
            if (type != null && typeField != null) {
                typeField.set(info, type);
            }
            if (cape != null && capeField != null) {
                capeField.set(info, cape);
                original.capeWritten = true;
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
        if (player == null || !usable) {
            return;
        }
        Original original = originals.remove(player.getUniqueID());
        if (original == null) {
            return;
        }
        NetworkPlayerInfo info = info(player);
        if (info == null) {
            return;
        }
        try {
            skinField.set(info, original.skin);
            if (typeField != null && original.type != null) {
                typeField.set(info, original.type);
            }
            if (capeField != null && original.capeWritten) {
                capeField.set(info, original.cape);
            }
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
     * Finds the three fields once, from the game's own answers. It returns
     * false when they cannot be found, and the game is then never touched.
     */
    private boolean identify(NetworkPlayerInfo info) {
        if (searched) {
            return usable;
        }
        searched = true;
        try {
            ResourceLocation shown = info.getLocationSkin();
            String shownType = info.getSkinType();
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

    /** What the game showed before this mod replaced it. */
    private static final class Original {

        private final ResourceLocation skin;
        private final ResourceLocation cape;
        private final String type;
        private boolean capeWritten;

        private Original(ResourceLocation skin, ResourceLocation cape, String type) {
            this.skin = skin;
            this.cape = cape;
            this.type = type;
        }
    }
}
