package com.nebula.client.modules.hud;

import com.nebula.client.core.Brand;
import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.BrandMark;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;

/**
 * The wordmark, top-left by default.
 *
 * <p>It is the installer's own lockup: the short product name in uppercase
 * micro-label style, underlined with the accent. What it carries is the
 * player's: the mark, the client version and a short line of their own text,
 * each switchable, so the corner says as much or as little as they want.</p>
 */
public final class WatermarkModule extends HudModule {

    private final Setting.Bool mark =
            add(new Setting.Bool("mark", "Draw the mark", true));
    private final Setting.Bool version =
            add(new Setting.Bool("version", "Client version", false));
    private final Setting.Bool underline =
            add(new Setting.Bool("underline", "Accent underline", true));
    private final Setting.Text extra =
            add(new Setting.Text("extra", "Extra text", ""));

    public WatermarkModule() {
        super("watermark", "Watermark", "The Nebula lockup in the corner of the screen.", 16, 16);
    }

    @Override
    public int getWidth() {
        int mark = markWidth();
        return mark + Math.round(textWidth(label()) * 1.10F);
    }

    @Override
    public int getHeight() {
        return 22;
    }

    @Override
    public void renderHud(int x, int y) {
        int cursor = x;
        if (mark.getValue()) {
            BrandMark.draw(cursor, y, 18.0F);
            cursor += 24;
        }
        String label = label();
        Fonts.textScaled(label, cursor, y + 2, Colors.TEXT, shadow(), 1.10F);
        if (underline.getValue()) {
            Render2D.rounded(cursor, y + 18, Math.max(2, Math.round(textWidth(label) * 1.10F)), 2, 1, Colors.accent());
        }
    }

    private int markWidth() {
        // BrandMark is drawn at 18px and reserves 24px before the wordmark.
        return mark.getValue() ? 24 : 0;
    }

    private String label() {
        StringBuilder text = new StringBuilder(Fonts.uppercase(Brand.SHORT_NAME));
        if (version.getValue()) {
            text.append(' ').append(Brand.VERSION);
        }
        if (!extra.getValue().isEmpty()) {
            text.append(' ').append(extra.getValue());
        }
        return text.toString();
    }
}