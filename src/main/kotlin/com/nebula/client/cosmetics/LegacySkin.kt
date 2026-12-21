package com.nebula.client.cosmetics

import java.awt.image.BufferedImage

/**
 * A legacy 64×32 skin, widened to the 64×64 shape the game draws.
 *
 * Minecraft 1.8 draws a skin from a 64×64 image. A file uploaded as 64×32 is
 * the older shape: the same top half, while the arm and the leg the modern
 * layout keeps at the bottom were mirrored by the old renderer from the right
 * side. The widening copies the top half unchanged, puts the right leg at
 * (0,16) → (16,48) and the right arm at (40,16) → (32,48), and leaves the
 * rest of the new image transparent — which is exactly what the game does with
 * such a file, so a legacy skin looks the same before and after.
 *
 * This object knows nothing about Minecraft on purpose: it is the one part of
 * the cosmetics package the build can run and check without the game
 * (`gradle nebulaCosmeticsCheck`).
 */
object LegacySkin {

    /** The width of every skin, and the two heights (§4 of the contract). */
    const val SIDE = 64
    const val LEGACY_HEIGHT = 32
    const val MODERN_HEIGHT = 64

    /** True when a skin of this shape is the older 64×32 one. */
    @JvmStatic
    fun needsWidening(width: Int, height: Int): Boolean {
        return width == SIDE && height == LEGACY_HEIGHT
    }

    /** The 64×64 image of a legacy skin, and its own pixels where they exist. */
    @JvmStatic
    fun widen(legacy: BufferedImage): BufferedImage {
        val modern = BufferedImage(SIDE, MODERN_HEIGHT, BufferedImage.TYPE_INT_ARGB)
        copy(legacy, modern, 0, 0, SIDE, LEGACY_HEIGHT, 0, 0)
        copy(legacy, modern, 0, 16, 16, 16, 16, 48)
        copy(legacy, modern, 40, 16, 16, 16, 32, 48)
        return modern
    }

    private fun copy(
        from: BufferedImage,
        to: BufferedImage,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        toX: Int,
        toY: Int,
    ) {
        val pixels = from.getRGB(x, y, width, height, null, 0, width)
        to.setRGB(toX, toY, width, height, pixels, 0, width)
    }
}
