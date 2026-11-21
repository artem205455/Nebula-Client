package com.nebula.client.events;

/**
 * Posted once per frame, after the game has drawn its own overlay, in scaled GUI
 * coordinates. This is the only place the HUD may draw.
 */
public final class Render2DEvent extends Event {

    private final int width;
    private final int height;

    public Render2DEvent(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}
