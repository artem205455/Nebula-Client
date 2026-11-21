package com.nebula.client.modules.performance;

import com.nebula.client.core.Client;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;

/**
 * Runs module logic below the game's tick rate.
 *
 * <p>Every HUD element formats its text in a tick rather than in a frame, so the
 * cost this removes is real: at 5 Hz a clock or a ping figure is formatted four
 * times a second instead of twenty, and the numbers still look live.</p>
 */
public final class TickThrottleModule extends Module {

    private static final int[] DIVISORS = {1, 2, 4};

    private final Setting.Option rate =
            add(new Setting.Option("rate", "Module rate", new String[]{"20 Hz", "10 Hz", "5 Hz"}));

    public TickThrottleModule() {
        super("tickthrottle", "Tick throttle", Category.PERFORMANCE,
                "Runs module logic less often than the game ticks.");
        rate.changed(this::apply);
    }

    @Override
    public void onEnable() {
        apply();
    }

    @Override
    public void onDisable() {
        Client.get().optimizations().setTickDivisor(1);
    }

    private void apply() {
        int divisor = DIVISORS[Math.min(rate.getIndex(), DIVISORS.length - 1)];
        Client.get().optimizations().setTickDivisor(isEnabled() ? divisor : 1);
    }
}
