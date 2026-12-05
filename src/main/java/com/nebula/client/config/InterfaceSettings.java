package com.nebula.client.config;

import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Interface preferences: HUD scale, whether HUD elements sit on a surface, text
 * shadows, the accent, the font, and whether screens animate.
 *
 * <p>These belong to the client, not to a profile: switching a profile changes
 * what the client does, not how it looks while doing it. They are edited on the
 * client settings screen and stored in {@code settings.json} under
 * {@code interface}.</p>
 */
public final class InterfaceSettings {

    private final Setting.Num hudScale =
            new Setting.Num("hudScale", "HUD scale", 1.0D, 0.75D, 2.0D, 0.25D);
    /**
     * Off by default: a HUD of plain text is the reference, and a plate behind
     * every element turned the HUD into a stack of boxes. The switch stays, so a
     * player who wants surfaces gets all of them from one place.
     */
    private final Setting.Bool hudBackground =
            new Setting.Bool("hudBackground", "HUD background", false);
    private final Setting.Bool hudShadow =
            new Setting.Bool("hudShadow", "Text shadow", true);
    private final Setting.Option accent =
            new Setting.Option("accent", "Accent",
                    new String[]{"Nebula blue", "Deep blue", "Soft blue"});
    private final Setting.Bool animations =
            new Setting.Bool("animations", "Animations", true);
    private final Setting.Option font =
            new Setting.Option("font", "Font", new String[]{"Nebula font", "Minecraft font"});

    private final List<Setting> settings = new ArrayList<Setting>();

    public InterfaceSettings() {
        settings.add(hudScale);
        settings.add(hudBackground);
        settings.add(hudShadow);
        settings.add(accent);
        settings.add(font);
        settings.add(animations);

        accent.changed(this::applyAccent);
        font.changed(this::applyFont);
        applyAccent();
        applyFont();
    }

    public List<Setting> getSettings() {
        return Collections.unmodifiableList(settings);
    }

    public float getHudScale() {
        return hudScale.getFloat();
    }

    public boolean isHudBackground() {
        return hudBackground.getValue();
    }

    public boolean isHudShadow() {
        return hudShadow.getValue();
    }

    public boolean isAnimating() {
        return animations.getValue();
    }

    /** Maps the three accent blues the installer defines onto the palette. */
    public void applyAccent() {
        int index = accent.getIndex();
        if (index == 1) {
            Colors.useAccent(Colors.ACCENT_DEEP);
        } else if (index == 2) {
            Colors.useAccent(Colors.ACCENT_SOFT);
        } else {
            Colors.useAccent(Colors.ACCENT_BLUE);
        }
    }

    /**
     * Selects the chosen face for every screen and the HUD.
     *
     * <p>Applied on start from the file and again on every change, so the face a
     * player picks is the face the next frame draws — not one that needs a
     * restart.</p>
     */
    public void applyFont() {
        Fonts.useNebula(font.getIndex() == 0);
    }
}
