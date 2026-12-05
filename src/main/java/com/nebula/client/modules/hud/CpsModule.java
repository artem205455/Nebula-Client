package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;

/**
 * Clicks per second, counted from the mouse's actual button state.
 *
 * <p>The number is sampled on the client tick, by the same counter the Keystrokes
 * element reads, so the two never disagree about how many clicks there were.</p>
 */
public final class CpsModule extends HudModule {

    private final Setting.Bool label =
            new Setting.Bool("label", "Label", true);

    private final Clicks clicks = new Clicks();

    public CpsModule() {
        super("cps", "CPS", "Clicks per second.", 8, 110);
        add(label);
    }

    @Override
    public void onTick() {
        clicks.sample();
    }

    @Override
    public void onDisable() {
        clicks.clear();
    }

    @Override
    public int getWidth() {
        return textWidth(text()) + 4;
    }

    @Override
    public int getHeight() {
        return textHeight();
    }

    @Override
    public void renderHud(int x, int y) {
        Fonts.text(text(), x, y, Colors.TEXT, shadow());
    }

    private String text() {
        int value = clicks.count();
        return label.getValue() ? "CPS " + value : Integer.toString(value);
    }
}
