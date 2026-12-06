package com.nebula.client.config;

import com.google.gson.JsonObject;
import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;

/** Headless round-trip check for HUD module placement and its saved settings. */
public final class HudStateCheck {

    private static int checks;

    private HudStateCheck() {
    }

    public static void main(String[] args) {
        TestHud hud = new TestHud();
        hud.setEnabled(true);
        hud.setX(123);
        hud.setY(234);
        hud.setScale(1.5F);
        hud.setFavorite(true);
        hud.enabledSetting.setValue(false);

        JsonObject saved = ModuleState.write(hud);

        hud.setEnabled(false);
        hud.setX(10);
        hud.setY(20);
        hud.setScale(0.75F);
        hud.setFavorite(false);
        hud.enabledSetting.setValue(true);

        ModuleState.apply(hud, saved);

        check("enabled state round-trips", hud.isEnabled());
        check("X coordinate round-trips", hud.getX() == 123);
        check("Y coordinate round-trips", hud.getY() == 234);
        check("element scale round-trips", Math.abs(hud.getScale() - 1.5F) < 0.001F);
        check("favorite state round-trips", hud.isFavorite());
        check("element setting round-trips", !hud.enabledSetting.getValue());

        hud.setScale(99.0F);
        check("element scale clamps to its maximum", hud.getScale() == HudModule.MAX_SCALE);
        hud.setScale(0.0F);
        check("element scale clamps to its minimum", hud.getScale() == HudModule.MIN_SCALE);

        System.out.println("nebula-hud-state: " + checks + " checks passed");
    }

    private static void check(String name, boolean passed) {
        checks++;
        if (!passed) {
            throw new AssertionError("nebula-hud-state: " + name);
        }
    }

    private static final class TestHud extends HudModule {
        private final Setting.Bool enabledSetting =
                add(new Setting.Bool("enabledSetting", "Enabled setting", true));

        private TestHud() {
            super("hud-state-check", "HUD state check", "Test element.", 5, 6);
        }

        @Override
        public int getWidth() {
            return 10;
        }

        @Override
        public int getHeight() {
            return 10;
        }

        @Override
        public void renderHud(int x, int y) {
            // No rendering is needed by this pure configuration check.
        }
    }
}
