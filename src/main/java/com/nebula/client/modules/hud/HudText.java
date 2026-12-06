package com.nebula.client.modules.hud;

import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;

/** Shared text-only HUD typography: quiet label, blue divider, readable value. */
public final class HudText {

    private static final float SCALE = 1.25F;
    private static final int GAP = 7;

    private HudText() {
    }

    public static int width(String label, String value) {
        return Fonts.widthScaled(label.toUpperCase(java.util.Locale.ROOT), SCALE)
                + GAP + 2 + GAP + Fonts.widthScaled(value, SCALE);
    }

    public static void draw(String label, String value, int x, int y, boolean shadow) {
        String caption = label.toUpperCase(java.util.Locale.ROOT);
        Fonts.textScaled(caption, x, y, Colors.DIM, shadow, SCALE);
        int dividerX = x + Fonts.widthScaled(caption, SCALE) + GAP;
        Render2D.rounded(dividerX, y + 3, 2, 8, 1, Colors.accentSoft());
        Fonts.textScaled(value, dividerX + GAP + 2, y, Colors.TEXT, shadow, SCALE);
    }

    public static int singleWidth(String text) {
        return 8 + Fonts.widthScaled(text, SCALE);
    }

    public static void drawSingle(String text, int x, int y, int color, boolean shadow) {
        Render2D.rounded(x, y + 3, 2, 8, 1, Colors.accent());
        Fonts.textScaled(text, x + 8, y, color, shadow, SCALE);
    }
}
