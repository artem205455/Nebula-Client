package com.nebula.client.ui

import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D

/**
 * The installer's button: a flat surface with a hairline, or the one accent
 * gradient on the screen that actually moves the flow forward.
 */
class NebulaButton(
    private val label: String,
    private val action: Runnable,
) {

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

    fun draw(mouseX: Int, mouseY: Int, dt: Float) {
        val over = enabled && contains(mouseX, mouseY)
        hover = Animations.approach(hover, if (over) 1.0F else 0.0F, 8.0F, dt)

        val fill = if (primary) {
            Colors.mix(Colors.accentStrong(), Colors.accent(), hover)
        } else {
            Colors.mix(Colors.SURFACE, Colors.SURFACE_HOVER, hover)
        }
        val border = if (primary) {
            Colors.accentSoft()
        } else {
            Colors.mix(Colors.LINE, Colors.alpha(Colors.accent(), 0x88), hover)
        }
        Render2D.panel(x, y, width, height, 4, fill, border)

        val textColour = if (!enabled) {
            Colors.DIM
        } else if (primary) {
            0xFFFFFFFF.toInt()
        } else {
            Colors.mix(Colors.DIM, Colors.TEXT, hover)
        }
        Fonts.centered(label, x + (width / 2), y + ((height - 8) / 2), textColour, false)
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
