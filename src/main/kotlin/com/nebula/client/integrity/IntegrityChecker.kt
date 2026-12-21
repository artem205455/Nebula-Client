package com.nebula.client.integrity

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nebula.client.core.Log
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

/**
 * Checks the files this client was installed with.
 *
 * Two documents can describe them, and the launcher writes the first:
 *
 * 1. `<root>/.nebula/client-files.json` — the checksum manifest that came
 *    inside the signed client package, kept by the launcher beside its record;
 * 2. `<root>/nebula-files.json` — the same document at the top of the game
 *    directory, for a copy installed by an older build.
 *
 * When neither is present but the launcher's record names a jar and a digest,
 * that digest is checked instead. If there is no record at all, the client is
 * running from a development build and says so.
 *
 * This is deliberately a plain SHA-256 pass rather than a second trust chain:
 * the launcher verified the Ed25519 signature over the client manifest and the
 * SHA-256 of the package before writing anything. What this answers is a
 * different question — "are the files on this disk still the files that were
 * installed?" — which is the one quarantine, a partial copy or a hand-edited
 * installation makes interesting.
 *
 * The check runs off the game thread, once, and is repeated when the player
 * asks for it on the client settings screen.
 */
object IntegrityChecker {

    private const val MAX_ENTRIES = 8192

    @Volatile
    private var cached: Report? = null

    @Volatile
    private var running = false

    @JvmStatic
    fun last(): Report? = cached

    @JvmStatic
    fun isRunning(): Boolean = running

    @JvmStatic
    fun refreshAsync() {
        if (running) {
            return
        }
        running = true
        val worker = Thread(
            Runnable {
                try {
                    cached = check()
                } catch (error: Throwable) {
                    cached = Report(Status.ERROR, "the check failed: $error", 0, 0)
                    Log.error("[nebula] integrity check failed", error)
                } finally {
                    running = false
                }
            },
            "nebula-integrity",
        )
        worker.isDaemon = true
        worker.start()
    }

    @JvmStatic
    fun check(): Report {
        val record = InstallRecord.discover()
            ?: return Report(
                Status.NOT_INSTALLED,
                "no installation record was found above the game directory", 0, 0,
            )

        val root = record.getRoot()
        var manifest = File(File(root, ".nebula"), "client-files.json")
        if (!manifest.isFile) {
            manifest = File(root, "nebula-files.json")
        }
        if (!manifest.isFile) {
            return checkRecordedJar(record)
        }

        try {
            val text = String(Files.readAllBytes(manifest.toPath()), Charsets.UTF_8)
            val json = JsonParser().parse(text).asJsonObject
            val filesElement = json.get("files")
            if (!json.has("files") || filesElement == null || !filesElement.isJsonArray) {
                return Report(
                    Status.MISSING_MANIFEST,
                    "the checksum manifest has no file list", 0, 0,
                )
            }

            val rootPath = root.canonicalPath
            val files: JsonArray = filesElement.asJsonArray
            var checked = 0
            var mismatched = 0
            var firstProblem: String? = null

            val count = minOf(files.size(), MAX_ENTRIES)
            for (i in 0 until count) {
                val element = files.get(i)
                if (!element.isJsonObject) {
                    continue
                }
                val entry = element.asJsonObject
                val relative = if (entry.has("path")) entry.get("path").asString else ""
                val size = if (entry.has("size")) entry.get("size").asLong else -1L
                val digest = if (entry.has("sha256")) entry.get("sha256").asString else ""

                val target = File(root, relative)
                val problem = verify(target, rootPath, size, digest)
                checked++
                if (problem != null) {
                    mismatched++
                    if (firstProblem == null) {
                        firstProblem = problem
                    }
                }
            }

            if (mismatched == 0) {
                Log.info("[nebula] integrity: {} files verified in {}", checked, rootPath)
                return Report(Status.OK, "all $checked files match", checked, 0)
            }
            Log.warn(
                "[nebula] integrity: {} of {} files differ, first: {}",
                mismatched, checked, firstProblem,
            )
            return Report(Status.MISMATCH, firstProblem, checked, mismatched)
        } catch (error: Exception) {
            Log.error("[nebula] integrity manifest could not be read", error)
            return Report(Status.ERROR, "the manifest could not be read", 0, 0)
        }
    }

    /**
     * Fallback for an installation that has a record but no checksum manifest:
     * the launcher's record names the jar and its digest, which is enough to
     * answer the same question.
     */
    private fun checkRecordedJar(record: InstallRecord): Report {
        val relative = record.getJar()
        val digest = record.getJarSha256()
        if (relative.isNullOrEmpty() || digest.isNullOrEmpty()) {
            return Report(
                Status.MISSING_MANIFEST,
                "no checksum manifest and no recorded jar digest", 0, 0,
            )
        }
        try {
            val root = record.getRoot()
            val target = File(root, relative)
            val problem = verify(target, root.canonicalPath, -1L, digest)
            if (problem == null) {
                return Report(Status.OK, "1 file verified", 1, 0)
            }
            return Report(Status.MISMATCH, problem, 1, 1)
        } catch (error: Exception) {
            Log.error("[nebula] recorded jar could not be verified", error)
            return Report(Status.ERROR, "the recorded jar could not be verified", 0, 0)
        }
    }

    /** Returns null when the file is fine, or a short description of the first problem. */
    private fun verify(target: File, rootPath: String, size: Long, digest: String?): String? {
        val canonical = target.canonicalPath
        if (canonical != rootPath && !canonical.startsWith(rootPath + File.separator)) {
            return "a manifest entry points outside the installation: " + target.name
        }
        if (!target.isFile) {
            return "missing: " + target.name
        }
        if (size >= 0L && target.length() != size) {
            return "wrong size: " + target.name
        }
        if (digest == null || digest.isEmpty()) {
            return null
        }
        val actual = sha256(target)
        return if (actual.equals(digest, ignoreCase = true)) null else "wrong checksum: " + target.name
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(file.toPath()).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) {
                    break
                }
                digest.update(buffer, 0, read)
            }
        }
        val sum = digest.digest()
        val hex = StringBuilder(sum.size * 2)
        for (i in sum.indices) {
            hex.append(Character.forDigit((sum[i].toInt() shr 4) and 0xF, 16))
            hex.append(Character.forDigit(sum[i].toInt() and 0xF, 16))
        }
        return hex.toString()
    }

    enum class Status {
        OK,
        NOT_INSTALLED,
        MISSING_MANIFEST,
        MISMATCH,
        ERROR,
    }

    /** The outcome, in words a player can act on. */
    class Report(
        val status: Status,
        val detail: String?,
        val checked: Int,
        val mismatched: Int,
    ) {

        fun summary(): String {
            return when (status) {
                Status.OK -> "$checked files verified"
                Status.MISMATCH -> "$mismatched of $checked files differ"
                Status.MISSING_MANIFEST -> "no checksum manifest"
                Status.NOT_INSTALLED -> "not an installed copy"
                else -> "check failed"
            }
        }
    }
}
