package com.nebula.client.core

import dev.xavier.stein.loader.api.Keys
import net.minecraft.client.Minecraft
import java.util.function.LongSupplier

/**
 * Clicks per second: the one counter the HUD, the keystrokes element and every
 * future module read, instead of one per module.
 *
 * A press is the moment a button goes from up to down, and the count is how
 * many presses still fall inside a sliding one-second window — a counter that
 * cannot forget a press that is a second old is a counter that only ever climbs.
 * The window is a fixed ring of timestamps, so counting a click is O(1), the
 * stale entries are dropped when a press arrives or a count is asked for, and
 * no frame allocates anything.
 *
 * Sampling reads the mouse's real button state, once per frame and once per
 * tick, and counts an edge — up to down — rather than a held button: a click
 * held for a second is one click, not twenty, and the CPS of a fast clicker is
 * the number of edges that arrived in the last second. Sampling on both the
 * tick and the frame makes the edge detection safe: seeing the same state twice
 * counts nothing twice.
 *
 * While a screen owns the mouse the window is cleared and the state is
 * resynchronised without counting, because a click on a menu is not a click in
 * the game — and without the resynchronisation the release of a button that
 * was held when the menu opened would read as a fresh press on the way out.
 */
class MouseClicks(
    private val clock: LongSupplier,
    private val buttons: Buttons,
) {

    /** The button state, so a test can press without a mouse. */
    fun interface Buttons {
        fun isDown(button: Int): Boolean
    }

    /** The two windows, left and right, counted apart. */
    private val windows = arrayOf(Window(), Window())

    /** The live one: the system clock and the real mouse, read through Stein. */
    constructor() : this(
        LongSupplier { System.nanoTime() },
        Buttons { button -> Keys.isMouseDown(button) },
    )

    /** One sample of the real mouse, with the game's own rule for a screen. */
    fun sample() {
        sample(Minecraft.getMinecraft().currentScreen != null)
    }

    /**
     * One sample. `screenOpen` clears the window: a click on a screen is not
     * a game click, and the state follows the mouse without counting, so a
     * press is never invented when the screen closes.
     */
    fun sample(screenOpen: Boolean) {
        val now = clock.asLong
        if (screenOpen) {
            for (i in windows.indices) {
                windows[i].drop()
                windows[i].down = buttons.isDown(i)
            }
            return
        }
        for (i in windows.indices) {
            press(i, now)
        }
    }

    private fun press(button: Int, now: Long) {
        val window = windows[button]
        val down = buttons.isDown(button)
        // The edge: a held button is one press, however long it is held.
        if (down && !window.down) {
            window.add(now)
        }
        window.down = down
        window.prune(now)
    }

    /** Presses of one button inside the window right now. */
    fun count(button: Int): Int {
        val window = windows[if (button == RIGHT) RIGHT else LEFT]
        window.prune(clock.asLong)
        return window.count
    }

    /** Presses of both buttons inside the window right now. */
    fun total(): Int {
        return count(LEFT) + count(RIGHT)
    }

    /** Forgets everything, for a module being switched off or a profile load. */
    fun clear() {
        for (window in windows) {
            window.drop()
            window.down = false
        }
    }

    /**
     * The presses of the last second as a fixed ring of timestamps.
     *
     * The live entries are `head .. head+count` around the ring, so adding is
     * one write and forgetting the oldest is one step of the head — no list,
     * no shifting, no boxing.
     */
    private class Window {

        private val stamps = LongArray(CAPACITY)

        /** The next slot to write. */
        private var head = 0

        /** Entries currently inside the window. */
        var count = 0

        /** The button's state at the last sample, for the edge. */
        var down = false

        fun add(now: Long) {
            if (count == CAPACITY) {
                // The ring is full: the oldest entry leaves so the newest fits.
                head = (head + 1) % CAPACITY
            } else {
                count++
            }
            stamps[(head + count - 1) % CAPACITY] = now
        }

        fun prune(now: Long) {
            while (count > 0 && now - stamps[head] > WINDOW_NANOS) {
                head = (head + 1) % CAPACITY
                count--
            }
        }

        fun drop() {
            head = 0
            count = 0
        }
    }

    companion object {
        /** The left button, in the numbering `Keys.isMouseDown` takes. */
        const val LEFT = 0

        /** The right button. */
        const val RIGHT = 1

        /** The most clicks a single second can hold in the ring. */
        private const val CAPACITY = 64

        /** The sliding window, in nanoseconds: one second of real time. */
        private const val WINDOW_NANOS = 1_000_000_000L
    }
}
