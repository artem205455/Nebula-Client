package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import java.util.Locale;

/** Heap in use, the number that actually explains a stutter — and the shape
 * that explains it fastest: what is used, what is left, or how much of the
 * heap that is. */
public final class MemoryModule extends HudModule {

    private final Setting.Option show =
            add(new Setting.Option("show", "Show",
                    new String[]{"Used", "Used / total", "Used %"}));

    private String text = "";

    public MemoryModule() {
        super("memory", "Memory", "Java heap in use.", 8, 96);
    }

    @Override
    public void onTick() {
        Runtime runtime = Runtime.getRuntime();
        long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
        long total = runtime.totalMemory() / (1024L * 1024L);
        int percent = total <= 0L ? 0 : (int) ((used * 100L) / total);
        if (show.getIndex() == 1) {
            text = used + " / " + total + " MB";
        } else if (show.getIndex() == 2) {
            text = String.format(Locale.ROOT, "%d%%", Integer.valueOf(percent));
        } else {
            text = used + " MB";
        }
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