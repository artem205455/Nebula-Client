package com.nebula.client.rendering;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * Text, through the game's own font.
 *
 * <p>Minecraft 1.8.9 has a single bitmap font; the installer's Segoe UI is not
 * available in game. The typography therefore reproduces the installer's
 * <em>rules</em> rather than its font file: uppercase micro-labels, a dim colour
 * for secondary text, an accent for the one thing that matters, and no text
 * without a reason.</p>
 */
public final class Fonts {

    /** The font's line height, in scaled GUI pixels. */
    public static final int HEIGHT = 9;

    private Fonts() {
    }

    private static FontRenderer renderer() {
        return Minecraft.getMinecraft().fontRendererObj;
    }

    public static int width(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        FontRenderer font = renderer();
        return font == null ? 0 : font.getStringWidth(text);
    }

    public static void text(String text, int x, int y, int color) {
        text(text, x, y, color, false);
    }

    public static void text(String text, int x, int y, int color, boolean shadow) {
        if (text == null || text.isEmpty()) {
            return;
        }
        FontRenderer font = renderer();
        if (font == null) {
            return;
        }
        if (shadow) {
            font.drawString(text, x + 1, y + 1, shadowOf(color));
        }
        font.drawString(text, x, y, color);
    }

    public static void centered(String text, int centerX, int y, int color, boolean shadow) {
        text(text, centerX - (width(text) / 2), y, color, shadow);
    }

    public static void right(String text, int rightX, int y, int color, boolean shadow) {
        text(text, rightX - width(text), y, color, shadow);
    }

    /** The installer's label style: small, spaced out, never shouting. */
    public static void label(String text, int x, int y, int color) {
        text(uppercase(text), x, y, color, false);
    }

    /** Fits text into a width, with an ellipsis: a long path must not spill out of a panel. */
    public static String truncate(String text, int maxWidth) {
        if (text == null || maxWidth <= 0 || width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (width(builder.toString() + text.charAt(i) + ellipsis) > maxWidth) {
                break;
            }
            builder.append(text.charAt(i));
        }
        return builder.append(ellipsis).toString();
    }

    public static String uppercase(String text) {
        return text == null ? "" : text.toUpperCase(java.util.Locale.ROOT);
    }

    private static int shadowOf(int color) {
        return ((color & 0xFCFCFC) >> 2) | 0xFF000000;
    }
}
