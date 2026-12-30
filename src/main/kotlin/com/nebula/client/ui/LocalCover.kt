package com.nebula.client.ui

import dev.xavier.stein.loader.api.Render
import java.io.File
import java.util.concurrent.CompletableFuture
import javax.imageio.ImageIO

/** One optional, locally chosen PNG shared with the launcher. No network access. */
internal object LocalCover {
    private data class Frame(val w: Int, val h: Int, val pixels: IntArray)
    private var pending: CompletableFuture<Frame?>? = CompletableFuture.supplyAsync {
        val root = System.getenv("LOCALAPPDATA") ?: return@supplyAsync null
        val file = File(root, "Nebula/Client.png").takeIf { it.isFile } ?: File(root, "Nebula/Backdrop.png")
        if (file.length() !in 1L..16777216L) return@supplyAsync null
        try {
            ImageIO.createImageInputStream(file)?.use { input ->
                val reader = ImageIO.getImageReadersByFormatName("png").next()
                try {
                    reader.input = input
                    val w = reader.getWidth(0)
                    val h = reader.getHeight(0)
                    if (w !in 1..4096 || h !in 1..2160) return@use null
                    Frame(w, h, reader.read(0).getRGB(0, 0, w, h, null, 0, w))
                } finally { reader.dispose() }
            }
        } catch (e: java.io.IOException) {
            System.err.println("Nebula backdrop: " + e.javaClass.simpleName)
            null
        }
    }.exceptionally { error -> System.err.println("Nebula backdrop: " + error.javaClass.simpleName); null }
    private var texture: Render.Texture? = null
    private var ratio = 1F
    fun draw(width: Int, height: Int): Boolean {
        val job = pending
        if (job != null && job.isDone) {
            pending = null
            val frame = job.getNow(null) ?: return false
            ratio = frame.w.toFloat() / frame.h
            texture = Render.texture(frame.w, frame.h).also {
                it.set(0, 0, frame.w, frame.h, frame.pixels, 0)
                it.smooth(true)
            }
        }
        val image = texture ?: return false
        val w = maxOf(width.toFloat(), height * ratio)
        val h = w / ratio
        image.draw((width - w) / 2, (height - h) / 2, w, h, 0F, 0F, 1F, 1F, -1)
        return true
    }
}
