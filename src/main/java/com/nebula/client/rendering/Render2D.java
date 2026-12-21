package com.nebula.client.rendering;

import dev.xavier.stein.loader.api.Render;

/**
 * Flat two-dimensional drawing: rectangles, gradients, hairlines, rounded
 * surfaces and a clip rectangle.
 *
 * <p>Everything delegates to the Stein drawing API ({@link Render}). The game
 * runs on Stein GFX, the only renderer: its fixed-function pipeline and the
 * game's {@code Gui.drawRect} are not available to a mod, and direct OpenGL
 * calls draw nothing. Shapes are ARGB rectangles; a rounded corner is drawn by
 * {@link Render#roundRect}, and a panel is a rounded surface with a one-pixel
 * border of its own colour.</p>
 */
public final class Render2D {

    private static int clipDepth;

    private Render2D() {
    }

    public static int scaledWidth() {
        return Render.guiWidth();
    }

    public static int scaledHeight() {
        return Render.guiHeight();
    }

    public static void rect(int x, int y, int width, int height, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Render.rect(x, y, width, height, color);
    }

    /** A vertical gradient, top to bottom — the installer's button fill. */
    public static void gradient(int x, int y, int width, int height, int top, int bottom) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Render.gradient(x, y, width, height, top, bottom, true);
    }

    /** A left-to-right gradient, top to bottom of the surface untouched. */
    public static void horizontalGradient(int x, int y, int width, int height, int left, int right) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Render.gradient(x, y, width, height, left, right, false);
    }

    /** A one-pixel hairline, the installer's {@code --line}. */
    public static void hairline(int x, int y, int width) {
        rect(x, y, width, 1, Colors.LINE);
    }

    /** A one-pixel border, four hairlines. */
    public static void outline(int x, int y, int width, int height, int color) {
        rect(x, y, width, 1, color);
        rect(x, y + height - 1, width, 1, color);
        rect(x, y + 1, 1, height - 2, color);
        rect(x + width - 1, y + 1, 1, height - 2, color);
    }

    /** A filled rectangle with its corners cut back by {@code radius} pixels. */
    public static void rounded(int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Render.roundRect(x, y, width, height, Math.max(0, radius), color);
    }

    /** A rounded surface with a one-pixel border of its own colour. */
    public static void panel(int x, int y, int width, int height, int radius, int fill, int border) {
        if (width <= 0 || height <= 0) {
            return;
        }
        rounded(x, y, width, height, radius, border);
        if (width > 2 && height > 2) {
            rounded(x + 1, y + 1, width - 2, height - 2, Math.max(0, radius - 1), fill);
        }
    }

    /**
     * The accent glow the installer puts under the logo and the primary button:
     * a few stacked translucent rounded surfaces, widening outwards.
     */
    public static void glow(int x, int y, int width, int height, int color) {
        int spread = 3;
        int radius = Math.min(8, Math.min(width, height) / 2);
        for (int i = spread; i >= 1; i--) {
            int alpha = (int) ((color >>> 24) * (0.12F * (spread - i + 1)));
            rounded(x - i, y - i, width + (i * 2), height + (i * 2),
                    radius + i, Colors.alpha(color, alpha));
        }
    }

    /**
     * Clips subsequent drawing to a rectangle, in scaled GUI coordinates.
     *
     * <p>The rectangle is clamped to the screen first: a clip that reaches past
     * an edge is a clipped surface at the wrong place. Nested calls share one
     * clip because the renderer keeps a single clip stack; the outer rectangle
     * stays in force until the last matching {@link #scissorEnd()}.</p>
     */
    public static void scissorStart(int x, int y, int width, int height) {
        if (clipDepth++ > 0) {
            return;
        }
        int screenWidth = scaledWidth();
        int screenHeight = scaledHeight();
        int x0 = Math.max(0, Math.min(screenWidth, x));
        int y0 = Math.max(0, Math.min(screenHeight, y));
        int x1 = Math.max(x0, Math.min(screenWidth, x + width));
        int y1 = Math.max(y0, Math.min(screenHeight, y + height));
        Render.clip(x0, y0, x1 - x0, y1 - y0);
    }

    public static void scissorEnd() {
        if (clipDepth <= 0) {
            return;
        }
        if (--clipDepth == 0) {
            Render.unclip();
        }
    }

    /** Pushes the current transform, then translates by {@code (x, y)}. */
    public static void push() {
        Render.push();
    }

    public static void translate(float x, float y) {
        Render.translate(x, y);
    }

    public static void scale(float factor) {
        Render.scale(factor);
    }

    public static void pop() {
        Render.pop();
    }
}
