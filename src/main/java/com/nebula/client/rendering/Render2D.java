package com.nebula.client.rendering;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;

/**
 * Flat two-dimensional drawing: rectangles, gradients, hairlines, outlines and a
 * scissor.
 *
 * <p>Shapes delegate to the game's own {@code Gui} primitives, which is what
 * every vanilla screen draws with, so no second renderer is introduced and no
 * shader is required. The installer's surfaces are flat rectangles and hairlines
 * with a single accent gradient; that is exactly what this class can express.</p>
 */
public final class Render2D extends Gui {

    private static final Render2D DELEGATE = new Render2D();

    private static ScaledResolution resolution;
    private static int resolutionWidth = -1;
    private static int resolutionHeight = -1;
    private static int resolutionGuiScale = Integer.MIN_VALUE;
    private static boolean resolutionUnicodeFont;
    private static int scissorDepth;

    private Render2D() {
    }

    /**
     * The screen resolution, measured once per resize rather than per call.
     *
     * <p>A {@code ScaledResolution} reads the window size, the scale factor and
     * the game's settings; the HUD asks for the size of the screen several times
     * in every frame, and constructing one per call was an object per frame for a
     * number that only changes when the window does.</p>
     */
    private static ScaledResolution scaled() {
        Minecraft mc = Minecraft.getMinecraft();
        int guiScale = mc.gameSettings == null ? 0 : mc.gameSettings.guiScale;
        boolean unicodeFont = mc.gameSettings != null && mc.gameSettings.forceUnicodeFont;
        if (resolution == null || resolutionWidth != mc.displayWidth
                || resolutionHeight != mc.displayHeight || resolutionGuiScale != guiScale
                || resolutionUnicodeFont != unicodeFont) {
            resolution = new ScaledResolution(mc);
            resolutionWidth = mc.displayWidth;
            resolutionHeight = mc.displayHeight;
            resolutionGuiScale = guiScale;
            resolutionUnicodeFont = unicodeFont;
        }
        return resolution;
    }

    public static int scaledWidth() {
        return scaled().getScaledWidth();
    }

    public static int scaledHeight() {
        return scaled().getScaledHeight();
    }

    public static void rect(int x, int y, int width, int height, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        DELEGATE.drawRect(x, y, x + width, y + height, color);
    }

    /** A vertical gradient, top to bottom — the installer's button fill. */
    public static void gradient(int x, int y, int width, int height, int top, int bottom) {
        if (width <= 0 || height <= 0) {
            return;
        }
        DELEGATE.drawGradientRect(x, y, x + width, y + height, top, bottom);
    }

    /** A left-to-right gradient, drawn as narrow vertical slices. */
    public static void horizontalGradient(int x, int y, int width, int height, int left, int right) {
        if (width <= 0 || height <= 0) {
            return;
        }
        int step = Math.max(1, width / 32);
        for (int dx = 0; dx < width; dx += step) {
            int sliceWidth = Math.min(step, width - dx);
            float t = (dx + (sliceWidth * 0.5F)) / width;
            rect(x + dx, y, sliceWidth, height, Colors.mix(left, right, t));
        }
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

    /**
     * A filled rectangle with its corners cut back by a few pixels, row by row.
     *
     * <p>The ClickGUI's panel is the one surface that is not a plain rectangle:
     * the reference rounds it by about four pixels. Each row's inset follows a
     * quarter circle, so the corner is a curve rather than a staircase.</p>
     */
    public static void rounded(int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        int r = Math.min(radius, Math.min(width / 2, height / 2));
        if (r <= 0) {
            rect(x, y, width, height, color);
            return;
        }
        rect(x, y + r, width, height - (2 * r), color);
        for (int i = 0; i < r; i++) {
            int dy = r - i - 1;
            int inset = r - (int) Math.round(Math.sqrt(((double) r * r) - ((double) dy * dy)));
            rect(x + inset, y + i, width - (2 * inset), 1, color);
            rect(x + inset, y + height - 1 - i, width - (2 * inset), 1, color);
        }
    }

    /** A rounded surface with a one-pixel border of its own colour. */
    public static void panel(int x, int y, int width, int height, int radius, int fill, int border) {
        rounded(x, y, width, height, radius, border);
        rounded(x + 1, y + 1, width - 2, height - 2, Math.max(0, radius - 1), fill);
    }

    /**
     * The accent glow the installer puts under the logo and the primary button:
     * a few stacked translucent rectangles, widening outwards.
     */
    public static void glow(int x, int y, int width, int height, int color) {
        int spread = 3;
        for (int i = spread; i >= 1; i--) {
            int alpha = (int) ((color >>> 24) * (0.12F * (spread - i + 1)));
            rect(x - i, y - i, width + (i * 2), height + (i * 2), Colors.alpha(color, alpha));
        }
    }

    /**
     * Clips subsequent drawing to a rectangle, in scaled GUI coordinates.
     *
     * <p>The rectangle is clamped to the screen first: a scissor box that reaches
     * past an edge produces a clip region the driver need not honour, which
     * shows up as a panel that draws outside its own bounds.</p>
     */
    public static void scissorStart(int x, int y, int width, int height) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = scaled();
        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();
        float scaleX = mc.displayWidth / (float) Math.max(1, screenWidth);
        float scaleY = mc.displayHeight / (float) Math.max(1, screenHeight);

        int x0 = Math.max(0, Math.min(screenWidth, x));
        int y0 = Math.max(0, Math.min(screenHeight, y));
        int x1 = Math.max(0, Math.min(screenWidth, x + width));
        int y1 = Math.max(0, Math.min(screenHeight, y + height));
        int clippedWidth = Math.max(0, x1 - x0);
        int clippedHeight = Math.max(0, y1 - y0);
        int glX = (int) Math.floor(x0 * scaleX);
        int glRight = (int) Math.ceil((x0 + clippedWidth) * scaleX);
        int glTop = (int) Math.floor(y0 * scaleY);
        int glBottom = (int) Math.ceil((y0 + clippedHeight) * scaleY);
        int glY = mc.displayHeight - glBottom;

        // Keep the caller's clip rectangle and enable state intact. A plain
        // glDisable here used to erase a scissor owned by a parent screen.
        // Use the actual framebuffer-to-GUI ratio rather than scaleFactor: the
        // latter can overshoot the framebuffer by a pixel after ScaledResolution
        // rounds odd display sizes upward.
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        scissorDepth++;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(glX, glY, Math.max(0, glRight - glX),
                Math.max(0, glBottom - glTop));
    }

    public static void scissorEnd() {
        if (scissorDepth <= 0) {
            return;
        }
        scissorDepth--;
        GL11.glPopAttrib();
    }
}
