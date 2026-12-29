package com.nebula.client.modules.hud

import com.nebula.client.core.Client
import com.nebula.client.core.MouseClicks
import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting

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

    override fun getWidth(): Int {
        return maxOf(HudText.width(title(), text()), HudText.width(title(), "888"))
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.draw(title(), text(), x, y, shadow())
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
