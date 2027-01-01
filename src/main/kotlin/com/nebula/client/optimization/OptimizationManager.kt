package com.nebula.client.optimization

import com.nebula.client.rendering.Fonts
import java.util.HashMap

/**
 * The client's performance switches, and the only place that knows what they
 * are currently set to.
 *
 * Both optimisations are invisible: neither changes how the game plays, and
 * neither writes to a vanilla setting, so a crash cannot leave the game in a
 * modified state. What they do is measured and described in the modules that
 * turn them on.
 */
class OptimizationManager {

    private val widths = HashMap<String, Int>()

    private var hudCaching = false
    private var aggressiveHud = false
    private var tickDivisor = 1

    /** Hides the HUD while the debug screen is open; the HUD optimizer owns it. */
    private var debugSkip = false

    fun isHudCaching(): Boolean = hudCaching

    fun isAggressiveHud(): Boolean = aggressiveHud

    fun setAggressiveHud(aggressive: Boolean) {
        aggressiveHud = aggressive
    }

    fun setHudCaching(hudCaching: Boolean) {
        this.hudCaching = hudCaching
        if (!hudCaching) {
            widths.clear()
        }
    }

    fun getTickDivisor(): Int = tickDivisor

    fun setTickDivisor(tickDivisor: Int) {
        this.tickDivisor = if (tickDivisor < 1) 1 else tickDivisor
    }

    fun isDebugSkip(): Boolean = debugSkip

    fun setDebugSkip(debugSkip: Boolean) {
        this.debugSkip = debugSkip
    }

    /**
     * String width, cached while HUD caching is on. A HUD element measures its
     * own text every frame; caching turns that into one lookup per distinct
     * string instead of one glyph pass per frame.
     */
    fun width(text: String?): Int {
        if (text == null || text.isEmpty()) {
            return 0
        }
        if (!hudCaching) {
            return Fonts.width(text)
        }
        val cached = widths[text]
        if (cached != null) {
            return cached
        }
        val measured = Fonts.width(text)
        if (widths.size >= WIDTH_CACHE_LIMIT) {
            widths.clear()
        }
        widths[text] = measured
        return measured
    }

    /** A short line for the settings screen. */
    fun describe(): String {
        val text = StringBuilder()
        text.append(if (hudCaching) "HUD cache on" else "HUD cache off")
        if (aggressiveHud) text.append(", aggressive HUD fast path")
        text.append(", ticks at ").append(20 / (if (tickDivisor < 1) 1 else tickDivisor)).append(" Hz")
        return text.toString()
    }

    private companion object {
        /** Above this many cached widths the table is dropped; a HUD has far fewer strings. */
        private const val WIDTH_CACHE_LIMIT = 512
    }
}
