package com.nebula.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nebula.client.core.Client;
import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;

/**
 * The JSON shape of a module set, shared by {@code settings.json} and by a
 * profile, so a profile is the same document as the live settings and can be
 * written or read by the same code.
 *
 * <pre>
 * "modules": {
 *   "fps": { "enabled": true, "key": 0, "x": 4, "y": 18,
 *            "settings": { "shadow": true } }
 * }
 * </pre>
 */
final class ModuleState {

    private ModuleState() {
    }

    static JsonObject write() {
        JsonObject modules = new JsonObject();
        for (Module module : Client.get().modules().all()) {
            modules.add(module.getId(), write(module));
        }
        return modules;
    }

    static JsonObject write(Module module) {
        JsonObject entry = new JsonObject();
        entry.addProperty("enabled", Boolean.valueOf(module.isEnabled()));
        entry.addProperty("key", Integer.valueOf(module.getKey()));
        entry.addProperty("favorite", Boolean.valueOf(module.isFavorite()));
        if (module instanceof HudModule) {
            HudModule hud = (HudModule) module;
            entry.addProperty("x", Integer.valueOf(hud.getX()));
            entry.addProperty("y", Integer.valueOf(hud.getY()));
            entry.addProperty("scale", Float.valueOf(hud.getScale()));
        }
        JsonObject settings = new JsonObject();
        for (Setting setting : module.getSettings()) {
            settings.add(setting.getId(), setting.save());
        }
        entry.add("settings", settings);
        return entry;
    }

    static void apply(JsonObject modules) {
        if (modules == null) {
            return;
        }
        for (Module module : Client.get().modules().all()) {
            JsonElement element = modules.get(module.getId());
            if (element != null && element.isJsonObject()) {
                apply(module, element.getAsJsonObject());
            }
        }
    }

    static void apply(Module module, JsonObject entry) {
        if (entry.has("enabled")) {
            module.setEnabled(entry.get("enabled").getAsBoolean());
        }
        if (entry.has("key")) {
            module.setKey(entry.get("key").getAsInt());
        }
        if (entry.has("favorite")) {
            module.setFavorite(entry.get("favorite").getAsBoolean());
        }
        if (module instanceof HudModule) {
            HudModule hud = (HudModule) module;
            if (entry.has("x")) {
                hud.setX(entry.get("x").getAsInt());
            }
            if (entry.has("y")) {
                hud.setY(entry.get("y").getAsInt());
            }
            if (entry.has("scale")) {
                hud.setScale(entry.get("scale").getAsFloat());
            }
        }
        JsonElement settingsElement = entry.get("settings");
        if (settingsElement == null || !settingsElement.isJsonObject()) {
            return;
        }
        JsonObject settings = settingsElement.getAsJsonObject();
        for (Setting setting : module.getSettings()) {
            JsonElement value = settings.get(setting.getId());
            if (value != null) {
                // A value that does not fit its setting is ignored by load(),
                // which leaves the previous (default) value in place.
                setting.load(value);
            }
        }
    }
}
