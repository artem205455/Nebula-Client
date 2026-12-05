package com.nebula.client.modules.hud;

import com.nebula.client.core.Client;
import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;

/**
 * Frames per second.
 *
 * <p>The number is built once per tick, not once per frame: the HUD draws the
 * cached string, which is the whole point of {@code TickThrottle}.</p>
 */
public final class FpsModule extends HudModule {

    private String text = "";

    public FpsModule() {
        super("fps", "FPS", "Frames per second, measured by the client.", 8, 26);
    }

    @Override
    public void onTick() {
        text = Client.get().frames().fps() + " FPS";
    }

    @Override
    public int getWidth() {
        return textWidth(text);
    }

    @Override
    public int getHeight() {
        return textHeight();
    }

    @Override
    public void renderHud(int x, int y) {
        Fonts.text(text, x, y, Colors.TEXT, shadow());
    }
}
