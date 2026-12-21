package com.nebula.client.core

import com.nebula.client.config.ConfigManager
import com.nebula.client.config.ProfileManager
import com.nebula.client.cosmetics.CosmeticsManager
import com.nebula.client.events.EventBus
import com.nebula.client.events.GameTickEvent
import com.nebula.client.events.Render2DEvent
import com.nebula.client.events.SteinBridge
import com.nebula.client.hud.HudManager
import com.nebula.client.modules.ModuleManager
import com.nebula.client.optimization.FrameClock
import com.nebula.client.optimization.OptimizationManager

/**
 * The client, assembled once.
 *
 * Construction order is a dependency order and is the only place it is written
 * down: the clock and the optimisations exist before the modules that read
 * them, the modules exist before the HUD that draws them, the config exists
 * before anything is loaded from disk, and the event bridge is registered last
 * so no event can arrive before the client is whole.
 */
object Client {

    @JvmStatic
    fun get(): Client = this

    private val events = EventBus()

    private lateinit var frames: FrameClock
    private lateinit var optimizations: OptimizationManager
    private lateinit var modules: ModuleManager
    private lateinit var hud: HudManager
    private lateinit var config: ConfigManager
    private lateinit var profiles: ProfileManager
    private lateinit var keybinds: Keybinds
    private lateinit var cosmetics: CosmeticsManager

    /**
     * The one click counter, read by the CPS element, by keystrokes and by
     * anything else that asks how fast the player clicks.
     *
     * It lives here, and not on a module, because a module's tick only runs
     * while that module is enabled: two modules each with their own counter
     * disagree about the same clicks, and a disabled one stops learning. The
     * counter is sampled from the frame and the tick, so a press is an edge of
     * the real mouse rather than a state any module happens to observe.
     */
    private val clicks = MouseClicks()

    private var bootstrapped = false

    fun bootstrap() {
        if (bootstrapped) {
            return
        }
        bootstrapped = true
        Log.info(
            "[nebula] {} {} for Minecraft {}",
            Brand.NAME,
            Brand.VERSION,
            Brand.MINECRAFT_VERSION,
        )

        frames = FrameClock()
        optimizations = OptimizationManager()
        modules = ModuleManager()
        hud = HudManager()
        config = ConfigManager()
        profiles = ProfileManager()
        keybinds = Keybinds()
        cosmetics = CosmeticsManager()

        events.subscribe(Render2DEvent::class.java) { frames.frame() }
        // One sample per frame and one per tick: an edge of the real button
        // state, so sampling twice counts nothing twice and a press that lasts
        // longer than one tick is still one press.
        events.subscribe(Render2DEvent::class.java) { clicks.sample() }
        events.subscribe(GameTickEvent::class.java) { clicks.sample() }
        events.subscribe(GameTickEvent::class.java) { event -> onTick(event) }

        // The Loader's events — a tick, the HUD frame, chat and the screen
        // opening — are translated here into the client's own bus, so no module
        // imports Stein's event classes.
        SteinBridge(events).register()

        if (config.isFirstRun()) {
            modules.applyFirstRunDefaults()
        }
        config.load()

        Log.info(
            "[nebula] ready: {} modules, {} profiles, settings in {}",
            modules.all().size,
            profiles.list().size,
            config.directory(),
        )
    }

    private fun onTick(event: GameTickEvent) {
        modules.tick()
        modules.pollKeys()
        keybinds.poll()
        config.tick()
        // The product is free: no ticket stands between a player and the
        // cosmetics, and nothing here can refuse to draw them.
        cosmetics.tick()
    }

    fun bootstrapped(): Boolean = bootstrapped

    fun events(): EventBus = events

    fun frames(): FrameClock = frames

    fun optimizations(): OptimizationManager = optimizations

    fun modules(): ModuleManager = modules

    fun hud(): HudManager = hud

    fun config(): ConfigManager = config

    fun profiles(): ProfileManager = profiles

    fun keybinds(): Keybinds = keybinds

    /** The shared clicks-per-second counter. */
    fun clicks(): MouseClicks = clicks

    fun cosmetics(): CosmeticsManager = cosmetics
}
