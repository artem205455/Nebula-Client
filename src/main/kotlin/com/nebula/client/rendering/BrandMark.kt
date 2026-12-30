package com.nebula.client.rendering

import dev.xavier.stein.loader.api.Mesh
import dev.xavier.stein.loader.api.Render
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The Nebula mark, in the game.
 *
 * Provenance: this is a port of `brand/logo.svg`, the product's mark. The SVG
 * lives in a 64 × 64 view box: a four-point curved sparkle filled with the
 * purple gradient `#d6a8ff → #a26cff → #7531ed`, an inner highlight diamond at
 * 55% opacity and the single pale stroke along its top and right axes. Nothing
 * is redrawn by eye: the curves below are sampled from the SVG's cubic
 * segments, and the colours are its gradient stops.
 *
 * The mark is one static mesh of coloured quads (triangles use a repeated
 * fourth vertex), built once and drawn through Stein GFX at any transform
 * ([Render.mesh]). The old fixed-function `glBegin(GL_QUADS)` is gone: under
 * Stein GFX a mod that calls OpenGL directly may draw nothing.
 */
object BrandMark {

    private const val VB = 64.0F
    private const val SEGMENTS = 16

    private data class Point(val x: Float, val y: Float)

    private var mesh: Mesh? = null

    /** Draws the mark in a `size` × `size` box whose top-left is (x, y). */
    @JvmStatic
    fun draw(x: Float, y: Float, size: Float) {
        if (size <= 0.0F) {
            return
        }
        Render.push()
        try {
            Render.translate(x, y)
            Render.scale(size)
            Render.mesh(mesh())
        } finally {
            Render.pop()
        }
    }

    /**
     * The mark rasterised to `size` × `size` straight RGBA bytes, top row first:
     * the layout the game window's icon is handed to GLFW in ([WindowIcon]).
     *
     * The pixels are sampled from the same SVG geometry as the mesh — the cubic
     * boundary, the violet gradient, the two highlight lobes and both strokes —
     * four times per pixel on each axis, so the small sizes Windows shows stay
     * smooth and the icon is the SVG, not a second drawing of it.
     */
    @JvmStatic
    fun iconPixels(size: Int): ByteArray {
        val pixels = ByteArray(size * size * 4)
        if (size <= 0) {
            return pixels
        }
        val boundary = outerBoundary().toTypedArray()
        val highlightA = arrayOf(Point(32.0F, 32.0F), Point(4.0F, 32.0F), Point(21.0F, 22.0F), Point(32.0F, 4.0F))
        val highlightB = arrayOf(Point(32.0F, 32.0F), Point(60.0F, 32.0F), Point(43.0F, 42.0F), Point(32.0F, 61.0F))
        val axis = arrayOf(Point(32.0F, 4.0F), Point(32.0F, 32.0F), Point(60.0F, 32.0F))
        val samples = 4
        val mark = FloatArray(4)
        for (py in 0 until size) {
            for (px in 0 until size) {
                var sumR = 0.0F
                var sumG = 0.0F
                var sumB = 0.0F
                var sumA = 0.0F
                for (sy in 0 until samples) {
                    for (sx in 0 until samples) {
                        val x = (px + (sx + 0.5F) / samples) * VB / size
                        val y = (py + (sy + 0.5F) / samples) * VB / size
                        mark.fill(0.0F)
                        if (inside(boundary, x, y)) {
                            over(mark, colourA(x, y), 1.0F)
                        }
                        if (inside(highlightA, x, y) || inside(highlightB, x, y)) {
                            over(mark, colourB(x, y), 1.0F)
                        }
                        if (nearPath(boundary, x, y, 0.5F, closed = true)) {
                            over(mark, STROKE_COLOUR, 1.0F)
                        }
                        if (nearPath(axis, x, y, 0.5F, closed = false)) {
                            over(mark, 0xFFF1D8FF.toInt(), 0.24F)
                        }
                        sumR += mark[0] * mark[3]
                        sumG += mark[1] * mark[3]
                        sumB += mark[2] * mark[3]
                        sumA += mark[3]
                    }
                }
                val at = (py * size + px) * 4
                if (sumA > 1e-6F) {
                    pixels[at] = channel(sumR / sumA * 255.0F + 0.5F)
                    pixels[at + 1] = channel(sumG / sumA * 255.0F + 0.5F)
                    pixels[at + 2] = channel(sumB / sumA * 255.0F + 0.5F)
                    pixels[at + 3] = channel(sumA / (samples * samples) * 255.0F + 0.5F)
                }
            }
        }
        return pixels
    }

    /** One 0..255 colour channel of an icon pixel. */
    private fun channel(value: Float): Byte = value.coerceIn(0.0F, 255.0F).toInt().toByte()

