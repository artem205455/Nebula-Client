package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import net.minecraft.client.Minecraft

/**
 * The server being played on, by the name the player knows it by or by the
 * address it answers on — their choice, and singleplayer is named as
 * singleplayer rather than left blank.
 */
class ServerModule : HudModule(
    "server", "Server", "The address of the current server.", 16, 108,
) {

    private val show =
        add(Setting.Option("show", "Show", arrayOf("Address", "Name", "Both")))

    private var text = ""

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        if (mc.thePlayer == null) {
            text = ""
            return
        }
        val data = mc.getCurrentServerData()
        if (data == null) {
            text = "Singleplayer"
            return
        }
        val address = data.serverIP ?: "Singleplayer"
        val name = if (data.serverName == null || data.serverName.isEmpty()) {
            address
        } else {
            data.serverName
        }
        if (show.index == 1) {
            text = name
        } else if (show.index == 2 && address != name) {
            text = "$name  $address"
        } else {
            text = address
        }
    }

    override fun getWidth(): Int {
        return HudText.width("SERVER", text)
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.draw("SERVER", text, x, y, shadow())
    }
}
