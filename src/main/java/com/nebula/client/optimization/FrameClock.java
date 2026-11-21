package com.nebula.client.optimization;

import net.minecraft.client.Minecraft;

/**
 * Frames per second, measured by the client rather than read from the debug
 * overlay: the number the HUD shows is the number of frames actually handed to
 * the overlay render, which is what the player sees.
 */
public final class FrameClock {

    private long lastSample;
    private int frames;
    private int fps;

    public FrameClock() {
        this.lastSample = Minecraft.getSystemTime();
    }

    public void frame() {
        long now = Minecraft.getSystemTime();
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
