package com.nebula.client.optimization;

/**
 * Frames per second, measured by the client rather than read from the debug
 * overlay: the number the HUD shows is the number of frames actually handed to
 * the overlay render, which is what the player sees.
 *
 * <p>The clock is the JDK's: a wall-clock millisecond is all this needs, and it
 * keeps the measurement independent of the game's own timers.</p>
 */
public final class FrameClock {

    private long lastSample;
    private int frames;
    private int fps;

    public FrameClock() {
        this.lastSample = System.currentTimeMillis();
    }

    public void frame() {
        long now = System.currentTimeMillis();
        frames++;
        long elapsed = now - lastSample;
        if (elapsed >= 1000L) {
            fps = (int) ((frames * 1000L) / Math.max(1L, elapsed));
            frames = 0;
            lastSample = now;
        }
    }

    public int fps() {
        return fps;
    }
}
