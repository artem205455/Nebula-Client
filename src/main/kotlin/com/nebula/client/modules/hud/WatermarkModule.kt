package com.nebula.client.modules.hud

import com.nebula.client.core.Brand
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.BrandMark
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D

/**
 * The wordmark, top-left by default.
 *
 * It is the installer's own lockup: the short product name in uppercase
 * micro-label style, underlined with the accent. What it carries is the
 * player's: the mark, the client version and a short line of their own text,
 * each switchable, so the corner says as much or as little as they want.
 */
class WatermarkModule : HudModule(
    "watermark", "Watermark", "The Nebula lockup in the corner of the screen.", 16, 16,
) {

    private val mark = add(Setting.Bool("mark", "Draw the mark", true))
    private val version = add(Setting.Bool("version", "Client version", false))
    private val underline = add(Setting.Bool("underline", "Accent underline", true))
    private val extra = add(Setting.Text("extra", "Extra text", ""))

    override fun getWidth(): Int {
        val mark = markWidth()
        return mark + Math.round(textWidth(label()) * 1.10F)
    }

    override fun getHeight(): Int {
        return 22
    }

    override fun renderHud(x: Int, y: Int) {
        var cursor = x
        if (mark.value) {
            BrandMark.draw(cursor.toFloat(), y.toFloat(), 18.0F)
            cursor += 24
        }
        val label = label()
        Fonts.textScaled(label, cursor, y + 2, Colors.TEXT, shadow(), 1.10F)
        if (underline.value) {
            Render2D.rounded(
                cursor, y + 18, maxOf(2, Math.round(textWidth(label) * 1.10F)), 2, 1,
                Colors.accent(),
            )
        }
    }

    private fun markWidth(): Int {
        // BrandMark is drawn at 18px and reserves 24px before the wordmark.
        return if (mark.value) 24 else 0
    }

    private fun label(): String {
        val text = StringBuilder(Fonts.uppercase(Brand.SHORT_NAME))
        if (version.value) {
            text.append(' ').append(Brand.VERSION)
        }
        if (extra.value.isNotEmpty()) {
            text.append(' ').append(extra.value)
        }
        return text.toString()
    }
}
