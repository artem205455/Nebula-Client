package com.nebula.client.modules.hud

import com.nebula.client.core.Client
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Colors

/**
 * Frames per second.
 *
 * The number is built once per tick, not once per frame: the HUD draws the
 * cached string, which is the whole point of `TickThrottle`. The format is
 * the player's — the bare number, "59 FPS" or "FPS 59" — because the element
 * is read at a glance and which glance it serves is not the same for everyone.
 */
class FpsModule : HudModule(
    "fps", "FPS", "Frames per second, measured by the client.", 16, 42,
) {

    private val format =
        add(Setting.Option("format", "Format", arrayOf("59 FPS", "FPS 59", "59")))

    private var lastFormat = -1
    private var value = -1
    private var text = "— FPS"

    override fun onTick() {
        val sample = Client.get().frames().fps()
        if (sample == value && lastFormat == format.index) return
        value = sample
        lastFormat = format.index
        val digits = if (value > 0) value.toString() else "—"
        text = formatted(digits)
    }

    private fun formatted(digits: String) = when (format.index) {
        1 -> "FPS $digits"
        2 -> digits
        else -> "$digits FPS"
    }

    override fun getWidth(): Int = maxOf(
        HudText.singleWidth(text),
        HudText.singleWidth(when (format.index) { 1 -> "FPS 8888"; 2 -> "8888"; else -> "8888 FPS" }),
    )

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.drawSingle(text, x, y, Colors.TEXT, shadow())
    }
}
