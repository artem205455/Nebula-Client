package com.nebula.client.core;

import dev.xavier.stein.loader.api.Keys;
import java.util.function.LongSupplier;
import net.minecraft.client.Minecraft;

/**
 * Clicks per second: the one counter the HUD, the keystrokes element and every
 * future module read, instead of one per module.
 *
 * <p>A press is the moment a button goes from up to down, and the count is how
 * many presses still fall inside a sliding one-second window — a counter that
 * cannot forget a press that is a second old is a counter that only ever climbs.
 * The window is a fixed ring of timestamps, so counting a click is O(1), the
 * stale entries are dropped when a press arrives or a count is asked for, and
 * no frame allocates anything.</p>
 *
 * <p>Sampling reads the mouse's real button state, once per frame and once per
 * tick, and counts an edge — up to down — rather than a held button: a click
 * held for a second is one click, not twenty, and the CPS of a fast clicker is
 * the number of edges that arrived in the last second. Sampling on both the
 * tick and the frame makes the edge detection safe: seeing the same state twice
 * counts nothing twice.</p>
 *
 * <p>While a screen owns the mouse the window is cleared and the state is
 * resynchronised without counting, because a click on a menu is not a click in
 * the game — and without the resynchronisation the release of a button that
 * was held when the menu opened would read as a fresh press on the way out.</p>
 */
public final class MouseClicks {

    /** The left button, in the numbering {@code Keys.isMouseDown} takes. */
    public static final int LEFT = 0;

    /** The right button. */
    public static final int RIGHT = 1;

    /** The most clicks a single second can hold in the ring. */
    private static final int CAPACITY = 64;

    /** The sliding window, in nanoseconds: one second of real time. */
    private static final long WINDOW_NANOS = 1000000000L;

    /** The button state, so a test can press without a mouse. */
    public interface Buttons {
        boolean isDown(int button);
    }

    /** The two windows, left and right, counted apart. */
    private final Window[] windows;

    private final LongSupplier clock;
    private final Buttons buttons;

    /** The live one: the system clock and the real mouse, read through Stein. */
    public MouseClicks() {
        this(System::nanoTime, Keys::isMouseDown);
    }

    MouseClicks(LongSupplier clock, Buttons buttons) {
        this.clock = clock;
        this.buttons = buttons;
        this.windows = new Window[2];
        this.windows[LEFT] = new Window();
        this.windows[RIGHT] = new Window();
    }

    /** One sample of the real mouse, with the game's own rule for a screen. */
    public void sample() {
        sample(Minecraft.getMinecraft().currentScreen != null);
    }

    /**
     * One sample. {@code screenOpen} clears the window: a click on a screen is
     * not a game click, and the state follows the mouse without counting, so a
     * press is never invented when the screen closes.
     */
    public void sample(boolean screenOpen) {
        long now = clock.getAsLong();
        if (screenOpen) {
            for (int i = 0; i < windows.length; i++) {
                windows[i].drop();
                windows[i].down = buttons.isDown(i);
            }
            return;
        }
        for (int i = 0; i < windows.length; i++) {
            press(i, now);
        }
    }

    private void press(int button, long now) {
        Window window = windows[button];
        boolean down = buttons.isDown(button);
        // The edge: a held button is one press, however long it is held.
        if (down && !window.down) {
            window.add(now);
        }
        window.down = down;
        window.prune(now);
    }

    /** Presses of one button inside the window right now. */
    public int count(int button) {
        Window window = windows[button == RIGHT ? RIGHT : LEFT];
        window.prune(clock.getAsLong());
        return window.count;
    }

    /** Presses of both buttons inside the window right now. */
    public int total() {
        return count(LEFT) + count(RIGHT);
    }

    /** Forgets everything, for a module being switched off or a profile load. */
    public void clear() {
        for (int i = 0; i < windows.length; i++) {
            windows[i].drop();
            windows[i].down = false;
        }
    }

    /**
     * The presses of the last second as a fixed ring of timestamps.
     *
     * <p>The live entries are {@code head .. head+count} around the ring, so
     * adding is one write and forgetting the oldest is one step of the head —
     * no list, no shifting, no boxing.</p>
     */
    private static final class Window {

        private final long[] stamps = new long[CAPACITY];

        /** The next slot to write. */
        private int head;

        /** Entries currently inside the window. */
        private int count;

        /** The button's state at the last sample, for the edge. */
        private boolean down;

        private void add(long now) {
            if (count == CAPACITY) {
                // The ring is full: the oldest entry leaves so the newest fits.
                head = (head + 1) % CAPACITY;
            } else {
                count++;
            }
            stamps[(head + count - 1) % CAPACITY] = now;
        }

        private void prune(long now) {
            while (count > 0 && now - stamps[head] > WINDOW_NANOS) {
                head = (head + 1) % CAPACITY;
                count--;
            }
        }

        private void drop() {
            head = 0;
            count = 0;
        }
    }
}