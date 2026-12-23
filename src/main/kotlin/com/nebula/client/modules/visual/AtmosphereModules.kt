package com.nebula.client.modules.visual

import com.nebula.client.modules.Category
import com.nebula.client.modules.Module
import com.nebula.client.modules.setting.Setting
import dev.xavier.stein.loader.api.event.Events
import dev.xavier.stein.loader.api.event.FrameEnd
import dev.xavier.stein.loader.api.event.FrameStart
import dev.xavier.stein.loader.api.event.HurtCamera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient

class LocalTimeModule : Module(
    "localtime", "Local time", Category.VISUAL,
    "Preview a different sky time on your screen. World time is unchanged.",
) {
    private val time = add(Setting.Num("time", "Sky time", 6000.0, 0.0, 23999.0, 1.0))
    private var renderedWorld: WorldClient? = null
    private var original = 0L

    init {
        Events.on(FrameStart::class.java) {
            restore()
            if (isEnabled()) {
                Minecraft.getMinecraft().theWorld?.let { world ->
                    renderedWorld = world
                    original = world.worldInfo.worldTime
                    world.worldInfo.worldTime = time.int.toLong()
                }
            }
        }
        Events.on(FrameEnd::class.java) { restore() }
    }

    override fun onDisable() = restore()

    private fun restore() {
        renderedWorld?.worldInfo?.worldTime = original
        renderedWorld = null
    }
}

class LocalWeatherModule : Module(
    "localweather", "Local weather", Category.VISUAL,
    "Show clear weather or rain on your screen. The world keeps its own weather.",
) {
    private val weather = add(Setting.Option("weather", "Weather", arrayOf("Clear", "Rain")))
    private var renderedWorld: WorldClient? = null
    private var rain = 0F
    private var previousRain = 0F
    private var thunder = 0F
    private var previousThunder = 0F

    init {
        Events.on(FrameStart::class.java) {
            restore()
            if (isEnabled()) {
                Minecraft.getMinecraft().theWorld?.let { world ->
                    renderedWorld = world
                    rain = world.rainingStrength
                    previousRain = world.prevRainingStrength
                    thunder = world.thunderingStrength
                    previousThunder = world.prevThunderingStrength
                    world.setRainStrength(if (weather.value == "Rain") 1F else 0F)
                    world.setThunderStrength(0F)
                }
            }
        }
        Events.on(FrameEnd::class.java) { restore() }
    }

    override fun onDisable() = restore()

    private fun restore() {
        renderedWorld?.let { world ->
            world.rainingStrength = rain
            world.prevRainingStrength = previousRain
            world.thunderingStrength = thunder
            world.prevThunderingStrength = previousThunder
        }
        renderedWorld = null
    }
}

class HurtCameraModule : Module(
    "hurtcamera", "Damage camera", Category.VISUAL,
    "Reduce camera roll when taking damage.",
) {
    private val strength = add(Setting.Num("strength", "Camera roll (%)", 50.0, 0.0, 100.0, 5.0))

    init {
        Events.on(HurtCamera::class.java) { event ->
            if (isEnabled()) event.angle(event.angle() * strength.float / 100F)
        }
    }
}
