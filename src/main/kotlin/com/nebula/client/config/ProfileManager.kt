package com.nebula.client.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nebula.client.core.Brand
import com.nebula.client.core.Client
import com.nebula.client.core.Dirty
import com.nebula.client.core.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Collections
import java.util.Date
import java.util.Locale

/**
 * Named snapshots of the module set: which modules are on, how they are set,
 * and where the HUD elements sit.
 *
 * A profile is one file under `config/nebula/profiles`. Saving captures the
 * live state; loading applies it back. The active name is remembered in
 * `settings.json`, so the client comes back the way it was left.
 */
class ProfileManager {

    private val directory: File = File(Client.get().config().directory(), "profiles")
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    private var activeName = "default"

    fun directory(): File = directory

    fun list(): List<String> {
        val names = ArrayList<String>()
        val files = directory.listFiles()
        if (files == null) {
            return names
        }
        for (file in files) {
            val name = file.name
            if (file.isFile && name.endsWith(".json")) {
                names.add(name.substring(0, name.length - 5))
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER)
        return names
    }

    fun getActiveName(): String = activeName

    fun setActiveName(name: String?) {
        val sane = sanitise(name)
        activeName = sane ?: "default"
    }

    fun save(rawName: String?): Boolean {
        val name = sanitise(rawName) ?: return false
        try {
            val root = JsonObject()
            root.addProperty("name", name)
            root.addProperty("client", Brand.VERSION)
            root.addProperty(
                "savedAt",
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).format(Date()),
            )
            root.add("modules", ModuleState.write())
            ConfigFiles.writeAtomically(File(directory, "$name.json"), gson.toJson(root))
            activeName = name
            Dirty.mark()
            Log.info("[nebula] profile saved: {}", name)
            return true
        } catch (error: IOException) {
            Log.error("[nebula] profile could not be saved: $name", error)
            return false
        }
    }

    fun load(name: String?): Boolean {
        val sane = sanitise(name) ?: return false
        val file = File(directory, "$sane.json")
        if (!file.isFile) {
            return false
        }
        try {
            val root = JsonParser().parse(ConfigFiles.read(file)).asJsonObject
            ModuleState.apply(root.getAsJsonObject("modules"))
            activeName = sane
            Dirty.mark()
            Log.info("[nebula] profile loaded: {}", sane)
            return true
        } catch (error: Exception) {
            Log.error("[nebula] profile could not be read: $sane", error)
            return false
        }
    }

    fun delete(name: String?): Boolean {
        val sane = sanitise(name) ?: return false
        val file = File(directory, "$sane.json")
        val deleted = file.isFile && file.delete()
        if (deleted) {
            if (sane == activeName) {
                activeName = "default"
            }
            Dirty.mark()
            Log.info("[nebula] profile deleted: {}", sane)
        }
        return deleted
    }

    companion object {
        private const val MAX_NAME = 32

        /**
         * A profile name becomes a file name, so it is restricted to letters,
         * digits, spaces, dashes and underscores. Anything else would be a
         * path, and a path from the UI has no business being one.
         */
        @JvmStatic
        fun sanitise(raw: String?): String? {
            if (raw == null) {
                return null
            }
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > MAX_NAME) {
                return null
            }
            for (i in trimmed.indices) {
                val c = trimmed[i]
                val allowed = c.isLetterOrDigit() || c == ' ' || c == '-' || c == '_'
                if (!allowed) {
                    return null
                }
            }
            return trimmed
        }
    }
}
