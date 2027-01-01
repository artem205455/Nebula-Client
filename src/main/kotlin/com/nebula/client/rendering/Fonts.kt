package com.nebula.client.rendering

import dev.xavier.stein.loader.api.Render
import dev.xavier.stein.loader.api.Typeface
import java.util.HashMap
import java.util.Locale
import java.util.function.ToIntFunction

/** Measures and draws the selected GUI face through Stein GFX. */
object Fonts {

    /** The line height, in scaled GUI pixels; the layouts are designed for it. */
    const val HEIGHT = 18

    /** The two faces, in the order Client settings offers them. */
    @JvmField
    val NAMES: Array<String> = arrayOf("Nebula font", "Minecraft font")

    /** Above this many measured strings the tables are dropped; a HUD is far smaller. */
    private const val CACHE_LIMIT = 512

    /** The game's font is drawn at 1.8x so it matches the interface line height. */
    private const val GAME_FONT_SCALE = 1.8F

    private val FACE = Typeface.TEXT
    private const val FACE_SIZE = 16.0F

    private val widths = HashMap<String, Int>()
    private val truncated = HashMap<String, String>()
    private val scaledWidths = HashMap<String, Int>()

    private var nebula = true

    /** Selects the face; called from Client settings, and on start from the file. */
    @JvmStatic
    fun useNebula(value: Boolean) {
        if (nebula == value) {
            return
        }
        nebula = value
        widths.clear()
        truncated.clear()
        scaledWidths.clear()
    }

    @JvmStatic
    fun isNebula(): Boolean = nebula

    /** Width of one string at scale 1.0 of the chosen face. */
    private fun baseWidth(text: String?): Int {
        if (text == null || text.isEmpty()) {
            return 0
        }
        if (nebula) {
            if (InterfaceFont.supports(text)) return InterfaceFont.width(text)
            return Math.round(Render.textWidth(text, FACE, FACE_SIZE))
        }
        return Math.round(Render.textWidth(text) * GAME_FONT_SCALE)
    }

    @JvmStatic
    fun width(text: String?): Int {
        if (text == null || text.isEmpty()) {
            return 0
        }
        val cached = widths[text]
        if (cached != null) {
            return cached
        }
        val measured = baseWidth(text)
        if (widths.size >= CACHE_LIMIT) {
            widths.clear()
            scaledWidths.clear()
        }
        widths[text] = measured
        return measured
    }

    @JvmStatic
    fun text(text: String?, x: Int, y: Int, color: Int) {
        text(text, x, y, color, false)
    }

    @JvmStatic
    fun text(text: String?, x: Int, y: Int, color: Int, shadow: Boolean) {
        drawAt(text, x, y, color, shadow, 1.0F)
    }

    /** Draws one line at [scale] relative to the 18-pixel interface size. */
    private fun drawAt(
        text: String?,
        x: Int,
        y: Int,
        color: Int,
        shadow: Boolean,
        scale: Float,
    ) {
        if (text == null || text.isEmpty()) {
            return
        }
        if (nebula) {
            val uiScale = safeScale(scale)
            if (InterfaceFont.supports(text)) {
                if (shadow) InterfaceFont.draw(text, x + 1, y + 1, shadowOf(color), uiScale)
                InterfaceFont.draw(text, x, y, color, uiScale)
                return
            }
            val factor = FACE_SIZE * uiScale
            val baseline = y - 2.0F * uiScale
            if (shadow) {
                Render.text(
                    text, (x + 1).toFloat(), baseline + 1,
                    shadowOf(color), FACE, factor,
                )
            }
            Render.text(text, x.toFloat(), baseline, color, FACE, factor)
            return
        }
        val factor = GAME_FONT_SCALE * safeScale(scale)
        Render.push()
        try {
            Render.translate(x.toFloat(), y.toFloat())
            Render.scale(factor)
            Render.text(text, 0.0F, 0.0F, color, shadow)
        } finally {
            Render.pop()
        }
    }

    @JvmStatic
    fun centered(text: String?, centerX: Int, y: Int, color: Int, shadow: Boolean) {
        text(text, centerX - (width(text) / 2), y, color, shadow)
    }

