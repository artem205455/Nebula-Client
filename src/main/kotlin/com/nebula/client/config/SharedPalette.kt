package com.nebula.client.config

import com.nebula.client.core.Log
import java.io.File
import java.io.IOException

/** Palette selections are shared by the game and launcher for this game directory. */
internal class SharedPalette(private val file: File, private val settings: InterfaceSettings) {
    private var applied = 0
    private var nextPoll = 0L

    fun load() {
        applied = settings.paletteIndex()
        val shared = read()
        if (shared != null) apply(shared)
        else if (!file.exists()) persist(applied)
    }

    fun tick() {
        val now = System.nanoTime()
        if (settings.paletteIndex() != applied) {
            publish()
            nextPoll = now + POLL_NANOS
        } else if (now >= nextPoll) {
            nextPoll = now + POLL_NANOS
            read()?.let(::apply)
        }
    }

    fun publish() {
        val chosen = settings.paletteIndex()
        if (chosen != applied) {
            persist(chosen)
            applied = chosen
        }
    }

    private fun apply(index: Int) {
        applied = index
        settings.useSharedPalette(index)
    }

    private fun read(): Int? = try {
        if (!file.isFile || file.length() > 32) null else {
            val id = ConfigFiles.read(file).trim()
            IDS.indexOf(id).takeIf { it >= 0 }
        }
    } catch (_: IOException) {
        null
    }

    private fun persist(index: Int) {
        try {
            ConfigFiles.writeAtomically(file, IDS[index] + "\n")
        } catch (error: IOException) {
            Log.warn("[nebula] shared palette could not be saved: {}", error.message)
        }
    }

    private companion object {
        val IDS = arrayOf("nebula", "deep", "soft", "iris", "mint", "rose")
        const val POLL_NANOS = 500_000_000L
    }
}
