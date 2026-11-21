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
 * screen, a file, or a Forge event. Everything it reacts to arrives through the
 * client's bus or through the manager's tick, which keeps a module small and
 * makes the whole set testable and loadable in any order.</p>
 */
public abstract class Module {

    private final String id;
    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting> settings = new ArrayList<Setting>();

    /** The client's bus, so a module can listen without touching Forge. */
    protected final EventBus events;

    private boolean enabled;
    private int key;
    private int tickPhase;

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
        return Collections.unmodifiableList(settings);
    }

    public boolean isEnabled() {
        return enabled;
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
