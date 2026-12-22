package com.nebula.client.ui

import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D

/**
 * One setting, drawn the same way in the ClickGUI and on the client settings
 * screen: a micro-label on the left, the control on the right.
 *
 * Clicking a row acts on it (toggle, cycle, or jump the slider); dragging a
 * number row follows the mouse. That is the whole interaction model — there is
 * no widget hierarchy underneath, which is why a setting looks identical
 * wherever it appears.
 */
object SettingsList {

    const val ROW_HEIGHT = 44

    @JvmStatic
    fun draw(
        setting: Setting,
        x: Int,
        y: Int,
        width: Int,
        mouseX: Int,
        mouseY: Int,
        dt: Float,
    ) {
        val over = contains(x, y, width, mouseX, mouseY)
        val right = x + width - 13
        val left = x + 13
        Render2D.rounded(x, y, width, ROW_HEIGHT - 5, minOf(Colors.radius, 11),
            if (over) Colors.SURFACE_HOVER else Colors.SURFACE)
        val numeric = setting is Setting.Num
        val value = if (setting is Setting.Bool) "" else setting.displayValue()
        val maxChip = minOf(width / 2, Fonts.widthScaled(value, 0.85F) + 22)
        val space = width - 36 - if (setting is Setting.Bool) 32 else maxChip
        Fonts.textScaled(Fonts.truncateScaled(setting.label, space, 0.95F),
            left, y + if (numeric) 4 else 11, Colors.TEXT, false, 0.95F)

        if (setting is Setting.Bool) {
            setting.anim = Animations.approach(setting.anim, if (setting.value) 1F else 0F, 12F, dt)
            val t = setting.anim
            Render2D.rounded(right - 30, y + 12, 30, 15, 7, Colors.mix(0xFF53596C.toInt(), Colors.accent(), t))
            Render2D.rounded(right - 28 + Math.round(15 * t), y + 14, 11, 11, 5, Colors.TEXT)
        } else if (setting is Setting.Num) {
            Fonts.rightScaled(value, right, y + 5, Colors.accentSoft(), false, 0.84F)
            val track = maxOf(1, right - left)
            val filled = Math.round(track * setting.fraction())
            Render2D.rounded(left, y + 27, track, 4, 2, Colors.BG)
            Render2D.rounded(left, y + 27, filled, 4, 2, Colors.accent())
            Render2D.rounded(left + filled - 5, y + 24, 10, 10, 5, Colors.accentSoft())
            Render2D.rounded(left + filled - 2, y + 27, 4, 4, 2, Colors.TEXT)
        } else {
            Render2D.rounded(right - maxChip, y + 8, maxChip, 23, 9, Colors.BG)
            Fonts.centeredScaled(Fonts.truncateScaled(value, maxChip - 10, 0.85F),
                right - maxChip / 2, y + 12, Colors.accentSoft(), false, 0.85F)
        }
    }

    /** A switch, at an arbitrary position; shared by every screen that shows one. */
    @JvmStatic
    fun switchPill(x: Int, y: Int, value: Float) {
        Render2D.rounded(x, y, 20, 10, 5, Colors.mix(Colors.SURFACE_HOVER, Colors.accent(), value))
        val knobX = x + 1 + Math.round(value * 10.0F)
        Render2D.rounded(knobX, y + 1, 8, 8, 4, Colors.mix(Colors.DIM, 0xFFFFFFFF.toInt(), value))
    }

    /** Draws the shared setting row at the ClickGUI's responsive text scale. */
    @JvmStatic
    fun drawScaled(
        setting: Setting,
        x: Int,
        y: Int,
        width: Int,
        mouseX: Int,
        mouseY: Int,
        dt: Float,
        scale: Float,
    ) {
        val factor = safeScale(scale)
        Render2D.push()
        try {
            Render2D.translate(x.toFloat(), y.toFloat())
            Render2D.scale(factor)
            draw(
                setting, 0, 0, maxOf(1, Math.round(width / factor)),
                Math.round((mouseX - x) / factor), Math.round((mouseY - y) / factor), dt,
            )
        } finally {
            Render2D.pop()
        }
    }

    @JvmStatic
    fun containsScaled(
        x: Int,
        y: Int,
        width: Int,
        mouseX: Int,
        mouseY: Int,
        scale: Float,
    ): Boolean {
        val factor = safeScale(scale)
        return contains(
            0, 0, maxOf(1, Math.round(width / factor)),
            Math.round((mouseX - x) / factor), Math.round((mouseY - y) / factor),
        )
    }

    @JvmStatic
    fun clickScaled(
        setting: Setting,
        x: Int,
        y: Int,
        width: Int,
        mouseX: Int,
        mouseY: Int,
        scale: Float,
    ): Boolean {
        val factor = safeScale(scale)
        return click(
            setting, 0, 0, maxOf(1, Math.round(width / factor)),
            Math.round((mouseX - x) / factor), Math.round((mouseY - y) / factor),
        )
    }

    @JvmStatic
    fun dragScaled(setting: Setting, x: Int, width: Int, mouseX: Int, scale: Float) {
        val factor = safeScale(scale)
        drag(
            setting, 0, maxOf(1, Math.round(width / factor)),
            Math.round((mouseX - x) / factor),
        )
    }

    private fun safeScale(scale: Float): Float {
        if (scale.isNaN() || scale.isInfinite()) {
            return 1.0F
        }
        return maxOf(0.25F, minOf(2.25F, scale))
    }

    @JvmStatic
    fun click(
        setting: Setting,
        x: Int,
        y: Int,
        width: Int,
        mouseX: Int,
        mouseY: Int,
    ): Boolean {
        if (!contains(x, y, width, mouseX, mouseY)) {
            return false
        }
        if (setting is Setting.Bool) {
            setting.toggle()
            return true
        }
        if (setting is Setting.Option) {
            setting.cycle()
            return true
        }
        if (setting is Setting.Num) {
            drag(setting, x, width, mouseX)
            return true
        }
        return false
    }

    @JvmStatic
    fun drag(setting: Setting, x: Int, width: Int, mouseX: Int) {
        val num = setting as? Setting.Num ?: return
        if (width <= 0) {
            return
        }
        val fraction = (mouseX - x - 13).toFloat() / maxOf(1, width - 26)
        num.setFraction(Animations.clamp01(fraction))
    }

    @JvmStatic
    fun contains(x: Int, y: Int, width: Int, mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY < y + ROW_HEIGHT - 5
    }
}
