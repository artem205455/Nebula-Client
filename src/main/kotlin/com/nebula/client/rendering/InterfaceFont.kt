package com.nebula.client.rendering

import dev.xavier.stein.loader.api.Render
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.round

/** A shared 2x atlas for short UI labels. Other scripts use the loader's whole-line fallback. */
internal object InterfaceFont {
    private const val CELL = 48
    private const val SIZE = 1024
    private const val COLS = SIZE / CELL
    private val slots = IntArray(65536) { -1 }
    private val pairs = FloatArray(128 * 128)
    private val advance = FloatArray(COLS * COLS)
    // One atlas for the lifetime of the game GL context. Stein fires GameStopping
    // from a JVM shutdown hook after teardown, where texture deletion is illegal.
    // The context itself frees its remaining textures when it is destroyed.
    private var texture: Render.Texture? = null

    private val pixels: IntArray

    init {
        val chars = ((' '..'~') + ('\u00a0'..'ÿ') + ('Ѐ'..'џ') + "…—–·→←↑↓×".toList()).distinct()
        require(chars.size <= advance.size)
        val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.font = Font("Segoe UI", Font.PLAIN, 30)
            g.color = Color.WHITE
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            val metrics = g.fontMetrics
            val baseline = 4 + (36 - metrics.ascent - metrics.descent) / 2 + metrics.ascent
            val kerned = g.font.deriveFont(mapOf(java.awt.font.TextAttribute.KERNING to java.awt.font.TextAttribute.KERNING_ON))
            for (pair in listOf("AV", "VA", "WA", "To", "Ta", "Te", "Yo", "Ve", "Wo", "Fo", "Ya", "LT", "AT")) {
                val ctx = g.fontRenderContext
                pairs[pair[0].code * 128 + pair[1].code] = ((kerned.getStringBounds(pair, ctx).width -
                    g.font.getStringBounds(pair, ctx).width) / 2).toFloat()
            }
            for ((slot, c) in chars.withIndex()) {
                if (!g.font.canDisplay(c)) continue
                slots[c.code] = slot
                advance[slot] = g.font.getStringBounds(c.toString(), g.fontRenderContext).width.toFloat() / 2
                g.drawString(c.toString(), slot % COLS * CELL + 4, slot / COLS * CELL + baseline)
            }
        } finally {
            g.dispose()
        }
        pixels = image.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE)
    }

    fun supports(text: String) = text.all { slots[it.code] >= 0 }

    private fun kern(a: Int, b: Int) = if ((a or b) < 128) pairs[a * 128 + b] else 0F

    fun width(text: String, scale: Float = 1F): Int {
        var total = 0F
        var previous = 0
        for (c in text) {
            total += kern(previous, c.code) + advance[slots[c.code]]
            previous = c.code
        }
        return Math.round(total * scale)
    }

    fun draw(text: String, x: Int, y: Int, color: Int, scale: Float) {
        val atlas = texture ?: Render.texture(SIZE, SIZE).also {
            it.set(0, 0, SIZE, SIZE, pixels, 0)
            it.smooth(true)
            texture = it
        }
        var previous = 0
        var cursor = x.toFloat()
        val side = CELL * scale / 2
        val uv = CELL.toFloat() / SIZE
        for (c in text) {
            cursor += kern(previous, c.code) * scale
            previous = c.code
            val slot = slots[c.code]
            if (c != ' ') {
                val u = slot % COLS * uv
                val v = slot / COLS * uv
                atlas.draw(round((cursor - 2 * scale) * 2F) / 2F, round((y - 2 * scale) * 2F) / 2F, side, side,
                    u, v, u + uv, v + uv, color)
            }
            cursor += advance[slot] * scale
        }
    }
}
