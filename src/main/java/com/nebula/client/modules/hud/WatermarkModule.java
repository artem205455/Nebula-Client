package com.nebula.client.modules.hud;

import com.nebula.client.core.Brand;
import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;

/**
 * The wordmark, top-left by default.
 *
 * <p>It is the installer's own lockup: the short product name in uppercase
 * micro-label style, underlined with the accent instead of a second typeface.</p>
 */
public final class WatermarkModule extends HudModule {

    public WatermarkModule() {
        super("watermark", "Watermark", "The Nebula lockup in the corner of the screen.", 4, 4);
    }

    @Override
    public int getWidth() {
        return textWidth(label());
    }

    @Override
    public int getHeight() {
        return 12;
    }

    @Override
    public void renderHud(int x, int y) {
        String label = label();
        Fonts.text(label, x, y, Colors.TEXT, shadow());
        Render2D.rect(x, y + 10, textWidth(label), 1, Colors.accent());
    }

    private String label() {
        return Fonts.uppercase(Brand.SHORT_NAME);
    }
}
