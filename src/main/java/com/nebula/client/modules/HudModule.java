package com.nebula.client.modules;

import com.nebula.client.core.Client;

/**
 * A module that draws something on the HUD and can be dragged around.
 *
 * <p>Position is stored in HUD units — the coordinates the HUD is laid out in
 * before the interface scale is applied — so raising the scale moves everything
 * proportionally instead of scattering the layout.</p>
 */
public abstract class HudModule extends Module {

    private int x;
    private int y;

    protected HudModule(String id, String name, String description, int defaultX, int defaultY) {
        super(id, name, Category.HUD, description);
        this.x = defaultX;
        this.y = defaultY;
    }

    public abstract int getWidth();

    public abstract int getHeight();

    /** Draws at the given top-left corner, in HUD units. */
    public abstract void renderHud(int x, int y);

    public int getX() {
        return x;
    }

    public void setX(int x) {
        this.x = x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    /** Measure through the optimisation layer: the HUD measures every frame. */
    protected int textWidth(String text) {
        return Client.get().optimizations().width(text);
    }

    protected int textHeight() {
        return 9;
    }

    protected int lineHeight() {
        return 10;
    }

    /** The interface setting for text shadows, applied by every element alike. */
    protected boolean shadow() {
        return Client.get().config().interfaceSettings().isHudShadow();
    }
}
