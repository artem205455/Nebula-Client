package com.nebula.client.modules;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;

/**
 * One element of the HUD, which is a system of its own rather than a module that
 * switches the others on and off.
 *
 * <p>Position is stored in HUD units — the coordinates the HUD is laid out in
 * before the interface scale is applied — so raising the scale moves everything
 * proportionally instead of scattering the layout. Scale is the element's own, from
 * {@link #MIN_SCALE} to {@link #MAX_SCALE}, set by the HUD editor or by the
 * element's own setting; the interface scale multiplies it rather than replacing
 * it.</p>
 *
 * <p>The default position is kept as well as the current one, so the HUD editor
 * can put an element back where it started without a second table of numbers to
 * drift from this one.</p>
 */
public abstract class HudModule extends Module {

    /** The smallest an element may be drawn, as a factor of its designed size. */
    public static final float MIN_SCALE = 0.5F;

    /** The largest an element may be drawn. */
    public static final float MAX_SCALE = 2.0F;

    private final int defaultX;
    private final int defaultY;

    private int x;
    private int y;
    private float scale = 1.0F;

    protected HudModule(String id, String name, String description, int defaultX, int defaultY) {
        super(id, name, Category.HUD, description);
        this.defaultX = defaultX;
        this.defaultY = defaultY;
        this.x = defaultX;
        this.y = defaultY;
    }

    /** The width at scale 1, in HUD units. */
    public abstract int getWidth();

    /** The height at scale 1, in HUD units. */
    public abstract int getHeight();

    /** Draws at the given top-left corner, in HUD units, inside the element's scale. */
    public abstract void renderHud(int x, int y);

    public int getX() {
        return x;
    }

    public void setX(int x) {
        if (this.x == x) {
            return;
        }
        this.x = x;
        Dirty.mark();
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        if (this.y == y) {
            return;
        }
        this.y = y;
        Dirty.mark();
    }

    public int getDefaultX() {
        return defaultX;
    }

    public int getDefaultY() {
        return defaultY;
    }

    public float getScale() {
        return scale;
    }

    public void setScale(float scale) {
        float bounded = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
        // A hundredth of a factor is far below one pixel; quantising keeps a
        // dragged scale stable through a save and a reload.
        bounded = Math.round(bounded * 100.0F) / 100.0F;
        if (this.scale == bounded) {
            return;
        }
        this.scale = bounded;
        Dirty.mark();
    }

    /** The width on screen, in HUD units, at the element's own scale. */
    public int getScaledWidth() {
        return Math.max(1, Math.round(getWidth() * scale));
    }

    /** The height on screen, in HUD units, at the element's own scale. */
    public int getScaledHeight() {
        return Math.max(1, Math.round(getHeight() * scale));
    }

    /** Puts the element back at its default position and scale. */
    public void resetPlacement() {
        setX(defaultX);
        setY(defaultY);
        setScale(1.0F);
    }

    /** Restores every element-specific setting to the value declared by its module. */
    public void resetSettings() {
        for (com.nebula.client.modules.setting.Setting setting : getSettings()) {
            setting.reset();
        }
    }

    /** Measure through the optimisation layer: the HUD measures every frame. */
    protected int textWidth(String text) {
        return Client.get().optimizations().width(text);
    }

    protected int textHeight() {
        return 18;
    }

    protected int lineHeight() {
        return 20;
    }

    /** The interface setting for text shadows, applied by every element alike. */
    protected boolean shadow() {
        return Client.get().config().interfaceSettings().isHudShadow();
    }
}
