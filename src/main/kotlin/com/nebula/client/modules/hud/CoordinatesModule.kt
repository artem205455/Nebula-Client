package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import java.util.Locale
import net.minecraft.client.Minecraft

/**
 * The player's block position by default. Decimal precision shows the exact
 * position. Which axes are shown, how many decimals they carry and whether
 * the axis letters are spelled out are settings, because a coordinates element
 * that shows only what it happens to show is a wider element than the player
 * asked for.
 */
class CoordinatesModule : HudModule(
    "coordinates", "Coordinates", "X, Y and Z of the player.", 16, 64,
) {

    private val showX = add(Setting.Bool("x", "Axis X", true))
    private val showY = add(Setting.Bool("y", "Axis Y", true))
    private val showZ = add(Setting.Bool("z", "Axis Z", true))
    private val decimals =
        add(Setting.Option("decimals", "Decimals", arrayOf("0", "1", "2")))
    private val axes = add(Setting.Bool("axes", "Axis letters", true))

    private var text = ""

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        if (player == null) {
            text = ""
            return
        }
        val places = decimals.index
        val pattern = if (places == 0) null else "%.${places}f"
        val row = StringBuilder()
        append(row, showX.value, "X", pattern, player.posX)
        append(row, showY.value, "Y", pattern, player.posY)
        append(row, showZ.value, "Z", pattern, player.posZ)
        text = row.toString()
    }

    private fun append(
        row: StringBuilder,
        show: Boolean,
        axis: String,
        pattern: String?,
        value: Double,
    ) {
        if (!show) {
            return
        }
        if (row.length > 0) {
            row.append("  ")
        }
        if (axes.value) {
            row.append(axis).append(' ')
        }
        if (pattern == null) row.append(kotlin.math.floor(value).toInt())
        else row.append(String.format(Locale.ROOT, pattern, value))
    }

    override fun getWidth(): Int {
        return HudText.width(if (axes.value) "" else "XYZ", text)
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.draw(if (axes.value) "" else "XYZ", text, x, y, shadow())
    }
}
