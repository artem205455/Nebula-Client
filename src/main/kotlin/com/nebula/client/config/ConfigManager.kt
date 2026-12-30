package com.nebula.client.config

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.core.Dirty
import com.nebula.client.core.Log
import com.nebula.client.modules.setting.Setting
import java.io.File
import java.io.IOException
import net.minecraft.client.Minecraft

/**
 * Settings on disk, written at most every couple of seconds.
 *
 * Layout, under the game directory the launcher chose:
 *
 * ```
 * config/nebula/settings.json          modules, HUD positions, interface, active profile
 * config/nebula/profiles/<name>.json    one saved profile each
 * ```
 *
 * The launcher's default game directory is the installation folder, so these
 * files usually sit inside it. That is safe because a Nebula package never
 * contains `config/`: an update replaces the files it carries and deletes
 * nothing, so a profile is never a target — see `docs/INSTALL-LAYOUT.md`.
 */
class ConfigManager {

    private val directory: File
    private val file: File
    private val palette: SharedPalette
    private val interfaceSettings = InterfaceSettings()

    private var dirtySince = -1L

    init {
        val gameDirectory = Minecraft.getMinecraft().mcDataDir
        directory = File(File(gameDirectory, "config"), "nebula")
        file = File(directory, "settings.json")
        palette = SharedPalette(File(directory, "palette.txt"), interfaceSettings)
    }

    fun directory(): File = directory

    fun settingsFile(): File = file

    /** True before the first save: nothing has been configured yet. */
    fun isFirstRun(): Boolean = !file.isFile

    fun interfaceSettings(): InterfaceSettings = interfaceSettings

    fun load() {
        if (!file.isFile) {
            palette.load()
            Log.info("[nebula] no settings yet, starting from defaults")
            return
        }
        try {
            val root = JsonParser().parse(ConfigFiles.read(file)).asJsonObject

            if (root.has("schema")) {
                val schema = root.get("schema").asInt
                if (schema > Brand.CONFIG_SCHEMA) {
                    Log.warn(
                        "[nebula] settings.json is schema {} but this build understands {};" +
                            " unknown values are ignored",
                        schema,
                        Brand.CONFIG_SCHEMA,
                    )
                }
            }

            ModuleState.apply(root.getAsJsonObject("modules"))

            val interfaceJson = root.getAsJsonObject("interface")
            if (interfaceJson != null) {
                for (setting in interfaceSettings.getSettings()) {
                    val value = interfaceJson.get(setting.id)
                    if (value != null) {
                        setting.load(value)
                    }
                }
            }
            interfaceSettings.applyAccent()
            interfaceSettings.applyFont()

            if (root.has("activeProfile")) {
                Client.get().profiles().setActiveName(root.get("activeProfile").asString)
            }
            Log.info("[nebula] settings loaded from {}", file.absolutePath)
        } catch (error: Exception) {
            Log.error("[nebula] settings.json could not be read; using defaults", error)
        }
        palette.load()
        // Loading is not an edit; there is nothing to write back.
        Dirty.consume()
    }

    /** Debounced autosave, called from the client tick. */
    fun tick() {
        palette.tick()
        if (!Dirty.isDirty()) {
            dirtySince = -1L
            return
        }
        val now = System.currentTimeMillis()
        if (dirtySince < 0L) {
            dirtySince = now
            return
        }
        if (now - dirtySince >= SAVE_DELAY_MS) {
            dirtySince = -1L
            save()
        }
    }

    /** Writes now, for a change that must survive closing the game immediately. */
    fun flush() {
        save()
    }

    fun save() {
        palette.publish()
        try {
            val root = JsonObject()
            root.addProperty("schema", Brand.CONFIG_SCHEMA)
            root.addProperty("client", Brand.VERSION)
            root.addProperty("activeProfile", Client.get().profiles().getActiveName())
            root.add("modules", ModuleState.write())

            val interfaceJson = JsonObject()
            for (setting in interfaceSettings.getSettings()) {
                interfaceJson.add(setting.id, setting.save())
            }
            root.add("interface", interfaceJson)

            ConfigFiles.writeAtomically(file, root.toString())
            Dirty.consume()
        } catch (error: IOException) {
            Log.error("[nebula] settings could not be saved to " + file.absolutePath, error)
        }
    }

    private companion object {
        private const val SAVE_DELAY_MS = 2000L
    }
}
