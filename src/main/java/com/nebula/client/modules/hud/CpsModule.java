package com.nebula.client.modules.hud;

import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.input.Mouse;

/**
 * Clicks per second, counted from the mouse's actual button state.
 *
 * <p>A press is the moment the button goes from up to down, sampled on the
 * client tick; a release between two samples cannot invent one. The count is the
 * presses in the last second, which is what every other client means by CPS.</p>
 */
public final class CpsModule extends HudModule {

    private static final long WINDOW_MS = 1000L;

    private final Setting.Bool label =
            new Setting.Bool("label", "Label", true);

    private final List<Long> presses = new ArrayList<Long>();
    private boolean wasDown;

    public CpsModule() {
        super("cps", "CPS", "Clicks per second.", 4, 64);
        add(label);
    }

    @Override
    public void onTick() {
        boolean down = Mouse.isButtonDown(0);
        if (down && !wasDown) {
            presses.add(Long.valueOf(System.currentTimeMillis()));
        }
        wasDown = down;
        long now = System.currentTimeMillis();
        while (!presses.isEmpty() && now - presses.get(0).longValue() > WINDOW_MS) {
            presses.remove(0);
        }
    }

    @Override
    public void onDisable() {
        presses.clear();
        wasDown = false;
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
        int value = presses.size();
        return label.getValue() ? "CPS " + value : Integer.toString(value);
    }
}
