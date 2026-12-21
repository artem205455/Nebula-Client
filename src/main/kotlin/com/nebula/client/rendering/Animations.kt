package com.nebula.client.rendering

/**
 * The installer's motion, in game: short, ease-out, never in the way.
 *
 * CSS gives the installer 140–220 ms transitions and a 180 ms screen fade.
 * These helpers reproduce that timing so the client's screens feel like the
 * installer's screens.
 */
object Animations {

    /** How long a screen or panel takes to appear, in seconds. */
    const val FADE = 0.18F

    private var lastSample = System.nanoTime()
    private var frame = 0.0F

    /**
     * The overlay frame counter and the last sample a screen drew at. The
     * overlay event that feeds [frame] does not fire while no world is
     * loaded (the main menu, and a ClickGUI opened from it), so a screen that
     * only read [frameDelta] saw a frozen step there and its fades and card
     * appearances never advanced. [screenDelta] falls back to its own per-draw
     * sample whenever the overlay has not produced a new frame since the screen
     * last drew, which is exactly the no-world case.
     */
    private var overlayFrames = 0L
    private var lastScreenOverlayFrame = -1L
    private var lastScreenSample = lastSample

    /**
     * Called once per frame by the HUD, so every element animates on the
     * same step: two screens that each asked for the delta would take it from
     * one another, and the second would see no time pass at all.
     */
    @JvmStatic
    fun frame() {
        frame = delta()
        overlayFrames++
    }

    /** The step of the frame the HUD is drawing. */
    @JvmStatic
    fun frameDelta(): Float {
        return frame
    }

    /**
     * The step for a screen that is drawing now. While a world is loaded this
     * is the shared overlay step; where the overlay event never fires (the
     * main menu and anything opened from it) it is the time since this
     * screen's previous draw, sampled here so fades still advance on the
     * monotonic clock instead of freezing at the last in-world value.
     */
    @JvmStatic
    fun screenDelta(): Float {
        val now = System.nanoTime()
        if (overlayFrames != lastScreenOverlayFrame) {
            lastScreenOverlayFrame = overlayFrames
            lastScreenSample = now
            return frame
        }
        val dt = secondsBetween(now, lastScreenSample)
        lastScreenSample = now
        return dt
    }

    /** Seconds since the previous call, clamped so a stall does not jump an animation. */
    @JvmStatic
    fun delta(): Float {
        // Only the frame owner samples the clock. Screens and HUD widgets read
        // frameDelta(), so a second consumer cannot reduce this frame to a few
        // microseconds and make transitions appear to run at roughly 1 FPS.
        val now = System.nanoTime()
        val dt = secondsBetween(now, lastSample)
        lastSample = now
        return dt
    }

    /** Pure, bounded conversion used by the clock and its headless checks. */
    @JvmStatic
    fun secondsBetween(now: Long, previous: Long): Float {
        val elapsed = now - previous
        if (elapsed <= 0L) {
            return 0.0F
        }
        return minOf(elapsed / 1_000_000_000.0F, 0.1F)
    }

    /** Moves a value towards a target at a fixed speed, without overshooting. */
    @JvmStatic
    fun approach(current: Float, target: Float, speed: Float, dt: Float): Float {
        val difference = target - current
        val step = speed * dt
        if (Math.abs(difference) <= step) {
            return target
        }
        return current + (Math.signum(difference) * step)
    }

    /** Cubic ease-out on 0..1, the shape CSS `ease` has. */
    @JvmStatic
    fun easeOut(t: Float): Float {
        val clamped = clamp01(t)
        val inverse = 1.0F - clamped
        return 1.0F - (inverse * inverse * inverse)
    }

    @JvmStatic
    fun clamp01(value: Float): Float {
        if (value < 0.0F) {
            return 0.0F
        }
        return if (value > 1.0F) 1.0F else value
    }

    @JvmStatic
    fun clamp(value: Float, min: Float, max: Float): Float {
        if (value < min) {
            return min
        }
        return if (value > max) max else value
    }
}
