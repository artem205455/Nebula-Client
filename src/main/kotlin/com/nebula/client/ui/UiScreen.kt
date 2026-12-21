package com.nebula.client.ui

import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Render2D
import java.util.ArrayList
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard

/**
 * The common frame of every client screen: the graphite field, one accent
 * hairline at the top left, a short fade in, a list of buttons and a way back.
 *
 * Screens do not paint the game behind them: the installer has no blurred
 * backdrop either, only its own surface. What changes between screens is the
 * content, not the frame.
 */
abstract class UiScreen protected constructor(parent: GuiScreen?) : GuiScreen() {

    @JvmField
    protected val parent: GuiScreen? = parent

    @JvmField
    protected val buttons: MutableList<NebulaButton> = ArrayList()

    @JvmField
    protected var fade: Float = 0.0F

    override fun initGui() {
        buttons.clear()
        build(buttons)
        fade = 0.0F
    }

    /** Adds this screen's buttons; called from [initGui] so a resize rebuilds them. */
    protected abstract fun build(buttons: MutableList<NebulaButton>)

    override fun doesGuiPauseGame(): Boolean {
        return false
    }

    protected fun drawBackdrop() {
        Render2D.rect(0, 0, width, height, Colors.BG)
        val accentWidth = maxOf(120, width / 3)
        Render2D.horizontalGradient(
            0, 0, accentWidth, 1,
            Colors.alpha(Colors.accent(), 0xFF), Colors.alpha(Colors.accent(), 0x00),
        )
    }

    /** Advances the screen fade and returns the frame delta to pass down. */
    protected fun frameDelta(): Float {
        val dt = Animations.screenDelta()
        val speed = 1.0F / Animations.FADE
        fade = Animations.approach(fade, 1.0F, speed, dt)
        return dt
    }

    protected override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) {
            return
        }
        for (button in buttons) {
            if (button.click(mouseX, mouseY)) {
                return
            }
        }
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            minecraft().displayGuiScreen(parent)
        }
    }

    companion object {
        @JvmStatic
        fun minecraft(): Minecraft = Minecraft.getMinecraft()
    }
}