    /** Even-odd rule inside a closed polygon of the mark's own geometry. */
    private fun inside(polygon: Array<Point>, x: Float, y: Float): Boolean {
        var hit = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[j]
            if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) {
                hit = !hit
            }
            j = i
        }
        return hit
    }

    /** Whether (x, y) lies within `half` of a polyline: how a stroke is drawn. */
    private fun nearPath(points: Array<Point>, x: Float, y: Float, half: Float, closed: Boolean): Boolean {
        val count = if (closed) points.size else points.size - 1
        for (i in 0 until count) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val length2 = dx * dx + dy * dy
            val t = if (length2 <= 1e-9F) 0.0F else clamp01(((x - a.x) * dx + (y - a.y) * dy) / length2)
            val ex = x - (a.x + dx * t)
            val ey = y - (a.y + dy * t)
            if (ex * ex + ey * ey <= half * half) {
                return true
            }
        }
        return false
    }

    /** Composites one straight-colour source over the accumulated pixel. */
    private fun over(destination: FloatArray, colour: Int, opacity: Float) {
        val sa = ((colour ushr 24) and 0xFF) / 255.0F * clamp01(opacity)
        if (sa <= 0.0F) {
            return
        }
        val sr = ((colour shr 16) and 0xFF) / 255.0F
        val sg = ((colour shr 8) and 0xFF) / 255.0F
        val sb = (colour and 0xFF) / 255.0F
        val da = destination[3]
        val outAlpha = sa + da * (1.0F - sa)
        if (outAlpha <= 1e-6F) {
            return
        }
        destination[0] = (sr * sa + destination[0] * da * (1.0F - sa)) / outAlpha
        destination[1] = (sg * sa + destination[1] * da * (1.0F - sa)) / outAlpha
        destination[2] = (sb * sa + destination[2] * da * (1.0F - sa)) / outAlpha
        destination[3] = outAlpha
    }

    private fun mesh(): Mesh {
        val current = mesh
        if (current != null && !current.isReleased()) {
            return current
        }
        val builder = Mesh.builder(Mesh.Primitive.QUADS, Mesh.Format.COLOR)
        val boundary = outerBoundary()

        // The four-point sparkle: a fan from the centre to the SVG's curved edge.
        for (i in boundary.indices) {
            val a = boundary[i]
            val b = boundary[(i + 1) % boundary.size]
            triangle(
                builder,
                32.0F, 32.0F, colourA(32.0F, 32.0F),
                a.x, a.y, colourA(a.x, a.y),
                b.x, b.y, colourA(b.x, b.y),
            )
        }

        // The inner highlight path, its two opposite lobes at 55% opacity.
        highlight(builder, Point(32.0F, 32.0F), Point(4.0F, 32.0F), Point(21.0F, 22.0F), Point(32.0F, 4.0F))
        highlight(builder, Point(32.0F, 32.0F), Point(60.0F, 32.0F), Point(43.0F, 42.0F), Point(32.0F, 61.0F))

        // The mark's 1-unit stroke around the sparkle.
        stroke(builder, boundary, true, STROKE_COLOUR, 1.0F, 1.0F)
        // The pale axis highlight: M32 4 v28 L60 32, opacity .24.
        stroke(
            builder,
            listOf(Point(32.0F, 4.0F), Point(32.0F, 32.0F), Point(60.0F, 32.0F)),
            false,
            0xFFF1D8FF.toInt(),
            1.0F,
            0.24F,
        )

        val built = builder.build()
        mesh = built
        return built
    }

    /**
     * The SVG path `M32 3 C36 3 39 19 44 23 c5 4 17 5 17 9 S48 37 43 42 36 61
     * 32 61 25 47 21 42 3 36 3 32 s13-6 18-10 S28 3 32 3 Z`, expanded into its
     * eight cubic segments. Each segment is sampled; the closing point is the
     * start because the last cubic ends at the top tip.
     */
    private fun outerBoundary(): List<Point> {
        val path = ArrayList<Point>()
        var current = Point(32.0F, 3.0F)
        path.add(current)
        // (control1, control2, end) for each segment in the SVG path.
        val cubics = arrayOf(
            floatArrayOf(36.0F, 3.0F, 39.0F, 19.0F, 44.0F, 23.0F),
            floatArrayOf(49.0F, 27.0F, 61.0F, 28.0F, 61.0F, 32.0F),
            floatArrayOf(61.0F, 36.0F, 48.0F, 37.0F, 43.0F, 42.0F),
            floatArrayOf(38.0F, 47.0F, 36.0F, 61.0F, 32.0F, 61.0F),
            floatArrayOf(28.0F, 61.0F, 25.0F, 47.0F, 21.0F, 42.0F),
            floatArrayOf(17.0F, 37.0F, 3.0F, 36.0F, 3.0F, 32.0F),
            floatArrayOf(3.0F, 28.0F, 16.0F, 26.0F, 21.0F, 22.0F),
            floatArrayOf(26.0F, 18.0F, 28.0F, 3.0F, 32.0F, 3.0F),
        )
        for (cubic in cubics) {
            val c1 = Point(cubic[0], cubic[1])
            val c2 = Point(cubic[2], cubic[3])
            val end = Point(cubic[4], cubic[5])
            for (step in 1..SEGMENTS) {
                val t = step.toFloat() / SEGMENTS
                path.add(cubicPoint(current, c1, c2, end, t))
            }
            current = end
        }
        // The last cubic already ends at (32, 3), so the duplicate start point is
        // dropped; the stroke closes the loop itself.
        return path.dropLast(1)
    }

    private fun cubicPoint(a: Point, b: Point, c: Point, d: Point, t: Float): Point {
        val u = 1.0F - t
        val b0 = u * u * u
        val b1 = 3.0F * u * u * t
        val b2 = 3.0F * u * t * t
        val b3 = t * t * t
        return Point(
            b0 * a.x + b1 * b.x + b2 * c.x + b3 * d.x,
            b0 * a.y + b1 * b.y + b2 * c.y + b3 * d.y,
        )
    }

    private fun highlight(builder: Mesh.Builder, a: Point, b: Point, c: Point, d: Point) {
        triangle(
            builder,
            a.x, a.y, colourB(a.x, a.y),
            b.x, b.y, colourB(b.x, b.y),
            c.x, c.y, colourB(c.x, c.y),
        )
        triangle(
            builder,
            a.x, a.y, colourB(a.x, a.y),
            c.x, c.y, colourB(c.x, c.y),
            d.x, d.y, colourB(d.x, d.y),
        )
    }

    private fun stroke(
        builder: Mesh.Builder,
        points: List<Point>,
        closed: Boolean,
        colour: Int,
        width: Float,
        opacity: Float,
    ) {
        val count = if (closed) points.size else points.size - 1
        val half = width * 0.5F
        val argb = withAlpha(colour, opacity)
        for (i in 0 until count) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val length = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (length <= 0.0F) continue
            val nx = -dy / length * half
            val ny = dx / length * half
            quad(
                builder,
                a.x - nx, a.y - ny, argb,
                b.x - nx, b.y - ny, argb,
                b.x + nx, b.y + ny, argb,
                a.x + nx, a.y + ny, argb,
            )
        }
    }

    /** `url(#a)`: #d6a8ff at 0, #a26cff at .48, #7531ed at 1, along the diagonal. */
    private fun colourA(x: Float, y: Float): Int {
        val t = clamp01((normal(x, 3.0F, 58.0F) + normal(y, 3.0F, 58.0F)) * 0.5F)
        val rgb = if (t <= 0.48F) {
            mix(0xD6A8FF, 0xA26CFF, t / 0.48F)
        } else {
            mix(0xA26CFF, 0x7531ED, (t - 0.48F) / 0.52F)
        }
        return 0xFF000000.toInt() or rgb
    }

    /** `url(#b)` at opacity .55: #b98aff to #7538f2 along the diagonal. */
    private fun colourB(x: Float, y: Float): Int {
        val t = clamp01((normal(x, 4.0F, 56.0F) + normal(y, 4.0F, 57.0F)) * 0.5F)
        return 0x8C000000.toInt() or mix(0xB98AFF, 0x7538F2, t)
    }

    private fun normal(value: Float, origin: Float, extent: Float): Float =
        clamp01((value - origin) / extent)

    private fun clamp01(value: Float): Float = max(0.0F, min(1.0F, value))

    private fun mix(from: Int, to: Int, t: Float): Int {
        val k = clamp01(t)
        val r = (((from shr 16) and 0xFF) * (1.0F - k) + ((to shr 16) and 0xFF) * k).toInt()
        val g = (((from shr 8) and 0xFF) * (1.0F - k) + ((to shr 8) and 0xFF) * k).toInt()
        val b = ((from and 0xFF) * (1.0F - k) + (to and 0xFF) * k).toInt()
        return (r shl 16) or (g shl 8) or b
    }

    private fun withAlpha(colour: Int, opacity: Float): Int {
        val alpha = (((colour ushr 24) and 0xFF) * clamp01(opacity)).toInt()
        return (alpha shl 24) or (colour and 0x00FFFFFF)
    }

    private fun triangle(
        builder: Mesh.Builder,
        ax: Float,
        ay: Float,
        aColour: Int,
        bx: Float,
        by: Float,
        bColour: Int,
        cx: Float,
        cy: Float,
        cColour: Int,
    ) {
        // Mesh.Primitive.QUADS is the verified primitive of the SDK; a repeated
        // fourth vertex turns this quad into exactly the one triangle wanted.
        quad(builder, ax, ay, aColour, bx, by, bColour, cx, cy, cColour, ax, ay, aColour)
    }

    private fun quad(
        builder: Mesh.Builder,
        ax: Float,
        ay: Float,
        aColour: Int,
        bx: Float,
        by: Float,
        bColour: Int,
        cx: Float,
        cy: Float,
        cColour: Int,
        dx: Float,
        dy: Float,
        dColour: Int,
    ) {
        builder.vertex((ax / VB).toDouble(), (ay / VB).toDouble(), 0.0).color(aColour)
        builder.vertex((bx / VB).toDouble(), (by / VB).toDouble(), 0.0).color(bColour)
        builder.vertex((cx / VB).toDouble(), (cy / VB).toDouble(), 0.0).color(cColour)
        builder.vertex((dx / VB).toDouble(), (dy / VB).toDouble(), 0.0).color(dColour)
    }

    private const val STROKE_COLOUR = 0xFFC29AFF.toInt()
}
