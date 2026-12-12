package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The local clock, because a HUD is read at a glance and a clock is a glance. */
public final class TimeModule extends HudModule {

    private final Setting.Option format =
            add(new Setting.Option("format", "Format", new String[]{"24h", "12h"}));
    private final Setting.Bool seconds =
            add(new Setting.Bool("seconds", "Seconds", false));

    private final SimpleDateFormat clock24 = new SimpleDateFormat("HH:mm", Locale.ROOT);
    private final SimpleDateFormat clock24s = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
    private final SimpleDateFormat clock12 = new SimpleDateFormat("h:mm a", Locale.ROOT);
    private final SimpleDateFormat clock12s = new SimpleDateFormat("h:mm:ss a", Locale.ROOT);
    private final Date sample = new Date();

    private String text = "";

    public TimeModule() {
        super("time", "Clock", "The local time.", 16, 130);
    }

    @Override
    public void onTick() {
        sample.setTime(System.currentTimeMillis());
        boolean meridian = format.getIndex() == 1;
        if (seconds.getValue()) {
            text = (meridian ? clock12s : clock24s).format(sample);
        } else {
            text = (meridian ? clock12 : clock24).format(sample);
        }
    }

    @Override
    public int getWidth() {
        String widest;
        if (format.getIndex() == 1) {
            widest = seconds.getValue() ? "12:59:59 PM" : "12:59 PM";
        } else {
            widest = seconds.getValue() ? "23:59:59" : "23:59";
        }
        return HudText.width("TIME", widest);
    }

    @Override
    public int getHeight() {
        return 18;
    }

    @Override
    public void renderHud(int x, int y) {
        HudText.draw("TIME", text, x, y, shadow());
    }
}