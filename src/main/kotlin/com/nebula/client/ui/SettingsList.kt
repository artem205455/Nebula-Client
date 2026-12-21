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

    const val ROW_HEIGHT = 22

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

        if (setting is Setting.Bool) {
            setting.anim = Animations.approach(
                setting.anim, if (setting.value) 1.0F else 0.0F, 12.0F, dt,
            )
            label(setting.label, x, y)
            switchPill(x + width - 20, y + 6, setting.anim)
            return
        }

        if (setting is Setting.Num) {
            label(setting.label, x, y)
            Fonts.right(
                setting.displayValue(), x + width, y + 2,
                if (over) Colors.TEXT else Colors.DIM, false,
            )
            Render2D.rect(x, y + 16, width, 3, Colors.LINE)
            val filled = maxOf(1, (width * setting.fraction()).toInt())
            Render2D.horizontalGradient(
                x, y + 16, filled, 3, Colors.accentStrong(), Colors.accent(),
            )
            return
        }

        label(setting.label, x, y)
        val value = setting.displayValue()
        val chipWidth = Fonts.width(value) + 10
        val chipX = (x + width) - chipWidth
        Render2D.rect(
            chipX, y + 2, chipWidth, 12,
            if (over) Colors.SURFACE_HOVER else Colors.SURFACE,
        )
        Fonts.centered(
            value, chipX + (chipWidth / 2), y + 4,
            if (over) Colors.TEXT else Colors.DIM, false,
        )
    }

    private fun label(text: String, x: Int, y: Int) {
        Fonts.label(text, x, y + 3, Colors.DIM)
    }

    /** A switch, at an arbitrary position; shared by every screen that shows one. */
    @JvmStatic
    fun switchPill(x: Int, y: Int, value: Float) {
        Render2D.rect(x, y, 20, 10, Colors.mix(Colors.SURFACE, Colors.accent(), value))
        Render2D.outline(x, y, 20, 10, Colors.mix(Colors.LINE, Colors.accentSoft(), value))
        val knobX = x + 1 + Math.round(value * 10.0F)
        Render2D.rect(knobX, y + 1, 8, 8, Colors.mix(Colors.DIM, 0xFFFFFFFF.toInt(), value))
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
        val fraction = (mouseX - x).toFloat() / width
        num.setFraction(Animations.clamp01(fraction))
    }

    @JvmStatic
    fun contains(x: Int, y: Int, width: Int, mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + ROW_HEIGHT
    }
}
