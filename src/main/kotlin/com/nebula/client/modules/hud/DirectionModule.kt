package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import net.minecraft.client.Minecraft
import kotlin.math.roundToInt

/** Reads only the local player's facing, the same direction shown by the debug screen. */
class DirectionModule : HudModule(
    "direction", "Direction", "Your current compass heading.", 16, 86,
) {
    private val showDegrees = add(Setting.Bool("degrees", "Show degrees", true))

    private fun heading(): String {
        val yaw = Minecraft.getMinecraft().thePlayer?.rotationYaw ?: 180F
        if (!yaw.isFinite()) return "N"
        val degrees = ((yaw + 180F) % 360F + 360F) % 360F
        val point = POINTS[((degrees + 22.5F) / 45F).toInt() % POINTS.size]
        return if (showDegrees.value) "$point  ${degrees.roundToInt() % 360}°" else point
    }

    override fun getWidth(): Int = HudText.width("DIR", if (showDegrees.value) "NW  359°" else "NW")

    override fun getHeight(): Int = 18

    override fun renderHud(x: Int, y: Int) = HudText.draw("DIR", heading(), x, y, shadow())

    private companion object {
        val POINTS = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    }
}
