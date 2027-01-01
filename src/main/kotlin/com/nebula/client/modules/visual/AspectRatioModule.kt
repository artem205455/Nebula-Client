package com.nebula.client.modules.visual

import com.nebula.client.core.Client
import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting

class AspectRatioModule : Module(
    "aspectratio", "Aspect Ratio", Category.VISUAL,
    "Stretch the 3D view while keeping the HUD and menus at native proportions.",
) {
    private val ratio = add(Setting.Option("ratio", "Aspect ratio",
        arrayOf("4:3", "16:10", "16:9", "21:9", "Custom")))
    private val horizontal = add(Setting.Num("horizontal", "Custom width", 4.0, 1.0, 32.0, 1.0))
    private val vertical = add(Setting.Num("vertical", "Custom height", 3.0, 1.0, 32.0, 1.0))

    private fun ratio(): Float = when (ratio.index) {
        0 -> 4F / 3F
        1 -> 16F / 10F
        2 -> 16F / 9F
        3 -> 21F / 9F
        else -> (horizontal.float / vertical.float).coerceIn(0.5F, 4F)
    }

    companion object {
        @JvmStatic
        fun projectionWidth(nativeWidth: Int, nativeHeight: Int): Int {
            val client = Client.get()
            if (!client.bootstrapped() || nativeHeight <= 0) return nativeWidth
            val module = client.modules().byId("aspectratio") as? AspectRatioModule ?: return nativeWidth
            return if (module.isEnabled()) Math.round(nativeHeight * module.ratio()) else nativeWidth
        }
    }
}
