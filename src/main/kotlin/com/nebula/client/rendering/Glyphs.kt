package com.nebula.client.rendering

import java.util.HashMap

/**
 * The marks the client draws: the ClickGUI's categories and cards, the small
 * menu's buttons and the HUD's own icons.
 *
 * Each icon is an 8 × 8 bitmap written as text, so it is reviewable in a diff
 * and needs no texture file. One pixel of the bitmap is one GUI pixel; at the
 * card's 12 px the icon is scaled by integer edge coverage, which keeps it
 * crisp instead of blurred.
 *
 * Every lit pixel is one rectangle drawn through the Stein drawing API
 * ([Render2D.rect]). An icon has at most a few dozen lit pixels, and the
 * bitmap is parsed once per icon, not once per frame. The old OpenGL quad
 * batch is gone: under Stein GFX a mod may not call fixed-function OpenGL.
 */
object Glyphs {

    const val SIZE = 8

    private val ICONS = HashMap<String, IntArray>()

    init {
        put("all", arrayOf(
            "########", "#......#", "#..##..#", "#......#",
            "#......#", "#..##..#", "#......#", "########"))
        put("hud", arrayOf(
            "########", "#......#", "#......#", "########",
            "#......#", "#......#", "#......#", "########"))
        put("visual", arrayOf(
            "........", "..####..", ".#....#.", "#..##..#",
            "#..##..#", ".#....#.", "..####..", "........"))
        put("utility", arrayOf(
            "......##", ".....##.", "....##..", "...##...",
            "..##....", ".##.....", "##......", "........"))
        put("performance", arrayOf(
            "...##...", "..#..#..", ".#....#.", "#..##..#",
            "#..##..#", "#......#", ".#....#.", "..####.."))
        put("wave", arrayOf(
            "........", "..##....", ".#..##..", "#....##.",
            "#.....##", "........", "........", "........"))
        put("monitor", arrayOf(
            "########", "#......#", "#..##..#", "#......#",
            "########", "...#....", "..###...", "........"))
        put("crosshair", arrayOf(
            "........", "...##...", "...##...", ".######.",
            ".######.", "...##...", "...##...", "........"))
        put("signal", arrayOf(
            "#.......", "#.......", "##......", "##......",
            "###.....", "###.....", "####....", "####...."))
        put("server", arrayOf(
            "########", "#.#.#..#", "########", "#......#",
            "########", "#......#", "########", "........"))
        put("clock", arrayOf(
            "..####..", ".#....#.", "#...#..#", "#...#..#",
            "#...####", ".#....#.", "..####..", "........"))
        put("chip", arrayOf(
            "..#..#..", "..####..", "########", "#.####.#",
            "#.####.#", "########", "..####..", "..#..#.."))
        put("keyboard", arrayOf(
            ".######.", "#......#", "#.##.##.", "#......#",
            "#..##..#", "#......#", ".######.", "........"))
        put("magnifier", arrayOf(
            "..####..", ".#....#.", "#......#", "#......#",
            ".#....#.", "..####..", "....##..", "......##"))
        put("mouse", arrayOf(
            "..####..", ".#....#.", "#..#...#", "#..#...#",
            ".#....#.", "..####..", "........", "........"))
        put("bolt", arrayOf(
            ".....#..", "....##..", "...##...", "..####..",
            "....##..", "...##...", "..#.....", "........"))
        put("key", arrayOf(
            "........", "..####..", ".#....#.", ".#....#.",
            ".#....#.", "..####..", "........", "........"))
        put("gear", arrayOf(
            "..#..#..", ".######.", "#.#..#.#", "#......#",
            "#.#..#.#", ".######.", "..#..#..", "........"))
        put("pencil", arrayOf(
            ".....##.", "....###.", "...###..", "..###...",
            ".###....", "###.....", "##......", "#......."))
        put("modules", arrayOf(
            "########", "#......#", "#.####.#", "#......#",
            "#.####.#", "#......#", "#.####.#", "########"))
        put("dot", arrayOf(
            "........", "........", "..####..", ".######.",
            ".######.", "..####..", "........", "........"))
        put("bookmark", arrayOf(
            ".######.", ".#....#.", ".#....#.", ".#....#.",
            ".#....#.", ".#.##.#.", ".#.##.#.", "..####.."))
        put("user", arrayOf(
            "..####..", ".#....#.", ".#....#.", ".#....#.",
            "..####..", "........", "..####..", ".#....#."))
        put("shirt", arrayOf(
            "..#..#..", ".#....#.", ".######.", ".#....#.",
            ".#....#.", ".#....#.", ".#....#.", ".######."))
        put("search", arrayOf(
            ".####...", "#....#..", "#....#..", ".####...",
            ".....##.", "......#.", "........", "........"))
        put("sword", arrayOf(
            "......##", ".....##.", "....##..", "..##....",
            "..##....", ".##.....", "#.......", "##......"))
        put("boot", arrayOf(
            "###.....", "###.....", "#..#....", "#..#....",
            "#..###..", "#......#", ".#####..", ".######."))
        put("world", arrayOf(
            ".######.", ".#....#.", ".#.##.#.", ".#....#.",
            ".#.##.#.", ".#....#.", ".######.", "..####.."))
        put("hamburger", arrayOf(
            ".#.###..", "#.###.#.", "#.#.#...", "#.#..###",
            "#...#.#.", "#.###.#.", "#..#...#", ".###...."))
        put("speed", arrayOf(
            "........", "..##....", ".###....", ".##.....",
            "##......", ".##.....", ".###....", "..##...."))
        put("block", arrayOf(
            ".#....#.", ".#.##.#.", ".#....#.", ".#.##.#.",
            ".#....#.", ".#.##.#.", ".#....#.", ".######."))
        put("star", arrayOf(
            "...#....", "...#....", "#..#..#", ".#.#.#..",
            "..###...", ".#####..", "#..#..#.", "........"))
        put("eye", arrayOf(
            "........", "..####..", ".#....#.", "#..##..#",
            "#..##..#", "#..##..#", ".#....#.", "..####.."))
    }

