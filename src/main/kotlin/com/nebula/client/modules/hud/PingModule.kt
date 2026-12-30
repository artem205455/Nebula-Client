package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import net.minecraft.client.Minecraft

/**
 * Round-trip time reported by the server, zero in singleplayer.
 *
 * Not being on a server is a state worth showing honestly: the element can
 * say "Offline" rather than an empty line where a number used to be, and the
 * format of the number itself is the player's choice.
 */
class PingModule : HudModule("ping", "Ping", "Round-trip time to the server.", 108, 12) {

    private val format =
        add(Setting.Option("format", "Format", arrayOf("59 ms", "Ping 59", "59")))
    private val offline = add(Setting.Bool("offline", "Show when offline", true))

    private var text = ""

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        val connection = mc.getNetHandler()
        if (player == null || connection == null) {
            text = if (offline.value) "Offline" else ""
            return
        }
        val info = connection.getPlayerInfo(player.getUniqueID())
        val ping = if (info == null) 0 else info.getResponseTime()
        text = if (format.index == 0) "$ping ms" else ping.toString()
    }

    private fun caption() = if (format.index == 1) "PING" else "Ping"

    override fun getWidth(): Int {
        return maxOf(HudText.width(caption(), text), HudText.width(caption(), if (format.index != 0) "8888" else "8888 ms"))
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.draw(caption(), text, x, y, shadow())
    }
}
