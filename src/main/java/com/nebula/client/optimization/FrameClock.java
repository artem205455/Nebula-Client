package com.nebula.client.optimization;

import java.util.function.LongSupplier;

/**
 * Frames per second measured from rendered frames with a monotonic clock.
 * Wall-clock corrections must never make FPS negative or freeze its update.
 */
public final class FrameClock {

    private static final long SECOND_NANOS = 1000000000L;

    private final LongSupplier clock;
    private long lastSample;
    private int frames;
    private int fps;

    public FrameClock() {
        this(System::nanoTime);
    }

    FrameClock(LongSupplier clock) {
        this.clock = clock;
        this.lastSample = clock.getAsLong();
    }

    public void frame() {
        long now = clock.getAsLong();
        frames++;
        long elapsed = now - lastSample;
        if (elapsed >= SECOND_NANOS) {
            fps = (int) Math.min(Integer.MAX_VALUE,
                    Math.round(((double) frames * SECOND_NANOS) / elapsed));
            frames = 0;
            lastSample = now;
        }
    }

    public int fps() {
        return fps;
    }
}