    /** Stores an icon as flat pixel pairs, which is what a frame reads. */
    private fun put(id: String, rows: Array<String>) {
        var total = 0
        for (row in rows) {
            val line = row
            for (column in line.indices) {
                if (line[column] == '#') {
                    total++
                }
            }
        }
        val pixels = IntArray(total * 2)
        var index = 0
        for (row in rows.indices) {
            val line = rows[row]
            for (column in line.indices) {
                if (line[column] == '#') {
                    pixels[index] = column
                    pixels[index + 1] = row
                    index += 2
                }
            }
        }
        ICONS[id] = pixels
    }

    /** Draws an 8x8 icon in one Stein GFX batch, preserving the caller's state. */
    @JvmStatic
    fun draw(id: String?, x: Int, y: Int, colour: Int) {
        draw(id, x, y, SIZE, colour)
    }

    /**
     * Draws an 8x8 icon into exact bounds. Every source pixel is mapped with
     * integer edge coverage, so 7px, 12px and 18px requests retain their
     * bounds without stretching the whole icon to a rounded integer scale.
     */
    @JvmStatic
    fun draw(id: String?, x: Int, y: Int, size: Int, colour: Int) {
        if (size <= 0) {
            return
        }
        val pixels = icon(id)
        var i = 0
        while (i < pixels.size) {
            val left = (pixels[i] * size) / SIZE
            val top = (pixels[i + 1] * size) / SIZE
            val right = ((pixels[i] + 1) * size) / SIZE
            val bottom = ((pixels[i + 1] + 1) * size) / SIZE
            if (right > left && bottom > top) {
                Render2D.rect(x + left, y + top, right - left, bottom - top, colour)
            }
            i += 2
        }
    }

    private fun icon(id: String?): IntArray {
        val pixels = if (id == null) null else ICONS[id]
        return pixels ?: ICONS.getValue("dot")
    }
}
