package com.nebula.client.ui

import dev.xavier.stein.loader.api.Render
import java.util.concurrent.CompletableFuture
import javax.imageio.ImageIO

/** The built-in menu landscape, decoded once off the render thread. */
internal object LocalCover {
    private data class Frame(val w: Int, val h: Int, val pixels: IntArray)
    private var pending: CompletableFuture<Frame?>? = CompletableFuture.supplyAsync {
        LocalCover::class.java.getResourceAsStream("/assets/nebula/textures/menu-cover.png")?.use { stream ->
            val image = ImageIO.read(stream) ?: return@use null
            Frame(image.width, image.height, image.getRGB(0, 0, image.width, image.height, null, 0, image.width))
        }
    }.exceptionally { null }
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
