package com.nebula.client.modules.hud

import com.nebula.client.modules.setting.Setting

/** Cache the parsed value, including after a profile loads settings from disk. */
internal class HudColor(id: String, label: String, default: String) {
    val setting = Setting.Text(id, "$label hex (#RRGGBB)", default)
    private var lastValue: String? = null
    private var rgb: Int? = null

    fun argb(fallback: Int): Int {
        val value = setting.value
        if (value != lastValue) {
            lastValue = value
            val hex = value.removePrefix("#")
            rgb = hex.takeIf { it.length == 6 && it.all { digit -> digit.digitToIntOrNull(16) != null } }
                ?.toIntOrNull(16)
        }
        return rgb?.or(0xFF000000.toInt()) ?: fallback
    }
}
