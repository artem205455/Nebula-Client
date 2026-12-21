package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The local clock, because a HUD is read at a glance and a clock is a glance. */
class TimeModule : HudModule("time", "Clock", "The local time.", 16, 130) {

    private val format =
        add(Setting.Option("format", "Format", arrayOf("24h", "12h")))
    private val seconds = add(Setting.Bool("seconds", "Seconds", false))

    private val clock24 = SimpleDateFormat("HH:mm", Locale.ROOT)
    private val clock24s = SimpleDateFormat("HH:mm:ss", Locale.ROOT)
    private val clock12 = SimpleDateFormat("h:mm a", Locale.ROOT)
    private val clock12s = SimpleDateFormat("h:mm:ss a", Locale.ROOT)
    private val sample = Date()

    private var text = ""

    override fun onTick() {
        sample.setTime(System.currentTimeMillis())
        val meridian = format.index == 1
        if (seconds.value) {
            text = (if (meridian) clock12s else clock24s).format(sample)
        } else {
            text = (if (meridian) clock12 else clock24).format(sample)
        }
    }

    override fun getWidth(): Int {
        val widest: String
        if (format.index == 1) {
            widest = if (seconds.value) "12:59:59 PM" else "12:59 PM"
        } else {
            widest = if (seconds.value) "23:59:59" else "23:59"
        }
        return HudText.width("TIME", widest)
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.draw("TIME", text, x, y, shadow())
    }
}
