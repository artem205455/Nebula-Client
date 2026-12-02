package com.nebula.client.core;

import com.nebula.client.config.ConfigManager;
import com.nebula.client.config.ProfileManager;
import com.nebula.client.cosmetics.CosmeticsManager;
import com.nebula.client.events.EventBus;
import com.nebula.client.events.ForgeBridge;
import com.nebula.client.events.GameTickEvent;
import com.nebula.client.events.Render2DEvent;
import com.nebula.client.hud.HudManager;
import com.nebula.client.licence.Licence;
import com.nebula.client.modules.ModuleManager;
import com.nebula.client.optimization.FrameClock;
import com.nebula.client.optimization.OptimizationManager;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;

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
    private Licence licence;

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
        // The licence the launcher activated, verified here rather than
        // believed: it is what the game itself checks before it draws what the
        // product's licence covers.
        licence = new Licence(Minecraft.getMinecraft().mcDataDir);

        events.subscribe(Render2DEvent.class, event -> frames.frame());
        events.subscribe(GameTickEvent.class, this::onTick);

        keybinds.register();
        MinecraftForge.EVENT_BUS.register(new ForgeBridge(events));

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
        licence.tick(cosmetics.nebulaUuid());
        // The product is free: no ticket stands between a player and the
        // cosmetics, and nothing here can refuse to draw them.
        cosmetics.tick(true);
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

    public CosmeticsManager cosmetics() {
        return cosmetics;
    }

    /** The launch ticket the launcher activated, as this build verified it. */
    public Licence licence() {
        return licence;
    }
}
