package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;

/** Heap in use, the number that actually explains a stutter. */
public final class MemoryModule extends HudModule {

    private String text = "";

    public MemoryModule() {
        super("memory", "Memory", "Java heap in use.", 8, 96);
    }

    @Override
    public void onTick() {
        Runtime runtime = Runtime.getRuntime();
        long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
        text = used + " MB";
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
        Fonts.text(text, x, y, Colors.DIM, shadow());
    }
}
