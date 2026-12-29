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
class PingModule : HudModule("ping", "Ping", "Round-trip time to the server.", 16, 86) {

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
        if (format.index == 1) {
            text = "Ping $ping"
        } else if (format.index == 2) {
            text = ping.toString()
        } else {
            text = "$ping ms"
        }
    }

    override fun getWidth(): Int {
        return maxOf(HudText.width("PING", text), HudText.width("PING", if (format.index == 2) "8888" else "Ping 8888"))
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.draw("PING", text, x, y, shadow())
    }
}
