package com.nebula.client.modules;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.events.EventBus;
import com.nebula.client.modules.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One thing the client can do, switchable from the ClickGUI.
 *
 * <p>A module owns its settings and its own state machine; it does not own a
 * screen, a file, or a Loader event. Everything it reacts to arrives through
 * the client's bus or through the manager's tick, which keeps a module small
 * and makes the whole set testable and loadable in any order.</p>
 */
public abstract class Module {

    private final String id;
    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting> settings = new ArrayList<Setting>();
    private final List<Setting> readOnlySettings = Collections.unmodifiableList(settings);

    /** The client's bus, so a module can listen without touching Stein's events. */
    protected final EventBus events;

    private boolean enabled;
    private boolean favorite;
    private int key;
    private int tickPhase;

    /**
     * The key row, for a module whose bind belongs in its settings.
     *
     * <p>A key is not a universal setting: most modules have no business with
     * one, and showing a Key row under every module made every settings page
     * the same page. A module that acts on a key — a held zoom — declares it
     * here; every other module keeps its bind working (the key poll does not
     * change) but shows the row only when a key is actually bound, so a player
     * who does want one is not locked out of rebinding it.</p>
     */
    private Setting.Key keySetting;
    private boolean keyInSettings;

    protected Module(String id, String name, Category category, String description) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.description = description;
        this.events = Client.get().events();
    }

    protected <T extends Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    public final void setEnabled(boolean value) {
        if (this.enabled == value) {
            return;
        }
        this.enabled = value;
        if (value) {
            onEnable();
        } else {
            onDisable();
        }
        Dirty.mark();
    }

    public final boolean toggle() {
        setEnabled(!enabled);
        return enabled;
    }

    public void onEnable() {
    }

    public void onDisable() {
    }

    /** Called at the manager's tick rate, which the player can lower globally. */
    public void onTick() {
    }

    /** True for a module that acts while its key is held instead of toggling. */
    public boolean usesHoldKey() {
        return false;
    }

    public void onKeyHeld(boolean held) {
    }

    /**
     * Divides the tick rate: {@code divisor} of 2 means this module sees every
     * second client tick. Returns whether this tick is due for this module.
     */
    boolean gateTick(int divisor) {
        if (divisor <= 1) {
            return true;
        }
        tickPhase = (tickPhase + 1) % divisor;
        return tickPhase == 0;
    }

    public String getId() {
        return id;
    }

    /**
     * Declares this module's bind as a settings row. Call from the constructor
     * of a module that acts on a held key; the row is drawn by the ClickGUI in
     * the same list as every other setting.
     */
    protected Setting.Key addKeyBinding(int defaultKey) {
        keySetting = keyRow();
        keyInSettings = true;
        keySetting.setDefaultKey(defaultKey);
        keySetting.setKey(defaultKey);
        return keySetting;
    }

    /** True when the ClickGUI should show the key row for this module. */
    public boolean showsKeyInSettings() {
        return keyInSettings || key > 0;
    }

    /**
     * The key row, a view over this module's key: the poll, the config and the
     * row all read and write one number, so they cannot disagree.
     */
    public Setting.Key keyRow() {
        if (keySetting == null) {
            keySetting = new Setting.Key("key", "Key", key) {

                @Override
                public int getKey() {
                    return Module.this.key;
                }

                @Override
                public void setKey(int next) {
                    Module.this.setKey(next);
                }
            };
        }
        return keySetting;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public List<Setting> getSettings() {
        return readOnlySettings;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        if (this.favorite == favorite) {
            return;
        }
        this.favorite = favorite;
        Dirty.mark();
    }

    public int getKey() {
        return key;
    }

    public void setKey(int key) {
        if (this.key == key) {
            return;
        }
        this.key = key;
        Dirty.mark();
    }
}
