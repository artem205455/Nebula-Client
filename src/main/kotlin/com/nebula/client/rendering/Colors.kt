package com.nebula.client.rendering

/**
 * The palette, copied from Nebula-Installer's `frontend/dist/styles.css`
 * (`:root`) so both products are visibly the same product.
 *
 * Nothing here is invented: every constant is one of the installer's CSS
 * variables, and the alpha values are that variable's `rgba()` alpha
 * expressed over the same graphite base.
 *
 * The accent is mutable because the interface settings offer the three blues
 * the installer itself uses — `--accent`, `--accent-strong` and `--accent-soft`.
 * No fourth colour exists.
 */
object Colors {

    /** --bg: the graphite the whole window sits on. */
    const val BG: Int = 0xFF0A0E16.toInt()

    /** --text. */
    const val TEXT: Int = 0xFFEDF2F8.toInt()

    /** --dim. */
    const val DIM: Int = 0xFF9AA7B8.toInt()

    /** --accent. */
    const val ACCENT_BLUE: Int = 0xFF168CFF.toInt()

    /** --accent-strong. */
    const val ACCENT_DEEP: Int = 0xFF1264CE.toInt()

    /** --accent-soft. */
    const val ACCENT_SOFT: Int = 0xFF35B8FF.toInt()

    /** --danger. */
    const val DANGER: Int = 0xFFFF8D8D.toInt()

    /** --surface-hover: the resting surface a row or a button sits on. */
    const val SURFACE: Int = 0xFF16202E.toInt()

    /** One step lighter than --surface-hover, for the hovered state. */
    const val SURFACE_HOVER: Int = 0xFF1B2736.toInt()

    /** --line: rgba(173, 198, 228, 0.14). */
    const val LINE: Int = 0x24ADC6E4

    /** The installer's accent shadow, rgba(22, 140, 255, 0.33), as a fill. */
    const val GLOW: Int = 0x55168CFF

    /** --surface: the panel the window draws its columns on. */
    const val PANEL: Int = 0xFA101722.toInt()

    /** The window colour at low opacity, used behind a screen. */
    const val SCRIM: Int = 0xB30A0E16.toInt()

    private var accent = ACCENT_BLUE
    private var accentStrong = ACCENT_DEEP
    private var accentSoft = ACCENT_SOFT

    /**
     * Selects one of the installer's own accent blues and derives the other
     * two from it, the way the installer's gradient pairs `--accent` with
     * `--accent-strong`.
     */
    @JvmStatic
    fun useAccent(color: Int) {
        accent = color
        if (color == ACCENT_SOFT) {
            accentStrong = ACCENT_BLUE
            accentSoft = ACCENT_SOFT
        } else if (color == ACCENT_DEEP) {
            accentStrong = ACCENT_DEEP
            accentSoft = ACCENT_BLUE
        } else {
            accent = ACCENT_BLUE
            accentStrong = ACCENT_DEEP
            accentSoft = ACCENT_SOFT
        }
    }

    @JvmStatic
    fun accent(): Int = accent

    @JvmStatic
    fun accentStrong(): Int = accentStrong

    @JvmStatic
    fun accentSoft(): Int = accentSoft

    @JvmStatic
    fun alpha(argb: Int, alpha: Int): Int {
        return (argb and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)
    }

    /** The window colour at an arbitrary opacity, for a scrim over a screen. */
    @JvmStatic
    fun scrim(alpha: Int): Int = alpha(BG, alpha)

    @JvmStatic
    fun scaleAlpha(argb: Int, factor: Float): Int {
        val a = (((argb ushr 24) and 0xFF) * clamp01(factor)).toInt()
        return alpha(argb, a)
    }

    @JvmStatic
    fun mix(from: Int, to: Int, t: Float): Int {
        val f = clamp01(t)
        val a = (((from ushr 24) and 0xFF) + ((((to ushr 24) and 0xFF) - ((from ushr 24) and 0xFF)) * f)).toInt()
        val r = (((from shr 16) and 0xFF) + ((((to shr 16) and 0xFF) - ((from shr 16) and 0xFF)) * f)).toInt()
        val g = (((from shr 8) and 0xFF) + ((((to shr 8) and 0xFF) - ((from shr 8) and 0xFF)) * f)).toInt()
        val b = ((from and 0xFF) + (((to and 0xFF) - (from and 0xFF)) * f)).toInt()
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun clamp01(value: Float): Float {
        if (value < 0.0F) {
            return 0.0F
        }
        return if (value > 1.0F) 1.0F else value
    }
}
