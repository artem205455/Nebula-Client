package com.nebula.client.modules.hud

import com.nebula.client.core.Client
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Glyphs
import com.nebula.client.rendering.Render2D

object HudText {
    private fun inset() = if (Client.get().config().interfaceSettings().hudIcons()) 21 else 5
    private fun measure(text: String) = Client.get().optimizations().width(text)

    fun width(label: String, value: String) = inset() + (if (label.isEmpty()) 0 else measure(label) + 13) + measure(value) + 5

    fun draw(label: String, value: String, x: Int, y: Int, shadow: Boolean) {
        val start = x + inset()
        if (start - x > 5) {
            val glyph = when (label) {
                "Speed", "HP" -> "performance"
                "Armor", "Food", "Chunk" -> "block"
                "Tool" -> "utility"
                "Items", "XP", "Effects" -> "modules"
                "PING" -> "signal"
                "SERVER" -> "server"
                "DIR", "Biome" -> "compass"
                "", "XYZ" -> "crosshair"
                "CPS" -> "mouse"
                "RAM" -> "chip"
                else -> "clock"
            }
            Glyphs.draw(glyph, x + 3, y + 1, 15, Colors.accentSoft())
        }
        if (label.isEmpty()) {
            Fonts.text(value, start, y, Colors.TEXT, shadow)
            return
        }
        Fonts.text(label, start, y, Colors.accentSoft(), false)
        val divider = start + measure(label) + 6
        Render2D.rounded(divider, y + 3, 1, 10, 0, Colors.alpha(Colors.TEXT, 96))
        Fonts.text(value, divider + 7, y, Colors.TEXT, shadow)
    }

    fun singleWidth(text: String) = inset() + measure(text) + 5

    fun drawSingle(text: String, x: Int, y: Int, color: Int, shadow: Boolean) {
        val gap = inset()
        if (gap > 5) Glyphs.draw("monitor", x + 3, y + 1, 15, Colors.accentSoft())
        Fonts.text(text, x + gap, y, color, shadow)
    }
}
