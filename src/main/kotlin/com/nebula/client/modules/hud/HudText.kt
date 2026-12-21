package com.nebula.client.modules.hud

import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D
import java.util.Locale

/** Shared text-only HUD typography: quiet label, blue divider, readable value. */
object HudText {

    private const val SCALE = 1.0F
    private const val GAP = 7

    @JvmStatic
    fun width(label: String, value: String): Int {
        return Fonts.widthScaled(label.uppercase(Locale.ROOT), SCALE) +
            GAP + 2 + GAP + Fonts.widthScaled(value, SCALE)
    }

    @JvmStatic
    fun draw(label: String, value: String, x: Int, y: Int, shadow: Boolean) {
        val caption = label.uppercase(Locale.ROOT)
        Fonts.textScaled(caption, x, y, Colors.DIM, shadow, SCALE)
        val dividerX = x + Fonts.widthScaled(caption, SCALE) + GAP
        Render2D.rounded(dividerX, y + 3, 2, 8, 1, Colors.accentSoft())
        Fonts.textScaled(value, dividerX + GAP + 2, y, Colors.TEXT, shadow, SCALE)
    }

    @JvmStatic
    fun singleWidth(text: String): Int {
        return 8 + Fonts.widthScaled(text, SCALE)
    }

    @JvmStatic
    fun drawSingle(text: String, x: Int, y: Int, color: Int, shadow: Boolean) {
        Render2D.rounded(x, y + 3, 2, 8, 1, Colors.accent())
        Fonts.textScaled(text, x + 8, y, color, shadow, SCALE)
    }
}
