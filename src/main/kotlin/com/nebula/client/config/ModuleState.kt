package com.nebula.client.config

import com.google.gson.JsonObject
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting

/**
 * The JSON shape of a module set, shared by `settings.json` and by a profile,
 * so a profile is the same document as the live settings and can be written or
 * read by the same code.
 *
 * ```
 * "modules": {
 *   "fps": { "enabled": true, "key": 0, "x": 4, "y": 18,
 *            "settings": { "shadow": true } }
 * }
 * ```
 */
object ModuleState {

    @JvmStatic
    fun write(): JsonObject {
        val modules = JsonObject()
        for (module in com.nebula.client.core.Client.get().modules().all()) {
            modules.add(module.getId(), write(module))
        }
        return modules
    }

    @JvmStatic
    fun write(module: Module): JsonObject {
        val entry = JsonObject()
        entry.addProperty("enabled", module.isEnabled())
        entry.addProperty("key", module.getKey())
        entry.addProperty("favorite", module.isFavorite())
        if (module is HudModule) {
            entry.addProperty("x", module.getX())
            entry.addProperty("y", module.getY())
            entry.addProperty("scale", module.getScale())
        }
        val settings = JsonObject()
        for (setting in module.getSettings()) {
            settings.add(setting.id, setting.save())
        }
        entry.add("settings", settings)
        return entry
    }

    @JvmStatic
    fun apply(modules: JsonObject?) {
        if (modules == null) {
            return
        }
        for (module in com.nebula.client.core.Client.get().modules().all()) {
            val element = modules.get(module.getId())
            if (element != null && element.isJsonObject) {
                apply(module, element.asJsonObject)
            }
        }
        val registry = com.nebula.client.core.Client.get().modules()
        (registry.byId("keystrokes") as? com.nebula.client.modules.hud.KeystrokesModule)
            ?.syncSeparate(registry.byId("cps")?.isEnabled() == true)
    }

    @JvmStatic
    fun apply(module: Module, entry: JsonObject) {
        if (entry.has("enabled")) {
            module.setEnabled(entry.get("enabled").asBoolean)
        }
        if (entry.has("key")) {
            module.setKey(entry.get("key").asInt)
        }
        if (entry.has("favorite")) {
            module.setFavorite(entry.get("favorite").asBoolean)
        }
        if (module is HudModule) {
            if (entry.has("x")) {
                module.setX(entry.get("x").asInt)
            }
            if (entry.has("y")) {
                module.setY(entry.get("y").asInt)
            }
            if (entry.has("scale")) {
                module.setScale(entry.get("scale").asFloat)
            }
        }
        val settingsElement = entry.get("settings")
        if (settingsElement == null || !settingsElement.isJsonObject) {
            return
        }
        val settings = settingsElement.asJsonObject
        if (module is com.nebula.client.modules.hud.KeystrokesModule && !settings.has("display")) {
            val old = settings.get("cps")
            module.display.load(com.google.gson.JsonPrimitive(
                if (old != null && old.isJsonPrimitive && !old.asBoolean) "Disabled" else "Integrated"))
        }
        for (setting in module.getSettings()) {
            val value = settings.get(setting.id)
            if (value != null) {
                // A value that does not fit its setting is ignored by load(),
                // which leaves the previous (default) value in place.
                setting.load(value)
            }
        }
    }
}
