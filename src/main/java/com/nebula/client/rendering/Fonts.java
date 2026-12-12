package com.nebula.client.rendering;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Text, through one of two faces.
 *
 * <p>Two faces exist and the player picks between them in Client settings:
 * {@link NebulaFont}, the product's own bitmap face, and the game's
 * {@link FontRenderer}, which is never removed. The Nebula face is the default
 * because it is the only one of the two that carries Cyrillic; a character it does
 * not carry is drawn with the game's font at the same cursor, so a missing glyph
 * is a fallback rather than a hole.</p>
 *
 * <p>Typography is the installer's <em>rules</em> either way: uppercase
 * micro-labels, a dim colour for secondary text, an accent for the one thing that
 * matters, and no text without a reason. Nothing here is bold, because neither
 * face has a weight.</p>
 */
public final class Fonts {

    /** The line height, in scaled GUI pixels; both faces share it. */
    public static final int HEIGHT = NebulaSansFont.HEIGHT;

    /** The two faces, in the order Client settings offers them. */
    public static final String[] NAMES = {"Nebula font", "Minecraft font"};

    /** Above this many measured strings the tables are dropped; a HUD is far smaller. */
    private static final int CACHE_LIMIT = 512;
    private static final float GAME_FONT_SCALE = 1.8F;

    private static final Map<String, Integer> widths = new HashMap<String, Integer>();
    private static final Map<String, String> truncated = new HashMap<String, String>();

    private static boolean nebula = true;

    private Fonts() {
    }

    /** Selects the face; called from Client settings, and on start from the file. */
    public static void useNebula(boolean value) {
        if (nebula == value) {
            return;
        }
        nebula = value;
        widths.clear();
        truncated.clear();
    }

    public static boolean isNebula() {
        return nebula;
    }

    private static FontRenderer renderer() {
        return Minecraft.getMinecraft().fontRendererObj;
    }

    private static int gameWidth(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        FontRenderer font = renderer();
        return font == null ? 0 : Math.round(font.getStringWidth(text) * GAME_FONT_SCALE);
    }

    public static int width(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        if (!nebula) {
            return gameWidth(text);
        }
        Integer cached = widths.get(text);
        if (cached != null) {
            return cached.intValue();
        }
        int measured = 0;
        for (int i = 0; i < text.length(); i++) {
            measured += advance(text.charAt(i));
        }
        if (widths.size() >= CACHE_LIMIT) {
            widths.clear();
        }
        widths.put(text, Integer.valueOf(measured));
        return measured;
    }

    /** One character's advance in the Nebula face, with the game's as fallback. */
    private static int advance(char character) {
        int advance = NebulaSansFont.advance(character);
        if (advance >= 0) {
            return advance;
        }
        return gameWidth(String.valueOf(character)) + 1;
    }

    public static void text(String text, int x, int y, int color) {
        text(text, x, y, color, false);
    }

    public static void text(String text, int x, int y, int color, boolean shadow) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (!nebula) {
            FontRenderer font = renderer();
            if (font == null) {
                return;
            }
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate((float) x, (float) y, 0.0F);
                GlStateManager.scale(GAME_FONT_SCALE, GAME_FONT_SCALE, 1.0F);
                if (shadow) {
                    font.drawString(text, 1, 1, shadowOf(color));
                }
                font.drawString(text, 0, 0, color);
            } finally {
                GlStateManager.popMatrix();
            }
            return;
        }
        if (shadow) {
            text(text, x + 1, y + 1, shadowOf(color), false);
        }
        // A run of characters the Nebula face carries is one OpenGL batch;
        // anything else is drawn by the game's font at the same cursor, so the
        // two faces share a line without either one shifting the other.
        int cursor = x;
        int run = -1;
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (NebulaSansFont.advance(character) >= 0) {
                if (run < 0) {
                    run = i;
                }
                continue;
            }
            if (run >= 0) {
                NebulaSansFont.draw(text, run, i, cursor, y, color);
                cursor += NebulaSansFont.width(text, run, i);
                run = -1;
            }
            cursor += gameChar(character, cursor, y, color);
        }
        if (run >= 0) {
            NebulaSansFont.draw(text, run, text.length(), cursor, y, color);
        }
    }

    /** One character of a mixed line, drawn by the game's font; returns its advance. */
    private static int gameChar(char character, int x, int y, int color) {
        FontRenderer font = renderer();
        if (font == null) {
            return 0;
        }
        String letter = String.valueOf(character);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate((float) x, (float) y, 0.0F);
            GlStateManager.scale(GAME_FONT_SCALE, GAME_FONT_SCALE, 1.0F);
            font.drawString(letter, 0, 0, color);
        } finally {
            GlStateManager.popMatrix();
        }
        return Math.round(font.getStringWidth(letter) * GAME_FONT_SCALE) + 1;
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
        if (text == null) {
            return null;
        }
        if (maxWidth <= 0) {
            // An empty budget cannot hold the text: returning the whole string
            // here is what let a title spill past its switch on a narrow card.
            return "";
        }
        String key = Integer.toString(maxWidth) + '\u0000' + text;
        String cached = truncated.get(key);
        if (cached != null) {
            return cached;
        }
        String result = text;
        if (width(text) > maxWidth) {
            String ellipsis = "...";
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < text.length(); i++) {
                if (width(builder.toString() + text.charAt(i) + ellipsis) > maxWidth) {
                    break;
                }
                builder.append(text.charAt(i));
            }
            result = builder.append(ellipsis).toString();
        }
        if (truncated.size() >= CACHE_LIMIT) {
            truncated.clear();
        }
        truncated.put(key, result);
        return result;
    }


    /** Width measured in the same scaled pixel space used by textScaled. */
    public static int widthScaled(String text, float scale) {
        return Math.round(width(text) * safeScale(scale));
    }

    /** Draws one line at a uniform UI scale without changing the caller's matrix. */
    public static void textScaled(String text, int x, int y, int color,
            boolean shadow, float scale) {
        float factor = safeScale(scale);
        if (factor == 1.0F) {
            text(text, x, y, color, shadow);
            return;
        }
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate((float) x, (float) y, 0.0F);
            GlStateManager.scale(factor, factor, 1.0F);
            text(text, 0, 0, color, shadow);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    public static void centeredScaled(String text, int centerX, int y, int color,
            boolean shadow, float scale) {
        textScaled(text, centerX - (widthScaled(text, scale) / 2), y,
                color, shadow, scale);
    }

    public static void rightScaled(String text, int rightX, int y, int color,
            boolean shadow, float scale) {
        textScaled(text, rightX - widthScaled(text, scale), y,
                color, shadow, scale);
    }

    public static String truncateScaled(String text, int maxWidth, float scale) {
        float factor = safeScale(scale);
        return truncate(text, Math.max(1, (int) (maxWidth / factor)));
    }

    private static float safeScale(float scale) {
        if (Float.isNaN(scale) || Float.isInfinite(scale)) {
            return 1.0F;
        }
        return Math.max(0.25F, Math.min(2.25F, scale));
    }

    public static String uppercase(String text) {
        return text == null ? "" : text.toUpperCase(java.util.Locale.ROOT);
    }

    private static int shadowOf(int color) {
        // A shadow must never become more opaque than its source text.
        return (color & 0xFF000000) | ((color & 0x00FCFCFC) >> 2);
    }
}
