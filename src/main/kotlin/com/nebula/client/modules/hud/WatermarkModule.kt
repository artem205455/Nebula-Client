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

    private val mark = add(Setting.Bool("mark", "Brand mark", false))
    private val version = add(Setting.Bool("version", "Client version", false))
    private val underline = add(Setting.Bool("underline", "Accent underline", false))
    private val extra = add(Setting.Text("extra", "Extra text", ""))

    override fun getWidth(): Int {
        return 12 + (if (mark.value) 20 else 0) + Fonts.widthScaled(label(), 1F)
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        if (mark.value) com.nebula.client.rendering.BrandMark.draw(x + 5F, y + 1F, 16F)
        val cursor = x + 6 + if (mark.value) 20 else 0
        val label = label()
        Fonts.textScaled(label, cursor, y, Colors.TEXT, shadow(), 1F)
        if (underline.value) {
            Render2D.rounded(
                cursor, y + 16, maxOf(2, Fonts.width(label)), 1, 0,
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
