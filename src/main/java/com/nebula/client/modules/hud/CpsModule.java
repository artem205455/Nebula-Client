package com.nebula.client.modules.hud;

import com.nebula.client.core.Client;
import com.nebula.client.core.MouseClicks;
import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;

/**
 * Clicks per second, counted by the client's one shared counter.
 *
 * <p>Every module that cares how fast the player clicks reads the same number:
 * the counter lives on the client, is sampled on the frame and the tick, and
 * counts the real up-to-down edges of the left and right mouse buttons inside
 * a sliding one-second window. Which of the two buttons — or both — the
 * element shows is the player's choice.</p>
 */
public final class CpsModule extends HudModule {

    private final Setting.Option mode =
            add(new Setting.Option("mode", "Buttons", new String[]{"Both", "Left", "Right"}));
    private final Setting.Bool label =
            add(new Setting.Bool("label", "Label", true));

    public CpsModule() {
        super("cps", "CPS", "Clicks per second.", 8, 110);
    }

    @Override
    public int getWidth() {
        return textWidth(text());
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
        int value;
        if (mode.getIndex() == 1) {
            value = Client.get().clicks().count(MouseClicks.LEFT);
        } else if (mode.getIndex() == 2) {
            value = Client.get().clicks().count(MouseClicks.RIGHT);
        } else {
            value = Client.get().clicks().total();
        }
        return label.getValue() ? "CPS " + value : Integer.toString(value);
    }
}