package com.nebula.client.modules.hud;

import com.nebula.client.core.Client;
import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;

/**
 * Frames per second.
 *
 * <p>The number is built once per tick, not once per frame: the HUD draws the
 * cached string, which is the whole point of {@code TickThrottle}. The format
 * is the player's — the bare number, "59 FPS" or "FPS 59" — because the element
 * is read at a glance and which glance it serves is not the same for everyone.</p>
 */
public final class FpsModule extends HudModule {

    private final Setting.Option format =
            add(new Setting.Option("format", "Format",
                    new String[]{"59 FPS", "FPS 59", "59"}));

    private String text = "";

    public FpsModule() {
        super("fps", "FPS", "Frames per second, measured by the client.", 16, 42);
    }

    @Override
    public void onTick() {
        int value = Client.get().frames().fps();
        if (format.getIndex() == 1) {
            text = "FPS " + value;
        } else if (format.getIndex() == 2) {
            text = Integer.toString(value);
        } else {
            text = value + " FPS";
        }
    }

    @Override
    public int getWidth() {
        String widest = format.getIndex() == 1 ? "FPS 9999"
                : (format.getIndex() == 2 ? "9999" : "9999 FPS");
        return HudText.singleWidth(widest);
    }

    @Override
    public int getHeight() {
        return 18;
    }

    @Override
    public void renderHud(int x, int y) {
        HudText.drawSingle(text, x, y, Colors.TEXT, shadow());
    }
}