package com.nebula.client.rendering;

/**
 * The palette, copied from Nebula-Installer's <code>frontend/dist/styles.css</code>
 * (<code>:root</code>) so both products are visibly the same product.
 *
 * <p>Nothing here is invented: every constant is one of the installer's CSS
 * variables, and the alpha values are that variable's <code>rgba()</code> alpha
 * expressed over the same graphite base.</p>
 *
 * <p>The accent is mutable because the interface settings offer the three blues
 * the installer itself uses — {@code --accent}, {@code --accent-strong} and
 * {@code --accent-soft}. No fourth colour exists.</p>
 */
public final class Colors {

    /** --bg: the graphite the whole window sits on. */
    public static final int BG = 0xFF0A0E16;
    /** --text. */
    public static final int TEXT = 0xFFEDF2F8;
    /** --dim. */
    public static final int DIM = 0xFF9AA7B8;
    /** --accent. */
    public static final int ACCENT_BLUE = 0xFF168CFF;
    /** --accent-strong. */
    public static final int ACCENT_DEEP = 0xFF1264CE;
    /** --accent-soft. */
    public static final int ACCENT_SOFT = 0xFF35B8FF;
    /** --danger. */
    public static final int DANGER = 0xFFFF8D8D;

    /** --surface-hover: the resting surface a row or a button sits on. */
    public static final int SURFACE = 0xFF16202E;
    /** One step lighter than --surface-hover, for the hovered state. */
    public static final int SURFACE_HOVER = 0xFF1B2736;
    /** --line: rgba(173, 198, 228, 0.14). */
    public static final int LINE = 0x24ADC6E4;

    /** The installer's accent shadow, rgba(22, 140, 255, 0.33), as a fill. */
    public static final int GLOW = 0x55168CFF;
    /** --surface: the panel the window draws its columns on. */
    public static final int PANEL = 0xFA101722;
    /** The window colour at low opacity, used behind a screen. */
    public static final int SCRIM = 0xB30A0E16;

    private static int accent = ACCENT_BLUE;
    private static int accentStrong = ACCENT_DEEP;
    private static int accentSoft = ACCENT_SOFT;

    private Colors() {
    }

    /**
     * Selects one of the installer's own accent blues and derives the other two
     * from it, the way the installer's gradient pairs {@code --accent} with
     * {@code --accent-strong}.
     */
    public static void useAccent(int color) {
        accent = color;
        if (color == ACCENT_SOFT) {
            accentStrong = ACCENT_BLUE;
            accentSoft = ACCENT_SOFT;
        } else if (color == ACCENT_DEEP) {
            accentStrong = ACCENT_DEEP;
            accentSoft = ACCENT_BLUE;
        } else {
            accent = ACCENT_BLUE;
            accentStrong = ACCENT_DEEP;
            accentSoft = ACCENT_SOFT;
        }
    }

    public static int accent() {
        return accent;
    }

    public static int accentStrong() {
        return accentStrong;
    }

    public static int accentSoft() {
        return accentSoft;
    }

    public static int alpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    /** The window colour at an arbitrary opacity, for a scrim over a screen. */
    public static int scrim(int alpha) {
        return alpha(BG, alpha);
    }

    public static int scaleAlpha(int argb, float factor) {
        int a = (int) (((argb >>> 24) & 0xFF) * clamp01(factor));
        return alpha(argb, a);
    }

    public static int mix(int from, int to, float t) {
        float f = clamp01(t);
        int a = (int) (((from >>> 24) & 0xFF) + ((((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * f));
        int r = (int) (((from >> 16) & 0xFF) + ((((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * f));
        int g = (int) (((from >> 8) & 0xFF) + ((((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * f));
        int b = (int) ((from & 0xFF) + (((to & 0xFF) - (from & 0xFF)) * f));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static float clamp01(float value) {
        if (value < 0.0F) {
            return 0.0F;
        }
        return value > 1.0F ? 1.0F : value;
    }
}
