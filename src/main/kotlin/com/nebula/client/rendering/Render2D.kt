package com.nebula.client.rendering

import dev.xavier.stein.loader.api.Render

/**
 * Flat two-dimensional drawing: rectangles, gradients, hairlines, rounded
 * surfaces and a clip rectangle.
 *
 * Everything delegates to the Stein drawing API ([Render]). The game runs on
 * Stein GFX, the only renderer: its fixed-function pipeline and the game's
 * `Gui.drawRect` are not available to a mod, and direct OpenGL calls draw
 * nothing. Shapes are ARGB rectangles; a rounded corner is drawn by
 * [Render.roundRect], and a panel is a rounded surface with a one-pixel
 * border of its own colour.
 */
object Render2D {

    private var clipDepth = 0

    @JvmStatic
    fun scaledWidth(): Int = Render.guiWidth()

    @JvmStatic
    fun scaledHeight(): Int = Render.guiHeight()

    @JvmStatic
    fun rect(x: Int, y: Int, width: Int, height: Int, color: Int) {
        if (width <= 0 || height <= 0) {
            return
        }
        Render.rect(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(), color)
    }

    /** A vertical gradient, top to bottom — the installer's button fill. */
    @JvmStatic
    fun gradient(x: Int, y: Int, width: Int, height: Int, top: Int, bottom: Int) {
        if (width <= 0 || height <= 0) {
            return
        }
        Render.gradient(
            x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(), top, bottom, true,
        )
    }

    /** A left-to-right gradient, top to bottom of the surface untouched. */
    @JvmStatic
    fun horizontalGradient(
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        left: Int,
        right: Int,
    ) {
        if (width <= 0 || height <= 0) {
            return
        }
        Render.gradient(
            x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(), left, right, false,
        )
    }

    /** A one-pixel hairline, the installer's `--line`. */
    @JvmStatic
    fun hairline(x: Int, y: Int, width: Int) {
        rect(x, y, width, 1, Colors.LINE)
    }

    /** A one-pixel border, four hairlines. */
    @JvmStatic
    fun outline(x: Int, y: Int, width: Int, height: Int, color: Int) {
        rect(x, y, width, 1, color)
        rect(x, y + height - 1, width, 1, color)
        rect(x, y + 1, 1, height - 2, color)
        rect(x + width - 1, y + 1, 1, height - 2, color)
    }

    /** A filled rectangle with its corners cut back by `radius` pixels. */
    @JvmStatic
    fun rounded(x: Int, y: Int, width: Int, height: Int, radius: Int, color: Int) {
        if (width <= 0 || height <= 0) {
            return
        }
        Render.roundRect(
            x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(),
            radius.coerceIn(0, minOf(width, height) / 2).toFloat(), color,
        )
    }

    /** A rounded surface with a one-pixel border of its own colour. */
    @JvmStatic
    fun panel(
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        radius: Int,
        fill: Int,
        border: Int,
    ) {
        if (width <= 0 || height <= 0) {
            return
        }
        val curve = minOf(Colors.radius, radius * 3 / 2, minOf(width, height) / 2)
        rounded(x, y, width, height, curve, border)
        if (width > 2 && height > 2) {
            rounded(x + 1, y + 1, width - 2, height - 2, maxOf(0, curve - 1), fill)
        }
    }

    /**
     * The accent glow the installer puts under the logo and the primary button:
     * a few stacked translucent rounded surfaces, widening outwards.
     */
    @JvmStatic
    fun glow(x: Int, y: Int, width: Int, height: Int, color: Int) {
        val spread = 3
        val radius = minOf(8, minOf(width, height) / 2)
        for (i in spread downTo 1) {
            val alpha = ((color ushr 24) * (0.12F * (spread - i + 1))).toInt()
            rounded(
                x - i, y - i, width + (i * 2), height + (i * 2),
                radius + i, Colors.alpha(color, alpha),
            )
        }
    }

    /**
     * Clips subsequent drawing to a rectangle, in scaled GUI coordinates.
     *
     * The rectangle is clamped to the screen first: a clip that reaches past
     * an edge is a clipped surface at the wrong place. Nested calls share one
     * clip because the renderer keeps a single clip stack; the outer rectangle
     * stays in force until the last matching [scissorEnd].
     */
    @JvmStatic
    fun scissorStart(x: Int, y: Int, width: Int, height: Int) {
        if (clipDepth++ > 0) {
            return
        }
        val screenWidth = scaledWidth()
        val screenHeight = scaledHeight()
        val x0 = maxOf(0, minOf(screenWidth, x))
        val y0 = maxOf(0, minOf(screenHeight, y))
        val x1 = maxOf(x0, minOf(screenWidth, x + width))
        val y1 = maxOf(y0, minOf(screenHeight, y + height))
        Render.clip(x0.toFloat(), y0.toFloat(), (x1 - x0).toFloat(), (y1 - y0).toFloat())
    }

    @JvmStatic
    fun scissorEnd() {
        if (clipDepth <= 0) {
            return
        }
        if (--clipDepth == 0) {
            Render.unclip()
        }
    }

    /** Pushes the current transform, then translates by `(x, y)`. */
    @JvmStatic
    fun push() {
        Render.push()
    }

    @JvmStatic
    fun translate(x: Float, y: Float) {
        Render.translate(x, y)
    }

    @JvmStatic
    fun scale(factor: Float) {
        Render.scale(factor)
    }

    @JvmStatic
    fun pop() {
        Render.pop()
    }
}
