package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import com.nebula.client.modules.setting.Setting
import java.util.Locale

/**
 * Heap in use, the number that actually explains a stutter — and the shape
 * that explains it fastest: what is used, what is left, or how much of the
 * heap that is.
 */
class MemoryModule : HudModule("memory", "Memory", "Java heap in use.", 16, 152) {

    private val show =
        add(Setting.Option("show", "Show", arrayOf("Used", "Used / total", "Used %")))

    private var text = ""

    override fun onTick() {
        val runtime = Runtime.getRuntime()
        val used = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val total = runtime.totalMemory() / (1024L * 1024L)
        val percent = if (total <= 0L) 0 else ((used * 100L) / total).toInt()
        if (show.index == 1) {
            text = "$used / $total MB"
        } else if (show.index == 2) {
            text = String.format(Locale.ROOT, "%d%%", percent)
        } else {
            text = "$used MB"
        }
    }

    override fun getWidth(): Int {
        return HudText.width("RAM", text)
    }

    override fun getHeight(): Int {
        return 18
    }

    override fun renderHud(x: Int, y: Int) {
        HudText.draw("RAM", text, x, y, shadow())
    }
}
