package com.nebula.client.ui

import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Render2D

/** Paints the menu scene or lightly dims the world already rendered by Minecraft. */
internal object ScreenBackdrop {
    fun draw(width: Int, height: Int, inWorld: Boolean, opacity: Float = 1F) {
        if (inWorld) {
            Render2D.rect(0, 0, width, height, Colors.scaleAlpha(0x4A34363A, opacity))
            return
        }
        val accent = Colors.accent()
        if (!LocalCover.draw(width, height)) {
            Render2D.gradient(0, 0, width, height, Colors.mix(Colors.BG, accent, 0.16F), Colors.BG)
        }
        Render2D.gradient(0, 0, width, height, Colors.alpha(accent, 68), Colors.alpha(accent, 24))
    }
}
