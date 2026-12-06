package com.nebula.client.optimization;

import com.nebula.client.rendering.Fonts;
import java.util.HashMap;
import java.util.Map;

/**
 * The client's performance switches, and the only place that knows what they are
 * currently set to.
 *
 * <p>Both optimisations are invisible: neither changes how the game plays, and
 * neither writes to a vanilla setting, so a crash cannot leave the game in a
 * modified state. What they do is measured and described in the modules that
 * turn them on.</p>
 */
public final class OptimizationManager {

    /** Above this many cached widths the table is dropped; a HUD has far fewer strings. */
    private static final int WIDTH_CACHE_LIMIT = 512;

    private final Map<String, Integer> widths = new HashMap<String, Integer>();

    private boolean hudCaching;
    private int tickDivisor = 1;
    /** Hides the HUD while the debug screen is open; the HUD optimizer owns it. */
    private boolean debugSkip;

    public boolean isHudCaching() {
        return hudCaching;
    }

    public void setHudCaching(boolean hudCaching) {
        this.hudCaching = hudCaching;
        if (!hudCaching) {
            widths.clear();
        }
    }

    public int getTickDivisor() {
        return tickDivisor;
    }

    public void setTickDivisor(int tickDivisor) {
        this.tickDivisor = tickDivisor < 1 ? 1 : tickDivisor;
    }

    public boolean isDebugSkip() {
        return debugSkip;
    }

    public void setDebugSkip(boolean debugSkip) {
        this.debugSkip = debugSkip;
    }

    /**
     * String width, cached while HUD caching is on. A HUD element measures its
     * own text every frame; caching turns that into one lookup per distinct
     * string instead of one glyph pass per frame.
     */
    public int width(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        if (!hudCaching) {
            return Fonts.width(text);
        }
        Integer cached = widths.get(text);
        if (cached != null) {
            return cached.intValue();
        }
        int measured = Fonts.width(text);
        if (widths.size() >= WIDTH_CACHE_LIMIT) {
            widths.clear();
        }
        widths.put(text, Integer.valueOf(measured));
        return measured;
    }

    /** A short line for the settings screen. */
    public String describe() {
        StringBuilder text = new StringBuilder();
        text.append(hudCaching ? "HUD cache on" : "HUD cache off");
        text.append(", ticks at ").append(20 / (tickDivisor < 1 ? 1 : tickDivisor)).append(" Hz");
        return text.toString();
    }
}
