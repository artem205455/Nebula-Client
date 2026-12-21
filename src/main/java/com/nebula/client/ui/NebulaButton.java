package com.nebula.client.ui;

import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;

/**
 * The installer's button: a flat surface with a hairline, or the one accent
 * gradient on the screen that actually moves the flow forward.
 */
public final class NebulaButton {

    private final String label;
    private final Runnable action;

    private int x;
    private int y;
    private int width;
    private int height = 24;
    private boolean primary;
    private boolean enabled = true;
    private float hover;

    public NebulaButton(String label, Runnable action) {
        this.label = label;
        this.action = action;
    }

    public NebulaButton at(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = width;
        return this;
    }

    public NebulaButton height(int height) {
        this.height = height;
        return this;
    }

    public NebulaButton primary() {
        this.primary = true;
        return this;
    }

    public NebulaButton enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public void draw(int mouseX, int mouseY, float dt) {
        boolean over = enabled && contains(mouseX, mouseY);
        hover = Animations.approach(hover, over ? 1.0F : 0.0F, 8.0F, dt);

        int fill = primary
                ? Colors.mix(Colors.accentStrong(), Colors.accent(), hover)
                : Colors.mix(Colors.SURFACE, Colors.SURFACE_HOVER, hover);
        int border = primary ? Colors.accentSoft()
                : Colors.mix(Colors.LINE, Colors.alpha(Colors.accent(), 0x88), hover);
        Render2D.panel(x, y, width, height, 4, fill, border);

        int textColour = !enabled ? Colors.DIM : (primary ? 0xFFFFFFFF : Colors.mix(Colors.DIM, Colors.TEXT, hover));
        Fonts.centered(label, x + (width / 2), y + ((height - 8) / 2), textColour, false);
    }

    public boolean click(int mouseX, int mouseY) {
        if (!enabled || !contains(mouseX, mouseY)) {
            return false;
        }
        action.run();
        return true;
    }

    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
