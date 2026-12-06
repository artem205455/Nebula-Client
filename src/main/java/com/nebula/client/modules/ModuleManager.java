package com.nebula.client.modules;

import com.nebula.client.core.Client;
import com.nebula.client.modules.hud.CoordinatesModule;
import com.nebula.client.modules.hud.CpsModule;
import com.nebula.client.modules.hud.FpsModule;
import com.nebula.client.modules.hud.KeystrokesModule;
import com.nebula.client.modules.hud.MemoryModule;
import com.nebula.client.modules.hud.PingModule;
import com.nebula.client.modules.hud.ServerModule;
import com.nebula.client.modules.hud.TimeModule;
import com.nebula.client.modules.hud.WatermarkModule;
import com.nebula.client.modules.performance.HudOptimizerModule;
import com.nebula.client.modules.performance.TickThrottleModule;
import com.nebula.client.modules.utility.ChatTimestampsModule;
import com.nebula.client.modules.visual.ZoomModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;

/**
 * Every module, in one list, plus the two loops that drive them: a tick and a
 * key poll.
 *
 * <p>Registration order is ClickGUI order within a category, so it is the order
 * a player reads.</p>
 */
public final class ModuleManager {

    /** Modules that are on before anything has been saved. */
    private static final String[] ENABLED_BY_DEFAULT = {
        "watermark", "fps", "coordinates", "zoom", "hudoptimizer"
    };

    private final List<Module> modules = new ArrayList<Module>();
    private final List<Module> readOnlyModules = Collections.unmodifiableList(modules);
    private final Map<String, Module> byId = new HashMap<String, Module>();
    private final Map<Category, List<Module>> byCategory =
            new EnumMap<Category, List<Module>>(Category.class);
    private final Map<Category, List<Module>> readOnlyByCategory =
            new EnumMap<Category, List<Module>>(Category.class);
    private final Set<Integer> heldKeys = new HashSet<Integer>();

    private List<HudModule> hudModules;

    public ModuleManager() {
        for (Category category : Category.values()) {
            List<Module> categoryModules = new ArrayList<Module>();
            byCategory.put(category, categoryModules);
            readOnlyByCategory.put(category, Collections.unmodifiableList(categoryModules));
        }

        register(new WatermarkModule());
        register(new FpsModule());
        register(new CoordinatesModule());
        register(new PingModule());
        register(new ServerModule());
        register(new TimeModule());
        register(new MemoryModule());
        register(new KeystrokesModule());
        register(new CpsModule());

        register(new ZoomModule());

        register(new ChatTimestampsModule());

        register(new HudOptimizerModule());
        register(new TickThrottleModule());

        for (int i = 0; i < ENABLED_BY_DEFAULT.length; i++) {
            Module module = byId.get(ENABLED_BY_DEFAULT[i]);
            if (module != null) {
                module.setEnabled(true);
            }
        }
    }

    /**
     * Binds the one key a first launch needs. Applied only when there is no
     * settings file yet: after that, a cleared key stays cleared instead of
     * being re-bound behind the player's back.
     */
    public void applyFirstRunDefaults() {
        Module zoom = byId.get("zoom");
        if (zoom != null) {
            zoom.setKey(Keyboard.KEY_C);
        }
    }

    private void register(Module module) {
        modules.add(module);
        byId.put(module.getId(), module);
        byCategory.get(module.getCategory()).add(module);
        hudModules = null;
    }

    public List<Module> all() {
        return readOnlyModules;
    }

    public List<Module> in(Category category) {
        return readOnlyByCategory.get(category);
    }

    public int size() {
        return modules.size();
    }

    public int count(Category category) {
        List<Module> found = byCategory.get(category);
        return found == null ? 0 : found.size();
    }

    public Module byId(String id) {
        return byId.get(id);
    }

    public List<HudModule> hud() {
        if (hudModules == null) {
            List<HudModule> found = new ArrayList<HudModule>();
            for (int i = 0; i < modules.size(); i++) {
                Module module = modules.get(i);
                if (module instanceof HudModule) {
                    found.add((HudModule) module);
                }
            }
            hudModules = found;
        }
        return hudModules;
    }

    /** One client tick, throttled if the player asked for that. */
    public void tick() {
        int divisor = Math.max(1, Client.get().optimizations().getTickDivisor());
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            if (!module.isEnabled()) {
                continue;
            }
            if (module.gateTick(divisor)) {
                module.onTick();
            }
        }
    }

    /**
     * Module keys. A press toggles; a module that acts while held (zoom) is told
     * about the press and the release instead. Nothing fires while a screen has
     * the keyboard, so typing in the ClickGUI cannot switch a module on.
     */
    public void pollKeys() {
        Minecraft mc = Minecraft.getMinecraft();
        boolean screenOpen = mc.currentScreen != null;

        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            int key = module.getKey();
            if (key <= 0 || key >= Keyboard.KEYBOARD_SIZE) {
                continue;
            }
            Integer boxed = Integer.valueOf(key);
            boolean down = !screenOpen && Keyboard.isKeyDown(key);
            boolean wasDown = heldKeys.contains(boxed);

            if (down && !wasDown) {
                heldKeys.add(boxed);
                if (module.usesHoldKey()) {
                    if (module.isEnabled()) {
                        module.onKeyHeld(true);
                    }
                } else {
                    module.toggle();
                }
            } else if (!down && wasDown) {
                heldKeys.remove(boxed);
                if (module.usesHoldKey()) {
                    module.onKeyHeld(false);
                }
            }
        }
    }
}
