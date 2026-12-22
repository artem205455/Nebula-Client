package com.nebula.client.rendering

import dev.xavier.stein.loader.api.Render

object BrandMark {
    @JvmStatic
    fun draw(x: Float, y: Float, size: Float) {
        if (size > 0F) Render.image("nebula:textures/logo.png", x, y, size, size)
    }
}
