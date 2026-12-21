package com.nebula.client.hud

/**
 * Pure HUD coordinate transforms shared by rendering, editing and bounds
 * checks. Keeping these calculations out of GuiScreen makes them testable
 * without starting Minecraft or an OpenGL context.
 */
object HudPlacement {

    private const val MIN_SCALE = 0.25F

    @JvmStatic
    fun toScreen(hudCoordinate: Int, interfaceScale: Float): Int {
        return Math.round(hudCoordinate * safeScale(interfaceScale))
    }

    @JvmStatic
    fun toHud(screenCoordinate: Float, interfaceScale: Float): Float {
        return screenCoordinate / safeScale(interfaceScale)
    }

    @JvmStatic
    fun clampOrigin(coordinate: Int, elementExtent: Int, viewportExtent: Int, padding: Int): Int {
        val inset = maxOf(0, padding)
        val maximum = maxOf(inset, viewportExtent - maxOf(0, elementExtent) - inset)
        return maxOf(inset, minOf(maximum, coordinate))
    }

    /** Tests two HUD rectangles with an optional minimum separation. */
    @JvmStatic
    fun overlaps(
        ax: Int,
        ay: Int,
        aw: Int,
        ah: Int,
        bx: Int,
        by: Int,
        bw: Int,
        bh: Int,
        gap: Int,
    ): Boolean {
        val separation = maxOf(0, gap)
        return ax < bx + bw + separation && ax + aw + separation > bx &&
            ay < by + bh + separation && ay + ah + separation > by
    }

    private fun safeScale(scale: Float): Float {
        return if (scale.isNaN() || scale.isInfinite()) {
            1.0F
        } else {
            maxOf(MIN_SCALE, scale)
        }
    }
}
