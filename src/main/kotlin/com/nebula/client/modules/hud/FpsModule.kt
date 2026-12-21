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

    private var text = ""

    override fun onTick() {
        val value = Client.get().frames().fps()
        if (format.index == 1) {
            text = "FPS $value"
        } else if (format.index == 2) {
            text = value.toString()
        } else {
            text = "$value FPS"
        }
    }

    override fun getWidth(): Int {
        val widest = if (format.index == 1) "FPS 9999" else if (format.index == 2) "9999" else "9999 FPS"
        return HudText.singleWidth(widest)
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.drawSingle(text, x, y, Colors.TEXT, shadow())
    }
}
