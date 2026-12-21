package com.nebula.client.rendering;

import dev.xavier.stein.loader.api.Render;
import dev.xavier.stein.loader.api.Typeface;
import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Text, through one of two faces.
 *
 * <p>Two faces exist and the player picks between them in Client settings:
 * Stein's own interface face ({@link Typeface#TEXT}), and the game's own font
 * through the five-argument {@link Render#text}. Stein's face is the default
 * because it is the product face: it is drawn by Stein GFX, so a screen or a HUD
 * element never touches OpenGL to write a string.</p>
 *
 * <p>The old Nebula bitmap face and its OpenGL atlas are gone: under Stein GFX
 * a mod that draws textured quads itself may draw nothing. The interface face
 * is scaled so that one line keeps the 18-pixel line height the layouts were
 * designed for, whatever height Stein's face answers at scale 1. Widths,
 * truncation and labels are cached and measured against that same scale.</p>
 *
 * <p>Typography is the installer's <em>rules</em> either way: uppercase
 * micro-labels, a dim colour for secondary text, an accent for the one thing
 * that matters, and no text without a reason. Nothing here is bold, because
 * neither face has a weight.</p>
 */
public final class Fonts {

    /** The line height, in scaled GUI pixels; the layouts are designed for it. */
    public static final int HEIGHT = 18;

    /** The two faces, in the order Client settings offers them. */
    public static final String[] NAMES = {"Nebula font", "Minecraft font"};

    /** Above this many measured strings the tables are dropped; a HUD is far smaller. */
    private static final int CACHE_LIMIT = 512;

    /** The game's font is drawn at 1.8× so it matches the interface line height. */
    private static final float GAME_FONT_SCALE = 1.8F;

    private static final Typeface FACE = Typeface.TEXT;

    private static final Map<String, Integer> widths = new HashMap<String, Integer>();
    private static final Map<String, String> truncated = new HashMap<String, String>();

    private static boolean nebula = true;

    /** The scale that makes Stein's face exactly {@link #HEIGHT} pixels high. */
    private static float faceScale = 1.0F;
    private static boolean faceScaleKnown;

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

    private static float faceScale() {
        if (!faceScaleKnown) {
            // Render.fontHeight is valid only while the game is drawing; the
            // first call happens from a frame, and the fallback keeps a bad
            // answer from producing a zero scale.
            float height = Render.textHeight(FACE, 1.0F);
            if (height > 0.0F) {
                faceScale = Math.max(0.5F, Math.min(4.0F, HEIGHT / height));
                faceScaleKnown = true;
            }
        }
        return faceScale;
    }

    /** Width of one string at scale 1.0 of the chosen face. */
    private static int baseWidth(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        if (nebula) {
            return Math.round(Render.textWidth(text, FACE, faceScale()));
        }
        return Math.round(Render.textWidth(text) * GAME_FONT_SCALE);
    }

    public static int width(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        Integer cached = widths.get(text);
        if (cached != null) {
            return cached.intValue();
        }
        int measured = baseWidth(text);
        if (widths.size() >= CACHE_LIMIT) {
            widths.clear();
        }
        widths.put(text, Integer.valueOf(measured));
        return measured;
    }

    public static void text(String text, int x, int y, int color) {
        text(text, x, y, color, false);
    }

    public static void text(String text, int x, int y, int color, boolean shadow) {
        drawAt(text, x, y, color, shadow, 1.0F);
    }

    /** Draws one line at {@code scale} relative to the 18-pixel interface size. */
    private static void drawAt(String text, int x, int y, int color,
            boolean shadow, float scale) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (nebula) {
            float factor = faceScale() * safeScale(scale);
            if (shadow) {
                Render.text(text, x + 1, y + 1, shadowOf(color), FACE, factor);
            }
            Render.text(text, x, y, color, FACE, factor);
            return;
        }
        float factor = GAME_FONT_SCALE * safeScale(scale);
        Render.push();
        try {
            Render.translate(x, y);
            Render.scale(factor);
            Render.text(text, 0, 0, color, shadow);
        } finally {
            Render.pop();
        }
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

    /**
     * Fits text into a width, with an ellipsis: a long path must not spill out
     * of a panel. The measurement is passed in so the rule is checked without
     * a renderer.
     */
    static String truncate(String text, int maxWidth, ToIntFunction<String> measure) {
        if (text == null) {
            return null;
        }
        if (maxWidth <= 0) {
            // An empty budget cannot hold the text: returning the whole string
            // here is what let a title spill past its switch on a narrow card.
            return "";
        }
        if (measure.applyAsInt(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (measure.applyAsInt(builder.toString() + text.charAt(i) + ellipsis) > maxWidth) {
                break;
            }
            builder.append(text.charAt(i));
        }
        return builder.append(ellipsis).toString();
    }

    /** Fits text into a width, with an ellipsis. */
    public static String truncate(String text, int maxWidth) {
        if (text == null) {
            return null;
        }
        if (maxWidth <= 0) {
            return "";
        }
        String key = Integer.toString(maxWidth) + '\u0000' + text;
        String cached = truncated.get(key);
        if (cached != null) {
            return cached;
        }
        String result = truncate(text, maxWidth, Fonts::width);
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

    /** Draws one line at a uniform UI scale without changing the caller's transform. */
    public static void textScaled(String text, int x, int y, int color,
            boolean shadow, float scale) {
        drawAt(text, x, y, color, shadow, scale);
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
