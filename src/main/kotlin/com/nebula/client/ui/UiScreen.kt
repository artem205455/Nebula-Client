package com.nebula.client.ui

import com.nebula.client.rendering.Animations
import com.nebula.client.rendering.Render2D
import java.util.ArrayList
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import com.nebula.client.core.Client
import kotlin.math.ceil
import kotlin.math.floor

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

    private var physicalScale = 2F
    private var drawScale = 1F
    private var clipOffsetX = 0F
    private var clipOffsetY = 0F
    protected var embedded = false
        private set
    private var paneDone: (() -> Unit)? = null
    private var paneResize: (() -> Unit)? = null

    internal fun placePane(w: Int, h: Int, done: () -> Unit, resize: () -> Unit) {
        paneDone = done
        paneResize = resize
        if (embedded && width == w && height == h) return
        embedded = true
        width = w
        height = h
        buttons.clear()
        build(buttons)
    }

    protected fun done() {
        val action = paneDone
        if (action != null) action() else minecraft().displayGuiScreen(parent)
    }

    protected fun resizePaneHost() {
        val action = paneResize
        if (action != null) action() else initGui()
    }

    internal fun paintPane(child: UiScreen, x: Int, y: Int, scale: Float, mx: Int, my: Int, ticks: Float) {
        child.drawScale = drawScale * scale
        child.clipOffsetX = x * drawScale
        child.clipOffsetY = y * drawScale
        Render2D.push()
        try {
            Render2D.translate(x.toFloat(), y.toFloat())
            Render2D.scale(scale)
            child.drawNebulaScreen(mx, my, ticks)
        } finally {
            Render2D.pop()
        }
    }

    internal fun paneClick(x: Int, y: Int, button: Int) = mouseClicked(x, y, button)
    internal fun paneDrag(x: Int, y: Int, button: Int, elapsed: Long) = mouseClickMove(x, y, button, elapsed)
    internal fun paneRelease(x: Int, y: Int, button: Int) = mouseReleased(x, y, button)
    internal fun paneKey(char: Char, key: Int) = keyTyped(char, key)
    internal open fun paneWheel(y: Int, delta: Int) {}

    final override fun initGui() {
        val pixelsWide = mc.displayWidth.coerceAtLeast(1)
        val pixelsHigh = mc.displayHeight.coerceAtLeast(1)
        val requested = Client.get().config().interfaceSettings().menuScale.float / 50F
        physicalScale = minOf(requested, pixelsWide / 320F, pixelsHigh / 208F).coerceAtLeast(0.25F)
        width = (pixelsWide / physicalScale).toInt().coerceAtLeast(1)
        height = (pixelsHigh / physicalScale).toInt().coerceAtLeast(1)
        buttons.clear()
        build(buttons)
        fade = 0.0F
    }

    /** Adds this screen's buttons; called from [initGui] so a resize rebuilds them. */
    protected abstract fun build(buttons: MutableList<NebulaButton>)

    override fun doesGuiPauseGame(): Boolean {
        return false
    }

    final override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        drawScale = Render2D.scaledWidth().coerceAtLeast(1) * physicalScale / mc.displayWidth.coerceAtLeast(1)
        val x = if (Mouse.isCreated()) Mouse.getX() * width / mc.displayWidth.coerceAtLeast(1)
            else (mouseX / drawScale).toInt()
        val y = if (Mouse.isCreated()) height - Mouse.getY() * height / mc.displayHeight.coerceAtLeast(1) - 1
            else (mouseY / drawScale).toInt()
        Render2D.push()
        try {
            Render2D.scale(drawScale)
            drawNebulaScreen(x, y, partialTicks)
        } finally {
            Render2D.pop()
        }
    }

    protected abstract fun drawNebulaScreen(mouseX: Int, mouseY: Int, partialTicks: Float)

    protected fun screenClip(x: Int, y: Int, w: Int, h: Int) {
        val left = floor(clipOffsetX + x * drawScale).toInt()
        val top = floor(clipOffsetY + y * drawScale).toInt()
        val right = ceil(clipOffsetX + (x + w) * drawScale).toInt()
        val bottom = ceil(clipOffsetY + (y + h) * drawScale).toInt()
        Render2D.scissorStart(left, top, right - left, bottom - top)
    }

    protected fun drawBackdrop() {
        if (!embedded) ScreenBackdrop.draw(width, height, mc.theWorld != null)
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
            done()
        }
    }

    companion object {
        @JvmStatic
        fun minecraft(): Minecraft = Minecraft.getMinecraft()
    }
}
