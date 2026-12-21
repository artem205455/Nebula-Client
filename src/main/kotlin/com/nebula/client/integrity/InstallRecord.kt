package com.nebula.client.integrity

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nebula.client.core.Log
import java.io.File
import java.nio.file.Files
import net.minecraft.client.Minecraft

/**
 * What the launcher put on disk, read back.
 *
 * The launcher installs and updates this jar, so it is the launcher's record
 * that matters: `<game dir>/.nebula/client.json`, holding the version, the jar
 * and its SHA-256. The installer's older record (`.nebula/install.json`) is
 * still understood, because a copy installed by an earlier build should keep
 * working rather than report "not installed".
 *
 * Discovery is a search, not a guess: the game directory and the folders this
 * jar lives in are tried, a few levels up, for a folder holding either
 * record. A development run has neither and therefore reports "not installed",
 * which is the truth.
 */
class InstallRecord private constructor(
    private val root: File,
    private val product: String,
    private val version: String,
    private val channel: String,
    private val sha256: String,
    private val entrypoint: String,
    private val installerVersion: String,
    private val installedAt: String,
    private val jar: String,
    private val jarSha256: String,
    private val source: String,
) {

    /** The record for the running installation, or null when there is none. */
    fun getRoot(): File = root

    fun getProduct(): String = product

    fun getVersion(): String = version

    fun getChannel(): String = channel

    fun getSha256(): String = sha256

    fun getEntrypoint(): String = entrypoint

    fun getInstallerVersion(): String = installerVersion

    fun getInstalledAt(): String = installedAt

    /** The jar this build was installed as, relative to the game directory. */
    fun getJar(): String = jar

    /** The digest the launcher recorded for that jar. */
    fun getJarSha256(): String = jarSha256

    /** "launcher" or "installer", for the settings screen. */
    fun getSource(): String = source

    companion object {
        private const val JAR_DEPTH = 4
        private const val GAME_DEPTH = 3

        /** The record for the running installation, or null when there is none. */
        @JvmStatic
        fun discover(): InstallRecord? {
            val root = findRoot() ?: return null
            val fromLauncher = readLauncherRecord(root)
            if (fromLauncher != null) {
                return fromLauncher
            }
            return readInstallerRecord(root)
        }

        private fun findRoot(): File? {
            val game = Minecraft.getMinecraft().mcDataDir
            if (game != null) {
                val found = searchUp(game, GAME_DEPTH)
                if (found != null) {
                    return found
                }
            }
            val jarDirectory = jarDirectory()
            if (jarDirectory != null) {
                return searchUp(jarDirectory, JAR_DEPTH)
            }
            return null
        }

        private fun searchUp(start: File, depth: Int): File? {
            var current: File? = start
            for (i in 0..depth) {
                val directory = current ?: return null
                val metadata = File(directory, ".nebula")
                if (File(metadata, "client.json").isFile ||
                    File(metadata, "install.json").isFile
                ) {
                    return directory
                }
                current = directory.parentFile
            }
            return null
        }

        private fun jarDirectory(): File? {
            try {
                val domain = InstallRecord::class.java.getProtectionDomain() ?: return null
                val source = domain.getCodeSource() ?: return null
                val location = File(source.getLocation().toURI())
                return if (location.isDirectory) location else location.parentFile
            } catch (error: Exception) {
                return null
            }
        }

        /** `<root>/.nebula/client.json` — written by Nebula Launcher. */
        private fun readLauncherRecord(root: File): InstallRecord? {
            val record = File(File(root, ".nebula"), "client.json")
            if (!record.isFile) {
                return null
            }
            try {
                val text = String(Files.readAllBytes(record.toPath()), Charsets.UTF_8)
                val json = JsonParser().parse(text).asJsonObject
                return InstallRecord(
                    root,
                    string(json, "product"),
                    string(json, "version"),
                    string(json, "channel"),
                    string(json, "sha256"),
                    "Nebula.exe",
                    string(json, "launcherVersion"),
                    string(json, "installedAt"),
                    string(json, "jar"),
                    string(json, "jarSha256"),
                    "launcher",
                )
            } catch (error: Exception) {
                Log.error("[nebula] the launcher's client record could not be read", error)
                return null
            }
        }

        /** `<root>/.nebula/install.json` — written by an older Nebula Installer. */
        private fun readInstallerRecord(root: File): InstallRecord? {
            val record = File(File(root, ".nebula"), "install.json")
            if (!record.isFile) {
                return null
            }
            try {
                val text = String(Files.readAllBytes(record.toPath()), Charsets.UTF_8)
                val json = JsonParser().parse(text).asJsonObject
                return InstallRecord(
                    root,
                    string(json, "product"),
                    string(json, "version"),
                    string(json, "channel"),
                    string(json, "sha256"),
                    string(json, "entrypoint"),
                    string(json, "installerVersion"),
                    string(json, "installedAt"),
                    "",
                    "",
                    "installer",
                )
            } catch (error: Exception) {
                Log.error("[nebula] the installation record could not be read", error)
                return null
            }
        }

        private fun string(json: JsonObject, key: String): String {
            val element = json.get(key)
            return if (json.has(key) && element != null && !element.isJsonNull) {
                element.asString
            } else {
                ""
            }
        }
    }
}
