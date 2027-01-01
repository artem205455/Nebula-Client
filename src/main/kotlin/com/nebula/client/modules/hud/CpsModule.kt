package com.nebula.client.modules.hud

import com.nebula.client.core.Client
import com.nebula.client.core.MouseClicks
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Render2D
import org.lwjgl.input.Mouse

internal fun cpsRainbow(): Int {
    val phase = (System.nanoTime() / 1_000_000L % 4000L).toFloat() / 4000F
    return java.awt.Color.HSBtoRGB(phase, 0.70F, 0.82F)
}

/**
 * Clicks per second, counted by the client's one shared counter.
 *
 * Every module that cares how fast the player clicks reads the same number:
 * the counter lives on the client, is sampled on the frame and the tick, and
 * counts the real up-to-down edges of the left and right mouse buttons inside
 * a sliding one-second window. Which of the two buttons — or both — the
 * element shows is the player's choice.
 */
class CpsModule(private val keys: KeystrokesModule) : HudModule("cps", "CPS", "Clicks per second.", 16, 174) {

    override fun onEnable() = keys.syncSeparate(true)
    override fun onDisable() = keys.syncSeparate(false)

    private val mode =
        add(Setting.Option("mode", "Buttons", arrayOf("Both", "Left", "Right")))
    private val label = add(Setting.Bool("label", "Label", true))

    private val customFill = add(Setting.Bool("customFill", "Custom background", false))
    private val restingFill = add(Setting.Option("restFill", "Background color", arrayOf("Night", "Violet", "Slate", "Custom")))
    private val pressedFill = add(Setting.Option("pressFill", "Pressed background", arrayOf("Violet", "Slate", "RGB", "Custom")))
    private val restingHex = HudColor("restFillHex", "Background", "#141020").also { add(it.setting) }
    private val pressedHex = HudColor("pressFillHex", "Pressed background", "#8351E8").also { add(it.setting) }
    private val opacity = add(Setting.Num("fillOpacity", "Background opacity %", 70.0, 0.0, 100.0, 1.0))
    private val radius = add(Setting.Num("fillRadius", "Corner radius", 7.0, 0.0, 9.0, 1.0))

    override fun usesHudPlate() = !customFill.value

    override fun getWidth(): Int {
        return maxOf(HudText.width(title(), text()), HudText.width(title(), "888"))
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        val caption = title()
        val value = text()
        if (customFill.value) {
            val down = Mouse.isCreated() &&
                ((mode.index != 2 && Mouse.isButtonDown(0)) || (mode.index != 1 && Mouse.isButtonDown(1)))
            val fill = if (down) when (pressedFill.index) {
                1 -> 0xFF37415D.toInt()
                2 -> cpsRainbow()
                3 -> pressedHex.argb(Colors.accentStrong())
                else -> Colors.accentStrong()
            } else when (restingFill.index) {
                1 -> 0xFF251840.toInt()
                2 -> 0xFF252D40.toInt()
                3 -> restingHex.argb(Colors.BG)
                else -> Colors.BG
            }
            Render2D.rounded(x, y, maxOf(HudText.width(caption, value), HudText.width(caption, "888")),
                getHeight(), radius.int, Colors.alpha(fill, Math.round(opacity.float * 2.55F)))
        }
        HudText.draw(caption, value, x, y, shadow())
    }

    private fun title() = if (label.value) "CPS" else ""

    private fun text(): String {
        val value: Int
        if (mode.index == 1) {
            value = Client.get().clicks().count(MouseClicks.LEFT)
        } else if (mode.index == 2) {
            value = Client.get().clicks().count(MouseClicks.RIGHT)
        } else {
            value = Client.get().clicks().total()
        }
        return value.toString()
    }
}
