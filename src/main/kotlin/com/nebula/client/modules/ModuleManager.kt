package com.nebula.client.modules

import com.nebula.client.core.Client
import com.nebula.client.modules.hud.CoordinatesModule
import com.nebula.client.modules.hud.CpsModule
import com.nebula.client.modules.hud.DirectionModule
import com.nebula.client.modules.hud.SessionTimeModule
import com.nebula.client.modules.hud.FpsModule
import com.nebula.client.modules.hud.KeystrokesModule
import com.nebula.client.modules.hud.MemoryModule
import com.nebula.client.modules.hud.PingModule
import com.nebula.client.modules.hud.PlayerStat
import com.nebula.client.modules.hud.TimeModule
import com.nebula.client.modules.hud.WatermarkModule
import com.nebula.client.modules.performance.HudOptimizerModule
import com.nebula.client.modules.performance.TickThrottleModule
import com.nebula.client.modules.utility.ChatTimestampsModule
import com.nebula.client.modules.utility.SprintModule
import com.nebula.client.modules.visual.AspectRatioModule
import com.nebula.client.modules.visual.HurtCameraModule
import com.nebula.client.modules.visual.LocalTimeModule
import com.nebula.client.modules.visual.LocalWeatherModule
import com.nebula.client.modules.visual.CleanViewModule
import com.nebula.client.modules.visual.SteadyViewModule
import com.nebula.client.modules.visual.ZoomModule
import dev.xavier.stein.loader.api.Keys
import java.util.ArrayList
import java.util.Collections
import java.util.EnumMap
import java.util.HashMap
import java.util.HashSet
import net.minecraft.client.Minecraft

/**
 * Every module, in one list, plus the two loops that drive them: a tick and a
 * key poll.
 *
 * Registration order is ClickGUI order within a category, so it is the order
 * a player reads.
 */
class ModuleManager {

    private val modules = ArrayList<Module>()
    private val readOnlyModules = Collections.unmodifiableList(modules)
    private val byIdMap = HashMap<String, Module>()
    private val byCategory = EnumMap<Category, MutableList<Module>>(Category::class.java)
    private val readOnlyByCategory = EnumMap<Category, List<Module>>(Category::class.java)
    private val heldKeys = HashSet<Int>()

    private var hudModules: List<HudModule>? = null

    init {
        for (category in Category.entries) {
            val categoryModules = ArrayList<Module>()
            byCategory[category] = categoryModules
            readOnlyByCategory[category] = Collections.unmodifiableList(categoryModules)
        }

        register(WatermarkModule())
        register(FpsModule())
        register(CoordinatesModule())
        register(PingModule())
        register(TimeModule())
        register(MemoryModule())
        val keys = KeystrokesModule()
        register(keys)
        register(CpsModule(keys))
        register(DirectionModule())
        register(SessionTimeModule())
        register(PlayerStat.speed())
        register(PlayerStat.armor())
        register(PlayerStat.tool())
        register(PlayerStat.count())
        register(PlayerStat.health())
        register(PlayerStat.hunger())
        register(PlayerStat.experience())
        register(PlayerStat.effects())
        register(PlayerStat.biome())
        register(PlayerStat.worldClock())
        register(PlayerStat.chunk())

        register(ZoomModule())
        register(AspectRatioModule())
        register(SteadyViewModule())
        register(CleanViewModule())
        register(LocalTimeModule())
        register(LocalWeatherModule())
        register(HurtCameraModule())
        register(SprintModule())

        register(ChatTimestampsModule())

        register(HudOptimizerModule())
        register(TickThrottleModule())

        for (id in ENABLED_BY_DEFAULT) {
            val module = byIdMap[id]
            if (module != null) {
                module.setEnabled(true)
            }
        }
    }

    /**
     * Binds the one key a first launch needs. Applied only when there is no
     * settings file yet: after that, a cleared key stays cleared instead of
     * being re-bound behind the player's back.
     */
    fun applyFirstRunDefaults() {
        val zoom = byIdMap["zoom"]
        if (zoom != null) {
            zoom.setKey(Keys.KEY_C)
        }
    }

    private fun register(module: Module) {
        modules.add(module)
        byIdMap[module.getId()] = module
        byCategory[module.getCategory()]!!.add(module)
        hudModules = null
    }

    fun all(): List<Module> = readOnlyModules

    fun `in`(category: Category): List<Module>? = readOnlyByCategory[category]

    fun size(): Int = modules.size

    fun count(category: Category): Int {
        val found = byCategory[category]
        return found?.size ?: 0
    }

    fun byId(id: String?): Module? = byIdMap[id]

    fun hud(): List<HudModule> {
        val cached = hudModules
        if (cached != null) {
            return cached
        }
        val found = ArrayList<HudModule>()
        for (module in modules) {
            if (module is HudModule) {
                found.add(module)
            }
        }
        hudModules = found
        return found
    }

    /** One client tick, throttled if the player asked for that. */
    fun tick() {
        val divisor = maxOf(1, Client.get().optimizations().getTickDivisor())
        for (i in modules.indices) {
            val module = modules[i]
            if (!module.isEnabled()) {
                continue
            }
            if (module.gateTick(divisor)) {
                module.onTick()
            }
        }
    }

    /**
     * Module keys. A press toggles; a module that acts while held (zoom) is
     * told about the press and the release instead. Nothing fires while a
     * screen has the keyboard, so typing in the ClickGUI cannot switch a
     * module on.
     */
    fun pollKeys() {
        val mc = Minecraft.getMinecraft()
        val screenOpen = mc.currentScreen != null

        for (module in modules) {
            val key = module.getKey()
            if (key <= 0 || key >= 256) {
                continue
            }
            val down = !screenOpen && Keys.isDown(key)
            val wasDown = heldKeys.contains(key)

            if (down && !wasDown) {
                heldKeys.add(key)
                if (module.usesHoldKey()) {
                    if (module.isEnabled()) {
                        module.onKeyHeld(true)
                    }
                } else {
                    module.toggle()
                }
            } else if (!down && wasDown) {
                heldKeys.remove(key)
                if (module.usesHoldKey()) {
                    module.onKeyHeld(false)
                }
            }
        }
    }

    private companion object {
        /** Modules that are on before anything has been saved. */
        private val ENABLED_BY_DEFAULT = arrayOf(
            "fps", "ping", "coordinates", "time", "keystrokes", "zoom", "hudoptimizer",
        )
    }
}
