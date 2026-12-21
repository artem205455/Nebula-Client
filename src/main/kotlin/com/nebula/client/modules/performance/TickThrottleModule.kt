package com.nebula.client.modules.performance

import com.nebula.client.core.Client
import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting

/**
 * Runs module logic below the game's tick rate.
 *
 * Every HUD element formats its text in a tick rather than in a frame, so the
 * cost this removes is real: at 5 Hz a clock or a ping figure is formatted
 * four times a second instead of twenty, and the numbers still look live.
 */
class TickThrottleModule : Module(
    "tickthrottle", "Tick throttle", Category.PERFORMANCE,
    "Runs module logic less often than the game ticks.",
) {

    private val rate =
        add(Setting.Option("rate", "Module rate", arrayOf("20 Hz", "10 Hz", "5 Hz")))

    init {
        rate.changed(Runnable { apply() })
    }

    override fun onEnable() {
        apply()
    }

    override fun onDisable() {
        Client.get().optimizations().setTickDivisor(1)
    }

    private fun apply() {
        val divisor = DIVISORS[minOf(rate.index, DIVISORS.size - 1)]
        Client.get().optimizations().setTickDivisor(if (isEnabled()) divisor else 1)
    }

    private companion object {
        private val DIVISORS = intArrayOf(1, 2, 4)
    }
}
