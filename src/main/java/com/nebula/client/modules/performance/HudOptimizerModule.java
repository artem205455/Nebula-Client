package com.nebula.client.modules.performance;

import com.nebula.client.core.Client;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;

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
 * <p>Neither touches a vanilla setting, so disabling the module restores the
 * previous behaviour exactly.</p>
 */
public final class HudOptimizerModule extends Module {

    public HudOptimizerModule() {
        super("hudoptimizer", "HUD optimizer", Category.PERFORMANCE,
                "Caches text widths and skips HUD drawing while the debug screen is open.");
    }

    @Override
    public void onEnable() {
        Client.get().optimizations().setHudCaching(true);
    }

    @Override
    public void onDisable() {
        Client.get().optimizations().setHudCaching(false);
    }
}
