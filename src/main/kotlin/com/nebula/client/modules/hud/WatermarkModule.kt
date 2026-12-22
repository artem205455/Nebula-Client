package com.nebula.client.modules.hud

import com.nebula.client.core.Brand
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Fonts
import com.nebula.client.rendering.Render2D

class WatermarkModule : HudModule(
    "watermark", "Watermark", "Custom text and client version.", 16, 16,
) {

    private val version = add(Setting.Bool("version", "Client version", false))
    private val underline = add(Setting.Bool("underline", "Accent underline", true))
    private val extra = add(Setting.Text("extra", "Extra text", ""))

    override fun getWidth(): Int {
        return Math.round(textWidth(label()) * 1.10F)
    }

    override fun getHeight(): Int {
        return 22
    }

    override fun renderHud(x: Int, y: Int) {
        val cursor = x
        val label = label()
        Fonts.textScaled(label, cursor, y + 2, Colors.TEXT, shadow(), 1.10F)
        if (underline.value) {
            Render2D.rounded(
                cursor, y + 18, maxOf(2, Math.round(textWidth(label) * 1.10F)), 2, 1,
                Colors.accent(),
            )
        }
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
