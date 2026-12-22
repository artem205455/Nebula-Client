package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import net.minecraft.client.Minecraft
import net.minecraft.client.network.NetHandlerPlayClient

/** Measures the current connection or single-player session with a monotonic clock. */
class SessionTimeModule : HudModule(
    "session-time", "Session time", "Time since this game session started.", 16, 108,
) {
    private var connection: NetHandlerPlayClient? = null
    private var started = 0L
    private var seconds = -1L
    private var text = "00:00"

    override fun onTick() {
        val current = Minecraft.getMinecraft().netHandler
        val now = System.nanoTime()
        if (current !== connection) {
            connection = current
            started = now
            seconds = -1L
        }
        val elapsed = if (current == null) 0L else (now - started) / 1_000_000_000L
        if (elapsed == seconds) return
        seconds = elapsed
        val minutes = (elapsed / 60 % 60).toString().padStart(2, '0')
        val remainder = (elapsed % 60).toString().padStart(2, '0')
        text = if (elapsed >= 3600) "${elapsed / 3600}:$minutes:$remainder" else "$minutes:$remainder"
    }

    override fun onDisable() {
        connection = null
        seconds = -1L
        text = "00:00"
    }

    override fun getWidth(): Int = HudText.width("SESSION", text)

    override fun getHeight(): Int = 18

    override fun renderHud(x: Int, y: Int) = HudText.draw("SESSION", text, x, y, shadow())
}
