package com.nebula.client.rendering

import dev.xavier.stein.loader.api.Render

/** Eight columns, four rows. Each icon costs a single textured quad. */
object Glyphs {
    const val SIZE = 12
    private val cells = mapOf(
        "modules" to 0,
        "hud" to 1,
        "visual" to 2,
        "utility" to 3,
        "performance" to 4,
        "wave" to 5,
        "monitor" to 6,
        "crosshair" to 7,
        "signal" to 8,
        "server" to 9,
        "clock" to 10,
        "chip" to 11,
        "keyboard" to 12,
        "magnifier" to 13,
        "mouse" to 14,
        "bolt" to 15,
        "gear" to 16,
        "pencil" to 17,
        "bookmark" to 18,
        "user" to 19,
        "world" to 20,
        "block" to 21,
        "exit" to 22,
        "compass" to 23,
        "play" to 24,
        "close" to 25,
        "back" to 26,
        "check" to 27,
        "star" to 28,
        "dot" to 29,
        "all" to 0, "search" to 13, "eye" to 2, "speed" to 4,
    )

    @JvmStatic
    fun draw(id: String?, x: Int, y: Int, colour: Int) = draw(id, x, y, SIZE, colour)

    @JvmStatic
    fun draw(id: String?, x: Int, y: Int, size: Int, colour: Int) {
        if (size <= 0) return
        val index = cells[id] ?: 29
        val u = (index % 8) / 8F
        val v = (index / 8) / 4F
        Render.image("nebula:textures/icons.png", x.toFloat(), y.toFloat(),
            size.toFloat(), size.toFloat(), u, v, u + 0.125F, v + 0.25F, colour)
    }
}