    @JvmStatic
    fun right(text: String?, rightX: Int, y: Int, color: Int, shadow: Boolean) {
        text(text, rightX - width(text), y, color, shadow)
    }

    /** The installer's label style: small, spaced out, never shouting. */
    @JvmStatic
    fun label(text: String?, x: Int, y: Int, color: Int) {
        text(uppercase(text), x, y, color, false)
    }

    /**
     * Fits text into a width, with an ellipsis: a long path must not spill out
     * of a panel. The measurement is passed in so the rule is checked without
     * a renderer.
     */
    @JvmStatic
    fun truncate(text: String?, maxWidth: Int, measure: ToIntFunction<String>): String? {
        if (text == null) {
            return null
        }
        if (maxWidth <= 0) {
            // An empty budget cannot hold the text: returning the whole string
            // here is what let a title spill past its switch on a narrow card.
            return ""
        }
        if (measure.applyAsInt(text) <= maxWidth) {
            return text
        }
        val ellipsis = "..."
        if (measure.applyAsInt(ellipsis) > maxWidth) return ""
        val builder = StringBuilder()
        for (i in text.indices) {
            if (measure.applyAsInt(builder.toString() + text[i] + ellipsis) > maxWidth) {
                break
            }
            builder.append(text[i])
        }
        return builder.append(ellipsis).toString()
    }

    /** Fits text into a width, with an ellipsis. */
    @JvmStatic
    fun truncate(text: String?, maxWidth: Int): String? {
        if (text == null) {
            return null
        }
        if (maxWidth <= 0) {
            return ""
        }
        val key = maxWidth.toString() + '\u0000' + text
        val cached = truncated[key]
        if (cached != null) {
            return cached
        }
        val result = truncate(text, maxWidth, ToIntFunction<String> { width(it) })
        if (truncated.size >= CACHE_LIMIT) {
            truncated.clear()
            scaledWidths.clear()
        }
        truncated[key] = result!!
        return result
    }

    /** Width measured in the same scaled pixel space used by textScaled. */
    @JvmStatic
    fun widthScaled(text: String?, scale: Float): Int {
        if (text == null || text.isEmpty()) return 0
        val safe = safeScale(scale)
        if (nebula && InterfaceFont.supports(text)) return InterfaceFont.width(text, safe)
        val key = safe.toString() + "\u0000" + text
        val cached = scaledWidths[key]
        if (cached != null) return cached
        val measured = Math.round(width(text) * safe)
        if (scaledWidths.size >= CACHE_LIMIT) scaledWidths.clear()
        scaledWidths[key] = measured
        return measured
    }

    /** Draws one line at a uniform UI scale without changing the caller's transform. */
    @JvmStatic
    fun textScaled(text: String?, x: Int, y: Int, color: Int, shadow: Boolean, scale: Float) {
        drawAt(text, x, y, color, shadow, scale)
    }

    @JvmStatic
    fun centeredScaled(
        text: String?,
        centerX: Int,
        y: Int,
        color: Int,
        shadow: Boolean,
        scale: Float,
    ) {
        textScaled(text, centerX - (widthScaled(text, scale) / 2), y, color, shadow, scale)
    }

    @JvmStatic
    fun rightScaled(
        text: String?,
        rightX: Int,
        y: Int,
        color: Int,
        shadow: Boolean,
        scale: Float,
    ) {
        textScaled(text, rightX - widthScaled(text, scale), y, color, shadow, scale)
    }

    @JvmStatic
    fun truncateScaled(text: String?, maxWidth: Int, scale: Float): String? {
        val factor = safeScale(scale)
        return truncate(text, (maxWidth / factor).toInt())
    }

    private fun safeScale(scale: Float): Float {
        if (scale.isNaN() || scale.isInfinite()) {
            return 1.0F
        }
        return maxOf(0.25F, minOf(2.25F, scale))
    }

    @JvmStatic
    fun uppercase(text: String?): String {
        return if (text == null) "" else text.uppercase(Locale.ROOT)
    }

    private fun shadowOf(color: Int): Int {
        // A shadow must never become more opaque than its source text.
        return (color and 0xFF000000.toInt()) or ((color and 0x00FCFCFC) shr 2)
    }
}
