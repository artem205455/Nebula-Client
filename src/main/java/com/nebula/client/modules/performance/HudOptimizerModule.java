package com.nebula.client.modules.performance;

import com.nebula.client.core.Client;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;

/**
 * Two changes, both invisible:
 *
 * <ol>
 *   <li>string widths are cached, so a HUD element that measures its own text
 *       every frame costs one table lookup instead of one glyph pass;</li>
 *   <li>the HUD is not drawn while the debug screen (F3) is open, where it is
 *       unreadable anyway and the frame budget is already under pressure.</li>
 * </ol>
 *
 * <p>Both are switches in the module's own settings rather than fixed
 * behaviour, so the player decides which of the two they want. Neither touches
 * a vanilla setting, so disabling the module restores the previous behaviour
 * exactly.</p>
 */
public final class HudOptimizerModule extends Module {

    private final Setting.Bool cache =
            add(new Setting.Bool("cache", "Cache text widths", true));
    private final Setting.Bool debugSkip =
            add(new Setting.Bool("debugSkip", "Hide HUD on the debug screen", true));

    public HudOptimizerModule() {
        super("hudoptimizer", "HUD optimizer", Category.PERFORMANCE,
                "Caches text widths and skips HUD drawing while the debug screen is open.");
        cache.changed(this::apply);
        debugSkip.changed(this::apply);
    }

    @Override
    public void onEnable() {
        apply();
    }

    @Override
    public void onDisable() {
        Client.get().optimizations().setHudCaching(false);
        Client.get().optimizations().setDebugSkip(false);
    }

    private void apply() {
        Client.get().optimizations().setHudCaching(isEnabled() && cache.getValue());
        Client.get().optimizations().setDebugSkip(isEnabled() && debugSkip.getValue());
    }
}