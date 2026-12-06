package com.nebula.client.core;

import com.nebula.client.config.ConfigManager;
import com.nebula.client.config.ProfileManager;
import com.nebula.client.cosmetics.CosmeticsManager;
import com.nebula.client.events.EventBus;
import com.nebula.client.events.ForgeBridge;
import com.nebula.client.events.GameTickEvent;
import com.nebula.client.events.Render2DEvent;
import com.nebula.client.hud.HudManager;
import com.nebula.client.modules.ModuleManager;
import com.nebula.client.optimization.FrameClock;
import com.nebula.client.optimization.OptimizationManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;

/**
 * The client, assembled once.
 *
 * <p>Construction order is a dependency order and is the only place it is
 * written down: the clock and the optimisations exist before the modules that
 * read them, the modules exist before the HUD that draws them, the config exists
 * before anything is loaded from disk, and Forge is registered last so no event
 * can arrive before the client is whole.</p>
 */
public final class Client {

    private static final Client INSTANCE = new Client();

    public static Client get() {
        return INSTANCE;
    }

    private final EventBus events = new EventBus();

    private FrameClock frames;
    private OptimizationManager optimizations;
    private ModuleManager modules;
    private HudManager hud;
    private ConfigManager config;
    private ProfileManager profiles;
    private Keybinds keybinds;
    private CosmeticsManager cosmetics;

    /**
     * The one click counter, read by the CPS element, by keystrokes and by
     * anything else that asks how fast the player clicks.
     *
     * <p>It lives here, and not on a module, because a module's tick only runs
     * while that module is enabled: two modules each with their own counter
     * disagree about the same clicks, and a disabled one stops learning. The
     * counter is sampled from the frame and the tick, so a press is an edge of
     * the real mouse rather than a state any module happens to observe.</p>
     */
    private final MouseClicks clicks = new MouseClicks();

    private boolean bootstrapped;

    private Client() {
    }

    public void bootstrap() {
        if (bootstrapped) {
            return;
        }
        bootstrapped = true;
        Log.info("[nebula] {} {} for Minecraft {}", Brand.NAME, Brand.VERSION, Brand.MINECRAFT_VERSION);

        frames = new FrameClock();
        optimizations = new OptimizationManager();
        modules = new ModuleManager();
        hud = new HudManager();
        config = new ConfigManager();
        profiles = new ProfileManager();
        keybinds = new Keybinds();
        cosmetics = new CosmeticsManager();

        events.subscribe(Render2DEvent.class, event -> frames.frame());
        // One sample per frame and one per tick: an edge of the real button
        // state, so sampling twice counts nothing twice and a press that lasts
        // longer than one tick is still one press.
        events.subscribe(Render2DEvent.class, event -> clicks.sample());
        events.subscribe(GameTickEvent.class, event -> clicks.sample());
        events.subscribe(GameTickEvent.class, this::onTick);

        keybinds.register();
        // Forge answers two buses and this launcher needs both. The game's
        // events — a screen opening, the overlay, chat — are posted on
        // MinecraftForge's; a client tick is posted on FML's own bus, which is
        // why registering only the first left Right Shift unanswered: no tick
        // arrived, so nothing polled the key.
        ForgeBridge bridge = new ForgeBridge(events);
        MinecraftForge.EVENT_BUS.register(bridge);
        FMLCommonHandler.instance().bus().register(bridge);

        if (config.isFirstRun()) {
            modules.applyFirstRunDefaults();
        }
        config.load();

        Log.info("[nebula] ready: {} modules, {} profiles, settings in {}",
                Integer.valueOf(modules.all().size()),
                Integer.valueOf(profiles.list().size()),
                config.directory());
    }

    private void onTick(GameTickEvent event) {
        modules.tick();
        modules.pollKeys();
        keybinds.poll();
        config.tick();
        // The product is free: no ticket stands between a player and the
        // cosmetics, and nothing here can refuse to draw them.
        cosmetics.tick();
    }

    public EventBus events() {
        return events;
    }

    public FrameClock frames() {
        return frames;
    }

    public OptimizationManager optimizations() {
        return optimizations;
    }

    public ModuleManager modules() {
        return modules;
    }

    public HudManager hud() {
        return hud;
    }

    public ConfigManager config() {
        return config;
    }

    public ProfileManager profiles() {
        return profiles;
    }

    public Keybinds keybinds() {
        return keybinds;
    }

    /** The shared clicks-per-second counter. */
    public MouseClicks clicks() {
        return clicks;
    }

    public CosmeticsManager cosmetics() {
        return cosmetics;
    }
}
