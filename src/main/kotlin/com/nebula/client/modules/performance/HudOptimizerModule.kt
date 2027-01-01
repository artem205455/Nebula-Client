package com.nebula.client.modules.performance

import com.nebula.client.core.Client
import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting

/**
 * Two changes, both invisible:
 *
 * 1. string widths are cached, so a HUD element that measures its own text
 *    every frame costs one table lookup instead of one glyph pass;
 * 2. the HUD is not drawn while the debug screen (F3) is open, where it is
 *    unreadable anyway and the frame budget is already under pressure.
 *
 * Both are switches in the module's own settings rather than fixed behaviour,
 * so the player decides which of the two they want. Neither touches a vanilla
 * setting, so disabling the module restores the previous behaviour exactly.
 */
class HudOptimizerModule : Module(
    "hudoptimizer", "HUD optimizer", Category.PERFORMANCE,
    "Caches text widths and skips HUD drawing while the debug screen is open.",
) {

    private val cache = add(Setting.Bool("cache", "Cache text widths", true))
    private val debugSkip =
        add(Setting.Bool("debugSkip", "Hide HUD on the debug screen", true))
    private val aggressive = add(Setting.Bool("aggressive", "Aggressive HUD fast path", true))

    init {
        cache.changed(Runnable { apply() })
        debugSkip.changed(Runnable { apply() })
        aggressive.changed(Runnable { apply() })
    }

    override fun onEnable() {
        apply()
    }

    override fun onDisable() {
        Client.get().optimizations().setHudCaching(false)
        Client.get().optimizations().setDebugSkip(false)
        Client.get().optimizations().setAggressiveHud(false)
    }

    private fun apply() {
        Client.get().optimizations().setHudCaching(isEnabled() && cache.value)
        Client.get().optimizations().setDebugSkip(isEnabled() && debugSkip.value)
        Client.get().optimizations().setAggressiveHud(isEnabled() && aggressive.value)
    }
}
