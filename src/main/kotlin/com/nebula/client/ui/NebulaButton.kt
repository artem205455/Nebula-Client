package com.nebula.client.ui

import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Glyphs
import com.nebula.client.rendering.Render2D

/**
 * The installer's button: a flat surface with a hairline, or the one accent
 * gradient on the screen that actually moves the flow forward.
 */
class NebulaButton(
    private val label: String,
    private val action: Runnable,
) {

    private val icon = when (label) {
        "Singleplayer" -> "play"
        "Multiplayer" -> "world"
        "Modules" -> "modules"
        "Profiles" -> "user"
        "Interface" -> "utility"
        "Options" -> "gear"
        "Loader mods" -> "block"
        "Quit game" -> "exit"
        "Done" -> "check"
        else -> null
    }
    private var x = 0
    private var y = 0
    private var width = 0
    private var height = 24
    private var primary = false
    private var enabled = true
    private var hover = 0.0F

    fun at(x: Int, y: Int, width: Int): NebulaButton {
        this.x = x
        this.y = y
        this.width = width
        return this
    }

    fun height(height: Int): NebulaButton {
        this.height = height
        return this
    }

    fun primary(): NebulaButton {
        primary = true
        return this
    }

    fun enabled(enabled: Boolean): NebulaButton {
        this.enabled = enabled
        return this
    }

    fun getX(): Int = x

    fun getY(): Int = y

    fun getWidth(): Int = width

    fun getHeight(): Int = height

    private var menuTile = false

    fun menuTile(): NebulaButton = apply { menuTile = true }

    fun draw(mouseX: Int, mouseY: Int, dt: Float) {
        val over = enabled && contains(mouseX, mouseY)
        hover = Animations.approach(hover, if (over) 1.0F else 0.0F, 8.0F, dt)

        val fill = if (primary) Colors.mix(Colors.accentSoft(), Colors.TEXT, hover)
            else Colors.scaleAlpha(Colors.SURFACE_HOVER, hover)
        if (menuTile) {
            val surface = if (primary) fill else Colors.mix(Colors.SURFACE, Colors.SURFACE_HOVER, hover)
            val border = if (primary) Colors.accentSoft()
                else Colors.mix(Colors.LINE, Colors.alpha(Colors.accentSoft(), 125), hover)
            Render2D.panel(x, y, width, height, minOf(9, height / 3), surface, border)
        } else if (primary || hover > 0.01F) {
            Render2D.rounded(x, y, width, height, 3, fill)
        }
        val textColour = if (!enabled) Colors.DIM else if (primary) Colors.BG else Colors.TEXT
        val symbol = if (icon != null && width >= 80 && height >= 18) minOf(17, height - 6) else 0
        val inset = if (symbol > 0) symbol + 6 else 0
        val textWidth = width - 12 - inset
        val fit = textWidth.toFloat() / Fonts.width(label).coerceAtLeast(1)
        val scale = minOf(0.94F, fit.coerceAtLeast(0.68F), (height - 4).coerceAtLeast(1) / Fonts.HEIGHT.toFloat())
        val title = Fonts.truncateScaled(label, textWidth, scale)
        val textY = y + ((height - Fonts.HEIGHT * scale) / 2).toInt()
        if (symbol > 0) {
            Glyphs.draw(icon, x + 7, y + (height - symbol) / 2, symbol,
                if (primary) Colors.BG else if (icon == "exit") Colors.DANGER else Colors.accentSoft())
            Fonts.textScaled(title, x + 6 + inset, textY, textColour, false, scale)
        } else Fonts.centeredScaled(title, x + width / 2, textY, textColour, false, scale)
    }

    fun click(mouseX: Int, mouseY: Int): Boolean {
        if (!enabled || !contains(mouseX, mouseY)) {
            return false
        }
        action.run()
        return true
    }

    fun contains(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
    }
}
