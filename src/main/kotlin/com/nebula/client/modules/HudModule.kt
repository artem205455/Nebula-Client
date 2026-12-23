package com.nebula.client.modules

import com.nebula.client.core.Client
import com.nebula.client.core.Dirty

/**
 * One element of the HUD, which is a system of its own rather than a module
 * that switches the others on and off.
 *
 * Position is stored in HUD units — the coordinates the HUD is laid out in
 * before the interface scale is applied — so raising the scale moves
 * everything proportionally instead of scattering the layout. Scale is the
 * element's own, from [MIN_SCALE] to [MAX_SCALE], set by the HUD editor or by
 * the element's own setting; the interface scale multiplies it rather than
 * replacing it.
 *
 * The default position is kept as well as the current one, so the HUD editor
 * can put an element back where it started without a second table of numbers
 * to drift from this one.
 */
abstract class HudModule protected constructor(
    id: String,
    name: String,
    description: String,
    private val defaultX: Int,
    private val defaultY: Int,
) : Module(id, name, Category.HUD, description) {

    private var x: Int = defaultX
    private var y: Int = defaultY
    private var scale: Float = 1.0F

    /** The width at scale 1, in HUD units. */
    abstract fun getWidth(): Int

    /** The height at scale 1, in HUD units. */
    abstract fun getHeight(): Int

    /** Draws at the given top-left corner, in HUD units, inside the element's scale. */
    abstract fun renderHud(x: Int, y: Int)

    open fun usesHudPlate(): Boolean = true

    open fun getX(): Int = x

    open fun setX(x: Int) {
        if (this.x == x) {
            return
        }
        this.x = x
        Dirty.mark()
    }

    open fun getY(): Int = y

    open fun setY(y: Int) {
        if (this.y == y) {
            return
        }
        this.y = y
        Dirty.mark()
    }

    open fun getDefaultX(): Int = defaultX

    open fun getDefaultY(): Int = defaultY

    open fun getScale(): Float = scale

    open fun setScale(scale: Float) {
        var bounded = maxOf(MIN_SCALE, minOf(MAX_SCALE, scale))
        // A hundredth of a factor is far below one pixel; quantising keeps a
        // dragged scale stable through a save and a reload.
        bounded = Math.round(bounded * 100.0F) / 100.0F
        if (this.scale == bounded) {
            return
        }
        this.scale = bounded
        Dirty.mark()
    }

    /** The width on screen, in HUD units, at the element's own scale. */
    open fun getScaledWidth(): Int {
        return maxOf(1, Math.round(getWidth() * scale))
    }

    /** The height on screen, in HUD units, at the element's own scale. */
    open fun getScaledHeight(): Int {
        return maxOf(1, Math.round(getHeight() * scale))
    }

    /** Puts the element back at its default position and scale. */
    open fun resetPlacement() {
        setX(defaultX)
        setY(defaultY)
        setScale(1.0F)
    }

    /** Restores every element-specific setting to the value declared by its module. */
    open fun resetSettings() {
        for (setting in getSettings()) {
            setting.reset()
        }
    }

    /** Measure through the optimisation layer: the HUD measures every frame. */
    protected fun textWidth(text: String): Int {
        return Client.get().optimizations().width(text)
    }

    protected fun textHeight(): Int {
        return 18
    }

    protected fun lineHeight(): Int {
        return 20
    }

    /** The interface setting for text shadows, applied by every element alike. */
    protected fun shadow(): Boolean {
        return Client.get().config().interfaceSettings().isHudShadow()
    }

    companion object {
        /** The smallest an element may be drawn, as a factor of its designed size. */
        const val MIN_SCALE = 0.5F

        /** The largest an element may be drawn. */
        const val MAX_SCALE = 2.0F
    }
}
